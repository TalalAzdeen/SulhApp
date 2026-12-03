import secrets
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Response

from .access import authenticated_exchange, close_assignments, require_reviewer, require_role
from .identity import _session_digest
from .service_models import AcceptInvitation, Address, Invitation, Organization, Preference, Profile


def remove_membership_access(db, member, actor):
    db.execute("UPDATE memberships SET state='revoked',updated_at=now() WHERE id=%s", (member,))
    rows = db.execute("""
        SELECT o.id,o.state FROM service_orders o WHERE EXISTS (
            SELECT 1 FROM visits v JOIN technician_assignments a ON a.visit_id=v.id
            WHERE v.order_id=o.id AND a.membership_id=%s AND a.ended_at IS NULL
        ) ORDER BY o.id FOR UPDATE
    """, (member,)).fetchall()
    for row in rows:
        close_assignments(db, row["id"], membership_id=member)
        if row["state"] in {"assigned", "en_route", "arrived", "in_progress"}:
            db.execute("""
                UPDATE service_orders SET state='requested',version=version+1,
                    changed_by=%s,change_reason='membership_revoked' WHERE id=%s
            """, (actor, row["id"]))
    db.execute("UPDATE technician_offers SET state='cancelled' WHERE membership_id=%s AND state='offered'", (member,))


def account_router(settings):
    router = APIRouter(prefix="/v1")
    context = Depends(authenticated_exchange(settings), scope="function")

    @router.put("/profile")
    def profile(payload: Profile, auth=context):
        db, user, _ = auth
        return db.execute("UPDATE users SET display_name=%s WHERE id=%s RETURNING id,display_name",
                          (payload.display_name, user)).fetchone()

    @router.post("/addresses", status_code=201)
    def create_address(payload: Address, auth=context):
        db, user, _ = auth
        return db.execute("""
            INSERT INTO customer_addresses (user_id,label,district_code,street,latitude,longitude)
            VALUES (%s,%s,%s,%s,%s,%s) RETURNING id,label,district_code,street,latitude,longitude
        """, (user, *payload.model_dump().values())).fetchone()

    @router.put("/addresses/{address}")
    def update_address(address: UUID, payload: Address, auth=context):
        db, user, _ = auth
        row = db.execute("""
            UPDATE customer_addresses SET label=%s,district_code=%s,street=%s,latitude=%s,longitude=%s
            WHERE id=%s AND user_id=%s RETURNING id,label,district_code,street,latitude,longitude
        """, (*payload.model_dump().values(), address, user)).fetchone()
        if not row:
            raise HTTPException(404)
        return row

    @router.get("/addresses")
    def list_addresses(auth=context):
        db, user, _ = auth
        return db.execute("""
            SELECT id,label,district_code,street,latitude,longitude FROM customer_addresses
            WHERE user_id=%s ORDER BY id
        """, (user,)).fetchall()

    @router.post("/organizations", status_code=201)
    def apply_organization(payload: Organization, auth=context):
        db, user, _ = auth
        org = db.execute("""
            INSERT INTO organizations (slug,display_name) VALUES (%s,%s) RETURNING id,state
        """, (payload.slug, payload.display_name)).fetchone()
        db.execute("INSERT INTO organization_applications (organization_id,applicant_id) VALUES (%s,%s)", (org["id"],user))
        db.execute("""
            INSERT INTO organization_roles SELECT %s, unnest(%s::text[])
        """, (org["id"], ["owner","operations","finance","technician"]))
        return org

    @router.post("/review/organizations/{organization}/approve")
    def approve_organization(organization: UUID, auth=context):
        db, actor, _ = auth
        require_reviewer(db, actor)
        application = db.execute("""
            SELECT applicant_id,reviewed_at FROM organization_applications
            WHERE organization_id=%s FOR UPDATE
        """, (organization,)).fetchone()
        if not application:
            raise HTTPException(404)
        if application["reviewed_at"]:
            raise HTTPException(409)
        owner = application["applicant_id"]
        if not db.execute("SELECT 1 FROM users WHERE id=%s AND disabled_at IS NULL FOR SHARE", (owner,)).fetchone():
            raise HTTPException(409)
        db.execute("""
            INSERT INTO memberships (organization_id,user_id,role_key,state) VALUES (%s,%s,'owner','active')
        """, (organization, owner))
        db.execute("UPDATE organizations SET state='active' WHERE id=%s", (organization,))
        db.execute("UPDATE organization_applications SET reviewed_by=%s,reviewed_at=now() WHERE organization_id=%s",
                   (actor, organization))
        return {"id": organization, "state": "active"}

    @router.post("/technician-profile", status_code=201)
    def apply_technician(auth=context):
        db, user, _ = auth
        db.execute("INSERT INTO technician_profiles (user_id) VALUES (%s) ON CONFLICT DO NOTHING", (user,))
        return db.execute("SELECT user_id,state FROM technician_profiles WHERE user_id=%s", (user,)).fetchone()

    @router.get("/technician-profile")
    def read_technician(auth=context):
        db, user, _ = auth
        profile = db.execute("SELECT user_id,state FROM technician_profiles WHERE user_id=%s", (user,)).fetchone()
        if not profile:
            raise HTTPException(404)
        return profile

    @router.post("/review/technicians/{technician}/approve")
    def approve_technician(technician: UUID, auth=context):
        db, actor, _ = auth
        require_reviewer(db, actor)
        row = db.execute("""
            UPDATE technician_profiles SET state='approved',reviewed_at=now(),reviewed_by=%s
            WHERE user_id=%s AND state='pending' RETURNING user_id,state
        """, (actor, technician)).fetchone()
        if not row:
            raise HTTPException(404)
        return row

    @router.get("/memberships")
    def list_memberships(auth=context):
        db, user, _ = auth
        return db.execute("""
            SELECT m.id,m.organization_id,m.role_key,o.display_name,o.logo_url
            FROM memberships m JOIN organizations o ON o.id=m.organization_id
            WHERE m.user_id=%s AND m.state='active' AND o.state='active' ORDER BY m.id
        """, (user,)).fetchall()

    @router.post("/organizations/{organization}/invitations", status_code=201)
    def invite(organization: UUID, payload: Invitation, response: Response, auth=context):
        db, actor, _ = auth
        allowed = ("owner", "operations") if payload.role == "technician" else ("owner",)
        require_role(db, actor, organization, allowed, lock=True)
        if not db.execute("SELECT 1 FROM users WHERE id=%s AND disabled_at IS NULL", (payload.user_id,)).fetchone():
            raise HTTPException(404)
        token = secrets.token_urlsafe(32)
        row = db.execute("""
            INSERT INTO membership_invitations
                (token_hash,organization_id,intended_user_id,role_key,invited_by,expires_at)
            VALUES (%s,%s,%s,%s,%s,now()+interval '24 hours') RETURNING expires_at
        """, (_session_digest(token), organization, payload.user_id, payload.role, actor)).fetchone()
        response.headers["Cache-Control"] = "no-store"
        return {"token": token, "expires_at": row["expires_at"]}

    @router.post("/membership-invitations/accept", status_code=201)
    def accept_invite(payload: AcceptInvitation, auth=context):
        db, user, _ = auth
        invitation = db.execute("""
            UPDATE membership_invitations i SET accepted_at=now()
            FROM organizations o WHERE i.organization_id=o.id AND o.state='active'
                AND i.token_hash=%s AND i.intended_user_id=%s AND accepted_at IS NULL
                AND expires_at>statement_timestamp()
                AND EXISTS (
                    SELECT 1 FROM memberships m
                    WHERE m.organization_id=i.organization_id AND m.user_id=i.invited_by
                        AND m.state='active'
                        AND (m.role_key='owner' OR (i.role_key='technician' AND m.role_key='operations'))
                    FOR SHARE OF m
                )
            RETURNING i.organization_id,i.role_key
        """, (_session_digest(payload.token), user)).fetchone()
        if not invitation:
            raise HTTPException(404)
        return db.execute("""
            INSERT INTO memberships (organization_id,user_id,role_key,state) VALUES (%s,%s,%s,'active')
            ON CONFLICT (organization_id,user_id,role_key) DO UPDATE SET state='active',updated_at=now()
            RETURNING id,organization_id,role_key,state
        """, (invitation["organization_id"],user,invitation["role_key"])).fetchone()

    @router.delete("/organizations/{organization}/memberships/{member}", status_code=204)
    def revoke_member(organization: UUID, member: UUID, auth=context):
        db, user, _ = auth
        require_role(db, user, organization, ("owner",), lock=True)
        target = db.execute("""
            SELECT id FROM memberships WHERE id=%s AND organization_id=%s AND role_key<>'owner' FOR UPDATE
        """, (member, organization)).fetchone()
        if not target:
            raise HTTPException(404)
        remove_membership_access(db, member, user)
        return Response(status_code=204)

    @router.post("/organizations/{organization}/shops", status_code=201)
    def add_shop(organization: UUID, payload: Profile, auth=context):
        db, actor, _ = auth
        require_role(db, actor, organization, ("owner", "operations"), lock=True)
        return db.execute("""
            INSERT INTO organization_shops (organization_id,label) VALUES (%s,%s) RETURNING id,label
        """, (organization,payload.display_name)).fetchone()

    @router.get("/organizations/{organization}/finance")
    def finance(organization: UUID, auth=context):
        db, actor, _ = auth
        require_role(db, actor, organization, ("owner", "finance"))
        return db.execute("""
            SELECT p.id,p.amount_minor,p.currency,p.environment FROM payment_references p
            JOIN provider_engagements e ON e.id=p.engagement_id WHERE p.organization_id=%s
            ORDER BY p.id
        """, (organization,)).fetchall()

    @router.delete("/account", status_code=204)
    def disable_account(auth=context):
        db, user, _ = auth
        if db.execute("""
            SELECT 1 FROM memberships WHERE user_id=%s AND state='active' AND role_key='owner'
        """, (user,)).fetchone():
            raise HTTPException(409)
        db.execute("UPDATE users SET disabled_at=now() WHERE id=%s", (user,))
        db.execute("UPDATE app_sessions SET revoked_at=now() WHERE user_id=%s AND revoked_at IS NULL", (user,))
        for member in db.execute("SELECT id FROM memberships WHERE user_id=%s AND state<>'revoked' ORDER BY id", (user,)):
            remove_membership_access(db, member["id"], user)
        return Response(status_code=204)

    @router.put("/organizations/{organization}/technician-preferences")
    def set_preferences(organization: UUID, payload: Preference, auth=context):
        db, user, _ = auth
        member = require_role(db, user, organization, ("technician",), lock=True)["id"]
        if not db.execute("SELECT 1 FROM technician_profiles WHERE user_id=%s AND state='approved'", (user,)).fetchone():
            raise HTTPException(403)
        if (payload.latitude is None) != (payload.longitude is None):
            raise HTTPException(422)
        if not db.execute("""
            SELECT 1 FROM technician_skills k JOIN service_coverage c USING (organization_id,service_id)
            JOIN organization_services s ON s.organization_id=k.organization_id AND s.id=k.service_id
            WHERE k.organization_id=%s AND k.membership_id=%s AND k.service_id=%s AND c.area_id=%s
            AND (NOT %s OR (c.active AND s.active))
        """, (organization,member,payload.service_id,payload.area_id,payload.available)).fetchone():
            raise HTTPException(404)
        db.execute("""
            INSERT INTO technician_preferences
                (organization_id,membership_id,available,latitude,longitude,location_at)
            VALUES (%s,%s,%s,%s,%s,CASE WHEN %s::double precision IS NULL THEN NULL ELSE now() END)
            ON CONFLICT (organization_id,membership_id) DO UPDATE SET
            available=EXCLUDED.available,latitude=EXCLUDED.latitude,longitude=EXCLUDED.longitude,
            location_at=EXCLUDED.location_at
        """, (organization,member,payload.available,payload.latitude,payload.longitude,payload.latitude))
        db.execute("""
            DELETE FROM availability_windows WHERE organization_id=%s AND membership_id=%s AND service_id=%s AND area_id=%s
        """, (organization,member,payload.service_id,payload.area_id))
        db.execute("""
            INSERT INTO availability_windows (organization_id,membership_id,service_id,area_id,starts_at,ends_at)
            VALUES (%s,%s,%s,%s,%s,%s)
        """, (organization,member,payload.service_id,payload.area_id,payload.starts_at,payload.ends_at))
        return {"available": payload.available}

    @router.put("/organizations/{organization}/technicians/{member}/skills/{service}")
    def assign_skill(organization: UUID, member: UUID, service: UUID, auth=context):
        db, user, _ = auth
        require_role(db,user,organization,("owner","operations"),lock=True)
        db.execute("""
            INSERT INTO technician_skills (organization_id,membership_id,service_id) VALUES (%s,%s,%s)
            ON CONFLICT DO NOTHING
        """, (organization,member,service))
        return {"membership_id": member, "service_id": service}

    @router.delete("/organizations/{organization}/technicians/{member}/skills/{service}", status_code=204)
    def remove_skill(organization: UUID, member: UUID, service: UUID, auth=context):
        db, user, _ = auth
        require_role(db,user,organization,("owner","operations"),lock=True)
        db.execute("DELETE FROM availability_windows WHERE organization_id=%s AND membership_id=%s AND service_id=%s",
                   (organization,member,service))
        if not db.execute("DELETE FROM technician_skills WHERE organization_id=%s AND membership_id=%s AND service_id=%s",
                          (organization,member,service)).rowcount:
            raise HTTPException(404)
        return Response(status_code=204)

    @router.get("/organizations/{organization}/technician-preferences")
    def get_preferences(organization: UUID, response: Response, auth=context):
        db, user, _ = auth
        member = require_role(db, user, organization, ("technician",), lock=True)["id"]
        preferences = db.execute("""
            SELECT p.available,p.location_at,p.latitude,p.longitude,(
                SELECT coalesce(jsonb_agg(jsonb_build_object(
                    'service_id',w.service_id,'area_id',w.area_id,'starts_at',w.starts_at,'ends_at',w.ends_at,
                    'active',c.active AND s.active
                ) ORDER BY w.starts_at,w.service_id,w.area_id), '[]'::jsonb)
                FROM availability_windows w JOIN service_coverage c USING (organization_id,service_id,area_id)
                JOIN organization_services s ON s.organization_id=w.organization_id AND s.id=w.service_id
                WHERE w.organization_id=p.organization_id AND w.membership_id=p.membership_id
            ) AS windows
            FROM technician_preferences p WHERE p.organization_id=%s AND p.membership_id=%s
        """, (organization, member)).fetchone()
        response.headers["Cache-Control"] = "no-store"
        return preferences or {
            "available": False, "location_at": None, "latitude": None, "longitude": None, "windows": [],
        }

    return router
