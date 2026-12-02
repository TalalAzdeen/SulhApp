from collections.abc import Callable
from uuid import UUID

import psycopg
from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials
from psycopg.rows import dict_row

from .config import Settings
from .http_support import request_id
from .identity import _credential, _session_digest, bearer


def authenticated_exchange(settings: Settings) -> Callable:
    def authenticated(auth: HTTPAuthorizationCredentials | None = Depends(bearer)):
        digest = _session_digest(_credential(auth))
        try:
            with psycopg.connect(settings.database_url, row_factory=dict_row, connect_timeout=2) as db:
                db.execute("SELECT set_config('field_service.request_id', %s, true)", (request_id.get() or "",))
                session = db.execute("""
                    SELECT u.id FROM app_sessions s JOIN users u ON u.id=s.user_id
                    WHERE token_hash=%s AND s.expires_at>statement_timestamp()
                    AND s.revoked_at IS NULL AND u.disabled_at IS NULL
                """, (digest,)).fetchone()
                if not session:
                    raise HTTPException(401, headers={"WWW-Authenticate": "Bearer"})
                yield db, session["id"], digest
        except (psycopg.errors.UniqueViolation, psycopg.errors.SerializationFailure,
                psycopg.errors.DeadlockDetected, psycopg.errors.ForeignKeyViolation):
            raise HTTPException(409) from None
        except psycopg.OperationalError:
            raise HTTPException(503) from None

    return authenticated


def membership(db, user: UUID, organization: UUID, roles: tuple[str, ...], *, lock=False):
    suffix = " FOR SHARE OF m, o" if lock else ""
    return db.execute("""
        SELECT m.id, m.role_key FROM memberships m JOIN organizations o ON o.id=m.organization_id
        WHERE m.user_id=%s AND m.organization_id=%s AND m.role_key=ANY(%s)
        AND m.state='active' AND o.state='active' ORDER BY m.id LIMIT 1
    """ + suffix, (user, organization, list(roles))).fetchone()


def require_role(db, user, organization, roles, *, lock=False):
    active = membership(db, user, organization, roles, lock=lock)
    if not active:
        raise HTTPException(404)
    return active


def require_reviewer(db, user):
    if not db.execute("SELECT 1 FROM platform_reviewers WHERE user_id=%s", (user,)).fetchone():
        raise HTTPException(403)


def order_subject(db, order: UUID, user: UUID, *, lock=False):
    row = db.execute(
        "SELECT * FROM service_orders WHERE id=%s" + (" FOR UPDATE" if lock else ""),
        (order,),
    ).fetchone()
    if not row:
        raise HTTPException(404)
    engagement = db.execute("""
        SELECT e.* FROM provider_engagements e JOIN organizations o ON o.id=e.organization_id
        WHERE e.order_id=%s AND e.ended_at IS NULL AND o.state='active'
    """ + (" FOR UPDATE OF e" if lock else ""), (order,)).fetchone()
    if row["customer_id"] == user:
        return row, engagement, "customer"
    if engagement:
        if membership(db, user, engagement["organization_id"], ("owner", "operations"), lock=lock):
            return row, engagement, "operations"
        if db.execute("""
            SELECT 1 FROM visits v JOIN technician_assignments a ON a.visit_id=v.id
            JOIN memberships m ON m.id=a.membership_id
            WHERE v.engagement_id=%s AND a.ended_at IS NULL AND m.user_id=%s
            AND m.state='active' AND m.role_key='technician'
        """ + (" FOR SHARE OF m" if lock else ""), (engagement["id"], user)).fetchone():
            return row, engagement, "technician"
    raise HTTPException(404)


def order_reply(row, engagement=None):
    return {
        "id": row["id"], "reference": row["public_reference"], "status": row["state"],
        "version": row["version"], "scheduled_at": row["scheduled_at"],
        "organization_id": engagement["organization_id"] if engagement else None,
        "amount_minor": engagement["amount_minor"] if engagement else row["amount_minor"],
        "currency": engagement["currency"] if engagement else row["currency"],
    }


def close_assignments(db, order, *, membership_id=None):
    db.execute("""
        WITH closed AS (
            UPDATE technician_assignments a SET ended_at=now()
            FROM visits v WHERE a.visit_id=v.id AND v.order_id=%s
                AND a.ended_at IS NULL AND (%s::uuid IS NULL OR a.membership_id=%s)
            RETURNING a.id
        )
        UPDATE tracking_sessions SET ended_at=now()
        WHERE ended_at IS NULL AND assignment_id IN (SELECT id FROM closed)
    """, (order, membership_id, membership_id))
    db.execute("""
        UPDATE technician_offers f SET state='cancelled' FROM visits v
        WHERE f.visit_id=v.id AND v.order_id=%s AND f.state='offered'
            AND (%s::uuid IS NULL OR f.membership_id=%s)
    """, (order, membership_id, membership_id))
