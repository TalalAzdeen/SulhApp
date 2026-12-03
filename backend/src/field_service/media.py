import secrets
from io import BytesIO
from typing import Annotated, Literal
from uuid import UUID, uuid4

from fastapi import APIRouter, Body, Depends, Header, HTTPException, Path, Response
from PIL import Image, ImageOps, UnidentifiedImageError

from .access import authenticated_exchange, order_subject, require_reviewer
from .identity import _session_digest

IMAGE_FORMATS = {"image/jpeg": ("JPEG", "jpg"), "image/png": ("PNG", "png")}
MAX_BYTES = 1024 * 1024
MAX_PIXELS = 8_000_000
RAW_FILE = Annotated[bytes, Body(media_type="application/octet-stream")]
MEDIA_TYPE = Annotated[str, Header(alias="Content-Type")]
DOWNLOAD_TOKEN = Annotated[str, Path(pattern=r"^[A-Za-z0-9_-]{43}$")]


def normalized_image(content, media_type):
    if len(content) > MAX_BYTES:
        raise HTTPException(413)
    if media_type not in IMAGE_FORMATS:
        raise HTTPException(415)
    file_format, _ = IMAGE_FORMATS[media_type]
    try:
        with Image.open(BytesIO(content), formats=[file_format]) as source:
            if source.width * source.height > MAX_PIXELS:
                raise HTTPException(413)
            if getattr(source, "n_frames", 1) != 1:
                raise HTTPException(422)
            upright = ImageOps.exif_transpose(source)
            mode = "RGBA" if file_format == "PNG" and (
                "A" in upright.getbands() or "transparency" in upright.info
            ) else "RGB"
            clean = Image.new(mode, upright.size)
            clean.paste(upright.convert(mode))
            result = BytesIO()
            clean.save(result, format=file_format)
    except Image.DecompressionBombError:
        raise HTTPException(413) from None
    except (UnidentifiedImageError, OSError, SyntaxError, ValueError):
        raise HTTPException(422) from None
    if result.tell() > MAX_BYTES:
        raise HTTPException(413)
    return result.getvalue()


def save_attachment(db, user, content, media_type, *, order=None, engagement=None, phase=None):
    attachment = db.execute("""
        INSERT INTO attachments (owner_id,organization_id,order_id,engagement_id,object_key,purpose,phase)
        VALUES (%s,%s,%s,%s,%s,%s,%s) RETURNING id,purpose,phase
    """, (user, engagement["organization_id"] if engagement else None, order,
          engagement["id"] if engagement else None, uuid4().hex,
          "visit_evidence" if order else "verification", phase)).fetchone()
    db.execute("INSERT INTO attachment_payloads (attachment_id,media_type,content) VALUES (%s,%s,%s)",
               (attachment["id"], media_type, content))
    return {**attachment, "media_type": media_type, "size_bytes": len(content)}


def verification_access(db, technician, user):
    if technician != user and not db.execute(
        "SELECT 1 FROM platform_reviewers WHERE user_id=%s", (user,),
    ).fetchone():
        raise HTTPException(404)


def attachment_access(db, attachment, user):
    metadata = db.execute("""
        SELECT id,purpose,owner_id,order_id,engagement_id FROM attachments WHERE id=%s
    """, (attachment,)).fetchone()
    if not metadata:
        raise HTTPException(404)
    if metadata["purpose"] == "verification":
        verification_access(db, metadata["owner_id"], user)
        return
    _, engagement, role = order_subject(db, metadata["order_id"], user, lock=True)
    if not engagement or engagement["id"] != metadata["engagement_id"]:
        raise HTTPException(404)
    if role == "technician" and metadata["owner_id"] != user:
        raise HTTPException(404)


def media_router(settings):
    router = APIRouter(prefix="/v1")
    context = Depends(authenticated_exchange(settings), scope="function")

    @router.post("/orders/{order}/attachments", status_code=201, responses={415: {"description": "Unsupported media type"}})
    def upload_visit_image(order: UUID, phase: Literal["before", "after"], content: RAW_FILE,
                           content_type: MEDIA_TYPE, auth=context):
        db, user, _ = auth
        row, engagement, _role = order_subject(db, order, user, lock=True)
        if not engagement:
            raise HTTPException(404)
        if row["state"] in {"completed", "cancelled"}:
            raise HTTPException(409)
        image = normalized_image(content, content_type)
        return save_attachment(db, user, image, content_type, order=order, engagement=engagement, phase=phase)

    @router.get("/orders/{order}/attachments")
    def list_visit_images(order: UUID, response: Response, auth=context):
        db, user, _ = auth
        order_row, engagement, role = order_subject(db, order, user, lock=True)
        if not engagement:
            raise HTTPException(404)
        response.headers["Cache-Control"] = "no-store"
        return db.execute("""
            SELECT a.id,a.purpose,a.phase,p.media_type,octet_length(p.content) AS size_bytes,
                a.owner_id=%s AND %s AS can_remove
            FROM attachments a JOIN attachment_payloads p ON p.attachment_id=a.id
            WHERE a.order_id=%s AND a.engagement_id=%s AND (%s<>'technician' OR a.owner_id=%s)
            ORDER BY a.id
        """, (user, order_row["state"] not in {"cancelled", "completed"},
              order, engagement["id"], role, user)).fetchall()

    @router.post("/technician-profile/documents", status_code=201, responses={415: {"description": "Unsupported media type"}})
    def upload_verification_document(content: RAW_FILE, content_type: MEDIA_TYPE, auth=context):
        db, user, _ = auth
        if not db.execute("SELECT 1 FROM technician_profiles WHERE user_id=%s", (user,)).fetchone():
            raise HTTPException(404)
        return save_attachment(db, user, normalized_image(content, content_type), content_type)

    @router.get("/technicians/{technician}/verification-documents")
    def list_verification_documents(technician: UUID, response: Response, auth=context):
        db, user, _ = auth
        verification_access(db, technician, user)
        response.headers["Cache-Control"] = "no-store"
        return db.execute("""
            SELECT a.id,a.purpose,p.media_type,octet_length(p.content) AS size_bytes,
                a.owner_id=%s AND t.state='pending' AS can_remove
            FROM attachments a JOIN attachment_payloads p ON p.attachment_id=a.id
            JOIN technician_profiles t ON t.user_id=a.owner_id
            WHERE a.owner_id=%s AND a.purpose='verification' ORDER BY a.id
        """, (user, technician)).fetchall()

    @router.get("/review/technicians/pending-documents")
    def pending_documents(response: Response, auth=context):
        db, user, _ = auth
        require_reviewer(db, user)
        response.headers["Cache-Control"] = "no-store"
        return db.execute("""
            SELECT t.user_id,u.display_name FROM technician_profiles t JOIN users u ON u.id=t.user_id
            WHERE t.state='pending' AND u.disabled_at IS NULL AND EXISTS (
                SELECT 1 FROM attachments a JOIN attachment_payloads p ON p.attachment_id=a.id
                WHERE a.owner_id=t.user_id AND a.purpose='verification'
            )
            ORDER BY t.user_id LIMIT 100
        """).fetchall()

    @router.delete("/attachments/{attachment}", status_code=204)
    def remove_attachment(attachment: UUID, auth=context):
        db, user, _ = auth
        attachment_access(db, attachment, user)
        owned = db.execute("""
            SELECT purpose,order_id FROM attachments WHERE id=%s AND owner_id=%s
        """, (attachment, user)).fetchone()
        if not owned:
            raise HTTPException(404)
        if owned["purpose"] == "verification":
            approved = db.execute("""
                SELECT state FROM technician_profiles WHERE user_id=%s FOR SHARE
            """, (user,)).fetchone()
            if not approved or approved["state"] != "pending":
                raise HTTPException(409)
        else:
            state = db.execute("SELECT state FROM service_orders WHERE id=%s", (owned["order_id"],)).fetchone()
            if state["state"] in {"cancelled", "completed"}:
                raise HTTPException(409)
        db.execute("DELETE FROM attachments WHERE id=%s AND owner_id=%s", (attachment, user))
        return Response(status_code=204)

    @router.post("/attachments/{attachment}/download-link", status_code=201)
    def issue_download_link(attachment: UUID, response: Response, auth=context):
        db, user, session = auth
        attachment_access(db, attachment, user)
        token = secrets.token_urlsafe(32)
        expires = db.execute("""
            INSERT INTO attachment_download_grants (attachment_id,session_hash,token_hash,expires_at)
            SELECT p.attachment_id,s.token_hash,%s,least(s.expires_at,statement_timestamp()+interval '5 minutes')
            FROM attachment_payloads p CROSS JOIN app_sessions s
            WHERE p.attachment_id=%s AND s.token_hash=%s
            ON CONFLICT (attachment_id,session_hash) DO UPDATE
            SET token_hash=EXCLUDED.token_hash,expires_at=EXCLUDED.expires_at RETURNING expires_at
        """, (_session_digest(token), attachment, session)).fetchone()
        if not expires:
            raise HTTPException(404)
        response.headers["Cache-Control"] = "no-store"
        return {**expires, "download_path": f"/v1/attachments/{attachment}/download/{token}"}

    @router.get("/attachments/{attachment}/download/{token}", response_class=Response)
    def download_attachment(attachment: UUID, token: DOWNLOAD_TOKEN, auth=context):
        db, user, session = auth
        grant = db.execute("""
            SELECT 1 FROM attachment_download_grants
            WHERE attachment_id=%s AND session_hash=%s AND token_hash=%s AND expires_at>statement_timestamp()
        """, (attachment, session, _session_digest(token))).fetchone()
        if not grant:
            raise HTTPException(404)
        attachment_access(db, attachment, user)
        blob = db.execute("SELECT media_type,content FROM attachment_payloads WHERE attachment_id=%s",
                          (attachment,)).fetchone()
        if not blob:
            raise HTTPException(404)
        extension = IMAGE_FORMATS[blob["media_type"]][1]
        return Response(blob["content"], media_type=blob["media_type"], headers={
            "Cache-Control": "no-store",
            "Content-Disposition": f'attachment; filename="{attachment}.{extension}"',
            "X-Content-Type-Options": "nosniff",
            "Referrer-Policy": "no-referrer",
        })

    return router
