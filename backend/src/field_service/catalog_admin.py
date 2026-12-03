from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Path
from pydantic import Field, HttpUrl, StringConstraints, field_validator

from .access import authenticated_exchange, require_role
from .service_models import Payload, Profile, Text

CATALOG_ROLES = ("owner", "operations")


class OrganizationSettings(Profile):
    logo_url: HttpUrl | None = None

    @field_validator("logo_url")
    @classmethod
    def require_https_logo(cls, url):
        if url and (url.scheme != "https" or url.username is not None or url.password is not None):
            raise ValueError("Logo must use HTTPS without credentials")
        return url


class ServiceSettings(Payload):
    amount_minor: Annotated[int, Field(ge=0, le=2**63 - 1)]
    currency: Annotated[str, StringConstraints(pattern=r"^[A-Z]{3}$")]
    duration_minutes: Annotated[int, Field(gt=0, le=2**31 - 1)]
    active: bool


class AreaSettings(Payload):
    label_ar: Text


class CoverageSettings(Payload):
    active: bool


def catalog_admin_router(settings):
    router = APIRouter(prefix="/v1/organizations")
    context = Depends(authenticated_exchange(settings), scope="function")

    @router.get("/{organization}/settings")
    def read_settings(organization: UUID, auth=context):
        db, user, _ = auth
        require_role(db, user, organization, CATALOG_ROLES, lock=True)
        return {
            "identity": db.execute("""
                SELECT id,slug,display_name,logo_url FROM organizations WHERE id=%s
            """, (organization,)).fetchone(),
            "services": db.execute("""
                SELECT s.id,t.id AS service_type_id,t.code,t.label_ar,
                       s.amount_minor,s.currency,s.duration_minutes,s.active
                FROM service_types t LEFT JOIN organization_services s
                  ON s.service_type_id=t.id AND s.organization_id=%s
                ORDER BY t.code
            """, (organization,)).fetchall(),
            "areas": db.execute("""
                SELECT id,code,label_ar FROM service_areas WHERE organization_id=%s ORDER BY code
            """, (organization,)).fetchall(),
            "coverage": db.execute("""
                SELECT service_id,area_id,active FROM service_coverage
                WHERE organization_id=%s ORDER BY service_id,area_id
            """, (organization,)).fetchall(),
            "shops": db.execute("""
                SELECT id,label FROM organization_shops WHERE organization_id=%s ORDER BY label,id
            """, (organization,)).fetchall(),
        }

    @router.put("/{organization}/settings")
    def write_identity(organization: UUID, payload: OrganizationSettings, auth=context):
        db, user, _ = auth
        require_role(db, user, organization, ("owner",), lock=True)
        return db.execute("""
            UPDATE organizations SET display_name=%s,logo_url=%s WHERE id=%s
            RETURNING id,slug,display_name,logo_url
        """, (payload.display_name, str(payload.logo_url) if payload.logo_url else None, organization)).fetchone()

    @router.put("/{organization}/services/{service_type}")
    def write_service(organization: UUID, service_type: UUID, payload: ServiceSettings, auth=context):
        db, user, _ = auth
        require_role(db, user, organization, CATALOG_ROLES, lock=True)
        service = db.execute("""
            INSERT INTO organization_services
                (organization_id,service_type_id,amount_minor,currency,duration_minutes,active)
            SELECT %s,id,%s,%s,%s,%s FROM service_types WHERE id=%s
            ON CONFLICT (organization_id,service_type_id) DO UPDATE
            SET amount_minor=EXCLUDED.amount_minor,currency=EXCLUDED.currency,
                duration_minutes=EXCLUDED.duration_minutes,active=EXCLUDED.active
            RETURNING id,service_type_id,amount_minor,currency,duration_minutes,active
        """, (organization, payload.amount_minor, payload.currency, payload.duration_minutes,
              payload.active, service_type)).fetchone()
        if not service:
            raise HTTPException(404)
        return service

    @router.put("/{organization}/areas/{code}")
    def write_area(
        organization: UUID,
        code: Annotated[str, Path(pattern=r"^[a-z0-9]+(-[a-z0-9]+)*$", max_length=60)],
        payload: AreaSettings,
        auth=context,
    ):
        db, user, _ = auth
        require_role(db, user, organization, CATALOG_ROLES, lock=True)
        return db.execute("""
            INSERT INTO service_areas (organization_id,code,label_ar) VALUES (%s,%s,%s)
            ON CONFLICT (organization_id,code) DO UPDATE SET label_ar=EXCLUDED.label_ar
            RETURNING id,code,label_ar
        """, (organization, code, payload.label_ar)).fetchone()

    @router.put("/{organization}/services/{service}/coverage/{area}")
    def write_coverage(organization: UUID, service: UUID, area: UUID, payload: CoverageSettings, auth=context):
        db, user, _ = auth
        require_role(db, user, organization, CATALOG_ROLES, lock=True)
        coverage = db.execute("""
            INSERT INTO service_coverage (organization_id,service_id,area_id,active)
            SELECT s.organization_id,s.id,a.id,%s
            FROM organization_services s JOIN service_areas a USING (organization_id)
            WHERE s.organization_id=%s AND s.id=%s AND a.id=%s
            ON CONFLICT (organization_id,service_id,area_id) DO UPDATE SET active=EXCLUDED.active
            RETURNING service_id,area_id,active
        """, (payload.active, organization, service, area)).fetchone()
        if not coverage:
            raise HTTPException(404)
        return coverage

    @router.put("/{organization}/shops/{shop}")
    def rename_shop(organization: UUID, shop: UUID, payload: Profile, auth=context):
        db, user, _ = auth
        require_role(db, user, organization, CATALOG_ROLES, lock=True)
        row = db.execute("""
            UPDATE organization_shops SET label=%s WHERE organization_id=%s AND id=%s
            RETURNING id,label
        """, (payload.display_name, organization, shop)).fetchone()
        if not row:
            raise HTTPException(404)
        return row

    return router
