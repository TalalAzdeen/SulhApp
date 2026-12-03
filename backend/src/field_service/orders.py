import hashlib
import json
from datetime import datetime, timedelta, timezone
from typing import Annotated, Literal
from uuid import UUID

from fastapi import APIRouter, Depends, Header, HTTPException, Query, Response
from psycopg.types.json import Jsonb

from .access import authenticated_exchange, close_assignments, order_reply, order_subject, require_role
from .booking import lock_booking
from .service_models import (
    Extra, ExtraDecision, NewOrder, Offer, OrderResult, Quote, Reassign, Reschedule, TechnicianOffer, Transition,
)


def _eligible_services(db, organization, district, when):
    return [
        {key: value for key, value in row.items() if key != "scheduled_at"}
        for row in _available_services(db, organization, district, [when])
    ]


def _available_services(db, organization, district, times, *, service=None, limit=None):
    return db.execute("""
        SELECT s.id,s.service_type_id,s.amount_minor,s.currency,s.duration_minutes,a.id AS area_id,slot.scheduled_at
        FROM service_areas a JOIN service_coverage c ON c.area_id=a.id AND c.organization_id=a.organization_id
        JOIN organization_services s ON s.id=c.service_id AND s.organization_id=c.organization_id
        CROSS JOIN unnest(%s::timestamptz[]) AS slot(scheduled_at)
        WHERE a.organization_id=%s AND a.code=%s AND s.id=coalesce(%s::uuid,s.id) AND c.active AND s.active
          AND EXISTS (
            SELECT 1 FROM availability_windows w JOIN memberships m ON m.id=w.membership_id
            JOIN technician_profiles t ON t.user_id=m.user_id
            JOIN technician_preferences p ON p.organization_id=m.organization_id AND p.membership_id=m.id
            JOIN users u ON u.id=m.user_id
            WHERE w.organization_id=s.organization_id AND w.service_id=s.id AND w.area_id=a.id
              AND m.state='active' AND t.state='approved' AND p.available AND u.disabled_at IS NULL
              AND w.starts_at<=slot.scheduled_at
              AND w.ends_at>=slot.scheduled_at + s.duration_minutes * interval '1 minute'
        ) AND booking_time_available(s.organization_id,slot.scheduled_at,
            slot.scheduled_at + s.duration_minutes * interval '1 minute')
        ORDER BY slot.scheduled_at,s.id LIMIT %s
    """, (times, organization, district, service, limit)).fetchall()


def _booking_timing(db, organization, service, scheduled_at):
    timing = db.execute("""
        SELECT %s::timestamptz + s.duration_minutes * interval '1 minute' AS scheduled_until,b.timezone
        FROM organization_services s LEFT JOIN organization_booking_settings b USING (organization_id)
        WHERE s.organization_id=%s AND s.id=%s AND s.active
          AND booking_time_available(s.organization_id,%s,%s + s.duration_minutes * interval '1 minute')
        FOR SHARE OF s
    """, (scheduled_at, organization, service, scheduled_at, scheduled_at)).fetchone()
    if not timing:
        raise HTTPException(409)
    return timing


def _engage(db, order, organization, service, amount, currency, scheduled_at):
    lock_booking(db, organization)
    timing = _booking_timing(db, organization, service, scheduled_at)
    engagement = db.execute("""
        INSERT INTO provider_engagements (organization_id,order_id,service_id,amount_minor,currency)
        VALUES (%s,%s,%s,%s,%s) RETURNING *
    """, (organization, order, service, amount, currency)).fetchone()
    db.execute("""
        INSERT INTO visits (organization_id,order_id,engagement_id,scheduled_at,scheduled_until,booking_timezone)
        VALUES (%s,%s,%s,%s,%s,%s)
    """, (organization, order, engagement["id"], scheduled_at, timing["scheduled_until"], timing["timezone"]))
    return engagement


def _update_state(db, order, user, status, reason):
    return db.execute("""
        UPDATE service_orders SET state=%s,version=version+1,changed_by=%s,change_reason=%s
        WHERE id=%s RETURNING *
    """, (status,user,reason,order)).fetchone()


def _lock_order(db, order):
    row = db.execute("SELECT * FROM service_orders WHERE id=%s FOR UPDATE", (order,)).fetchone()
    if not row:
        raise HTTPException(404)
    return row


def _cancel_provider_offers(db, order, keep=None):
    db.execute("""
        UPDATE provider_offers SET state='cancelled'
        WHERE order_id=%s AND state IN ('offered','transfer_ready') AND (%s::uuid IS NULL OR id<>%s)
    """, (order,keep,keep))


def _candidates(db, order, engagement):
    return db.execute("""
        SELECT m.id AS membership_id,
          2 * asin(least(1.0, sqrt(
             power(sin(radians((p.latitude-(%s)::float8)/2)),2)
             + cos(radians(p.latitude))*cos(radians((%s)::float8))
               * power(sin(radians((p.longitude-(%s)::float8)/2)),2)
          ))) * 6371 AS distance_km
        FROM technician_preferences p JOIN memberships m ON m.id=p.membership_id
        JOIN technician_profiles t ON t.user_id=m.user_id
        JOIN users u ON u.id=m.user_id
        JOIN organization_services s ON s.id=%s
        WHERE p.organization_id=%s AND p.available
          AND p.location_at >= statement_timestamp()-interval '10 minutes'
          AND m.state='active' AND t.state='approved' AND u.disabled_at IS NULL
          AND NOT EXISTS (
              SELECT 1 FROM technician_offers f JOIN visits v ON v.id=f.visit_id
              WHERE v.engagement_id=%s AND f.membership_id=m.id
                AND (f.state IN ('declined','expired') OR (f.state='offered' AND f.expires_at<=now()))
          )
          AND EXISTS (
              SELECT 1 FROM availability_windows w JOIN service_areas a ON a.id=w.area_id
              WHERE w.membership_id=m.id AND w.service_id=s.id AND a.code=%s
                AND w.starts_at<=%s AND w.ends_at>=%s + s.duration_minutes * interval '1 minute'
          )
        ORDER BY distance_km,m.id
    """, (
        order["address_snapshot"].get("latitude"),
        order["address_snapshot"].get("latitude"),
        order["address_snapshot"].get("longitude"),
        engagement["service_id"],engagement["organization_id"],engagement["id"],
        order["district_code"],order["scheduled_at"],order["scheduled_at"],
    )).fetchall()


def order_router(settings):
    router = APIRouter(prefix="/v1")
    context = Depends(authenticated_exchange(settings), scope="function")

    @router.get("/organizations/{organization}/catalog")
    def catalog(organization: UUID, district: str, scheduled_at: datetime, service_id: UUID | None = None, auth=context):
        db, _, _ = auth
        org = db.execute("SELECT state FROM organizations WHERE id=%s", (organization,)).fetchone()
        if not org:
            raise HTTPException(404)
        if org["state"] != "active":
            return {"status": "organization_unavailable", "services": []}
        if scheduled_at.tzinfo is None:
            raise HTTPException(422)
        if not db.execute("SELECT 1 FROM service_areas WHERE organization_id=%s AND code=%s",
                          (organization,district)).fetchone():
            return {"status": "district_not_covered", "services": []}
        results = _available_services(db, organization, district, [scheduled_at], service=service_id)
        if results:
            return {"status": "available", "services": [
                {key: value for key, value in row.items() if key != "scheduled_at"} for row in results
            ]}
        reply = {"status": "no_availability", "services": []}
        policy = db.execute("SELECT timezone FROM organization_booking_settings WHERE organization_id=%s",
                            (organization,)).fetchone()
        base = max(scheduled_at.astimezone(timezone.utc), datetime.now(timezone.utc))
        interval = timedelta(minutes=15)
        if policy and base < datetime.max.replace(tzinfo=timezone.utc) - timedelta(days=7, minutes=15):
            next_quarter = base.replace(second=0, microsecond=0) + timedelta(minutes=15 - base.minute % 15)
            upcoming = [next_quarter + interval * index for index in range(7 * 24 * 4)]
            reply["timezone"] = policy["timezone"]
            reply["alternatives"] = [
                {"scheduled_at": row["scheduled_at"], "service_id": row["id"]}
                for row in _available_services(db, organization, district, upcoming, service=service_id, limit=5)
            ]
        return reply

    @router.post("/quotes", status_code=201)
    def quote(payload: Quote, auth=context):
        db, user, _ = auth
        if payload.scheduled_at <= datetime.now(timezone.utc):
            raise HTTPException(422)
        org = db.execute("SELECT state FROM organizations WHERE id=%s", (payload.organization_id,)).fetchone()
        if not org or org["state"] != "active":
            raise HTTPException(404)
        choices = _eligible_services(db,payload.organization_id,payload.district_code,payload.scheduled_at)
        service = next((item for item in choices if item["id"]==payload.service_id),None)
        if not service:
            raise HTTPException(409)
        return db.execute("""
            INSERT INTO service_quotes (customer_id,organization_id,service_id,area_id,scheduled_at,
                amount_minor,currency,expires_at)
            VALUES (%s,%s,%s,%s,%s,%s,%s,now()+interval '15 minutes')
            RETURNING id,amount_minor,currency,expires_at
        """, (user,payload.organization_id,payload.service_id,service["area_id"],payload.scheduled_at,
              service["amount_minor"],service["currency"])).fetchone()

    @router.post("/orders", status_code=201, response_model=OrderResult)
    def create_order(payload: NewOrder, key: Annotated[str, Header(alias="Idempotency-Key", min_length=1, max_length=128)], auth=context):
        db, user, _ = auth
        canonical = json.dumps(payload.model_dump(mode="json"),sort_keys=True)
        digest = hashlib.sha256(canonical.encode()).hexdigest()
        db.execute("""
            INSERT INTO idempotency_keys (account_id,operation,request_key,request_hash)
            VALUES (%s,'order.create',%s,%s) ON CONFLICT DO NOTHING
        """, (user,key,digest))
        reservation = db.execute("""
            SELECT request_hash,response FROM idempotency_keys
            WHERE account_id=%s AND operation='order.create' AND request_key=%s FOR UPDATE
        """, (user,key)).fetchone()
        if reservation["request_hash"] != digest:
            raise HTTPException(409)
        if reservation["response"] is not None:
            return reservation["response"]
        if payload.scheduled_at <= datetime.now(timezone.utc):
            raise HTTPException(422)
        address = db.execute("""
            SELECT district_code,street,latitude,longitude FROM customer_addresses WHERE id=%s AND user_id=%s
        """, (payload.address_id,user)).fetchone()
        if not address or not db.execute("SELECT 1 FROM service_types WHERE id=%s", (payload.service_type_id,)).fetchone():
            raise HTTPException(404)
        accepted = None
        if payload.quote_id:
            accepted = db.execute("""
                SELECT q.*,s.service_type_id,s.amount_minor AS current_price,s.currency AS current_currency,
                       a.code
                FROM service_quotes q JOIN organization_services s ON s.id=q.service_id
                JOIN service_areas a ON a.id=q.area_id JOIN organizations o ON o.id=q.organization_id
                WHERE q.id=%s AND q.customer_id=%s AND q.expires_at>statement_timestamp()
                    AND q.consumed_at IS NULL AND s.active AND o.state='active'
                FOR UPDATE OF q FOR SHARE OF s,o
            """, (payload.quote_id,user)).fetchone()
            if (
                not accepted or accepted["current_price"]!=accepted["amount_minor"]
                or accepted["current_currency"]!=accepted["currency"] or accepted["service_type_id"]!=payload.service_type_id
                or accepted["scheduled_at"]!=payload.scheduled_at or accepted["code"]!=address["district_code"]
            ):
                raise HTTPException(409)
            choices = _eligible_services(db,accepted["organization_id"],accepted["code"],payload.scheduled_at)
            if not any(choice["id"]==accepted["service_id"] for choice in choices):
                raise HTTPException(409)
        order = db.execute("""
            INSERT INTO service_orders (customer_id,service_type_id,address_snapshot,changed_by,scheduled_at,
                district_code,amount_minor,currency)
            VALUES (%s,%s,%s,%s,%s,%s,%s,%s) RETURNING *
        """, (user,payload.service_type_id,Jsonb(address),user,payload.scheduled_at,address["district_code"],
              accepted["amount_minor"] if accepted else None,accepted["currency"] if accepted else None)).fetchone()
        engagement = None
        if accepted:
            engagement = _engage(db,order["id"],accepted["organization_id"],accepted["service_id"],
                                 accepted["amount_minor"],accepted["currency"],payload.scheduled_at)
            db.execute("UPDATE service_quotes SET consumed_at=now() WHERE id=%s", (payload.quote_id,))
        reply = order_reply(order,engagement)
        result = OrderResult.model_validate(reply).model_dump(mode="json")
        db.execute("""
            UPDATE idempotency_keys SET response=%s WHERE account_id=%s AND operation='order.create' AND request_key=%s
        """, (Jsonb(result),user,key))
        return result

    @router.get("/orders")
    def list_orders(
        after: UUID | None = None,
        limit: Annotated[int, Query(ge=1, le=100)] = 30,
        scope: Literal["all", "customer", "technician", "organization"] = "all",
        organization: UUID | None = None,
        auth=context,
    ):
        db, user, _ = auth
        if (scope == "organization") != (organization is not None):
            raise HTTPException(422)
        if organization is not None:
            require_role(db, user, organization, ("owner", "operations"), lock=True)
        rows = db.execute("""
            SELECT o.id FROM service_orders o WHERE (%s::uuid IS NULL OR o.id>%s) AND (
                (%s IN ('all','customer') AND o.customer_id=%s) OR EXISTS (
                    SELECT 1 FROM provider_engagements e JOIN organizations z ON z.id=e.organization_id
                    JOIN memberships m ON m.organization_id=e.organization_id
                    WHERE e.order_id=o.id AND e.ended_at IS NULL AND z.state='active'
                      AND (%s::uuid IS NULL OR e.organization_id=%s)
                      AND m.user_id=%s AND m.state='active' AND (
                        (%s IN ('all','organization') AND m.role_key IN ('owner','operations')) OR (
                           %s IN ('all','technician') AND m.role_key='technician' AND EXISTS (
                             SELECT 1 FROM visits v JOIN technician_assignments a ON a.visit_id=v.id
                             WHERE v.engagement_id=e.id AND a.membership_id=m.id AND a.ended_at IS NULL
                           )
                        )
                      )
                )
            ) ORDER BY o.id LIMIT %s
        """, (after, after, scope, user, organization, organization, user, scope, scope, limit)).fetchall()
        replies = []
        for item in rows:
            try:
                row, engagement, _ = order_subject(db,item["id"],user)
            except HTTPException as exc:
                if exc.status_code != 404:
                    raise
                continue
            replies.append(order_reply(row,engagement))
        return {"items": replies, "after": rows[-1]["id"] if len(rows)==limit else None}

    @router.get("/orders/{order}", response_model=OrderResult)
    def get_order(order: UUID, auth=context):
        db, user, _ = auth
        row, engagement, _ = order_subject(db,order,user)
        return order_reply(row,engagement)

    @router.get("/organizations/{organization}/orders/export")
    def export_orders(organization: UUID, auth=context):
        db, user, _ = auth
        require_role(db,user,organization,("owner","operations"))
        return db.execute("""
            SELECT o.public_reference,o.state,e.amount_minor,e.currency
            FROM provider_engagements e JOIN service_orders o ON o.id=e.order_id
            WHERE e.organization_id=%s AND e.ended_at IS NULL ORDER BY o.id LIMIT 1000
        """, (organization,)).fetchall()

    @router.get("/orders/{order}/attachments/{attachment}")
    def attachment_metadata(order: UUID, attachment: UUID, auth=context):
        db, user, _ = auth
        _, engagement, role = order_subject(db,order,user)
        if not engagement:
            raise HTTPException(404)
        info = db.execute("""
            SELECT id,purpose FROM attachments WHERE id=%s AND order_id=%s AND engagement_id=%s
            AND (%s<>'technician' OR owner_id=%s)
        """, (attachment,order,engagement["id"],role,user)).fetchone()
        if not info:
            raise HTTPException(404)
        return info

    @router.get("/orders/{order}/events")
    def events(
        order: UUID,
        after: Annotated[int, Query(ge=0, le=2**31 - 1)] = 0,
        last_event_id: Annotated[int | None, Header(alias="Last-Event-ID", ge=0, le=2**31 - 1)] = None,
        auth=context,
    ):
        db, user, _ = auth
        order_subject(db,order,user,lock=True)
        cursor = max(after, last_event_id or 0)
        rows = db.execute("""
            SELECT version,state,occurred_at FROM order_events
            WHERE order_id=%s AND version>%s ORDER BY version LIMIT 100
        """, (order,cursor)).fetchall()
        # Each bounded feed request rechecks membership and assignment before it
        # returns events. Clients reconnect with the last version.
        data = "".join(
            f"id: {item['version']}\nevent: order.changed\ndata: {json.dumps(item,default=str)}\n\n"
            for item in rows
        )
        return Response(data,media_type="text/event-stream",headers={"Cache-Control":"no-store"})

    @router.post("/organizations/{organization}/orders/{order}/provider-offers", status_code=201)
    def make_provider_offer(organization: UUID, order: UUID, payload: Offer, auth=context):
        db, actor, _ = auth
        row = _lock_order(db,order)
        # A customer or delegated platform reviewer initiates a candidate offer.
        if row["customer_id"] != actor and not db.execute(
            "SELECT 1 FROM platform_reviewers WHERE user_id=%s", (actor,),
        ).fetchone():
            raise HTTPException(404)
        if row["state"] in {"completed","cancelled"} or row["scheduled_at"] is None:
            raise HTTPException(409)
        active = db.execute("SELECT state FROM organizations WHERE id=%s", (organization,)).fetchone()
        if not active or active["state"]!="active":
            raise HTTPException(409)
        service = next((s for s in _eligible_services(db,organization,row["district_code"],row["scheduled_at"])
                        if s["id"]==payload.service_id and s["service_type_id"]==row["service_type_id"]),None)
        if not service:
            raise HTTPException(409)
        db.execute("""
            UPDATE provider_offers SET state='expired' WHERE organization_id=%s AND order_id=%s
            AND state IN ('offered','transfer_ready') AND expires_at<=now()
        """, (organization,order))
        return db.execute("""
            INSERT INTO provider_offers (organization_id,order_id,service_id,amount_minor,currency,expires_at)
            VALUES (%s,%s,%s,%s,%s,now()+interval '15 minutes')
            RETURNING id,state,amount_minor,currency,expires_at
        """, (organization,order,payload.service_id,service["amount_minor"],service["currency"])).fetchone()

    @router.get("/organizations/{organization}/provider-offers")
    def provider_queue(organization: UUID, auth=context):
        db, actor, _ = auth
        require_role(db,actor,organization,("owner","operations"))
        return db.execute("""
            SELECT f.id,f.order_id,f.amount_minor,f.currency,f.expires_at,o.district_code,
                   o.service_type_id,o.scheduled_at
            FROM provider_offers f JOIN service_orders o ON o.id=f.order_id
            WHERE f.organization_id=%s AND f.state='offered' AND f.expires_at>now()
            ORDER BY f.expires_at,f.id
        """, (organization,)).fetchall()

    @router.post("/organizations/{organization}/provider-offers/{offer}/accept", response_model=OrderResult)
    def accept_provider(organization: UUID, offer: UUID, auth=context):
        db, actor, _ = auth
        require_role(db,actor,organization,("owner","operations"),lock=True)
        lookup = db.execute("SELECT order_id FROM provider_offers WHERE id=%s AND organization_id=%s",
                            (offer,organization)).fetchone()
        if not lookup:
            raise HTTPException(404)
        row = _lock_order(db,lookup["order_id"])
        if row["state"]!="requested" or db.execute(
            "SELECT 1 FROM provider_engagements WHERE order_id=%s AND ended_at IS NULL", (row["id"],),
        ).fetchone():
            raise HTTPException(409)
        accepted = db.execute("""
            UPDATE provider_offers SET state='accepted' WHERE id=%s AND state='offered'
              AND expires_at>statement_timestamp() RETURNING *
        """, (offer,)).fetchone()
        if not accepted:
            raise HTTPException(409)
        service = next((item for item in _eligible_services(
            db,organization,row["district_code"],row["scheduled_at"],
        ) if item["id"]==accepted["service_id"]),None)
        if not service or service["amount_minor"]!=accepted["amount_minor"] or service["currency"]!=accepted["currency"]:
            raise HTTPException(409)
        engagement = _engage(db,row["id"],organization,accepted["service_id"],accepted["amount_minor"],
                             accepted["currency"],row["scheduled_at"])
        _cancel_provider_offers(db,row["id"],offer)
        return order_reply(row,engagement)

    @router.post("/organizations/{organization}/provider-offers/{offer}/authorize-transfer")
    def authorize_transfer(organization: UUID, offer: UUID, auth=context):
        db, actor, _ = auth
        require_role(db,actor,organization,("owner","operations"),lock=True)
        lookup = db.execute("SELECT order_id FROM provider_offers WHERE id=%s AND organization_id=%s",
                            (offer,organization)).fetchone()
        if not lookup:
            raise HTTPException(404)
        row = _lock_order(db,lookup["order_id"])
        if row["state"] not in {"assigned","en_route","arrived"} or not db.execute("""
            SELECT 1 FROM provider_engagements WHERE order_id=%s AND organization_id<>%s AND ended_at IS NULL
        """, (row["id"],organization)).fetchone():
            raise HTTPException(409)
        approved = db.execute("""
            UPDATE provider_offers SET state='transfer_ready'
            WHERE id=%s AND state='offered' AND expires_at>statement_timestamp() RETURNING id,state
        """, (offer,)).fetchone()
        if not approved:
            raise HTTPException(409)
        return approved

    @router.get("/orders/{order}/candidates")
    def candidates(order: UUID, auth=context):
        db, actor, _ = auth
        row, engagement, role = order_subject(db,order,actor)
        if role!="operations" or not engagement:
            raise HTTPException(404)
        return _candidates(db,row,engagement)

    @router.post("/orders/{order}/technician-offers", status_code=201)
    def offer_technician(order: UUID, payload: TechnicianOffer, auth=context):
        db, actor, _ = auth
        row, engagement, role = order_subject(db,order,actor,lock=True)
        if role!="operations" or not engagement:
            raise HTTPException(404)
        if row["state"]!="requested" or not any(
            person["membership_id"]==payload.membership_id for person in _candidates(db,row,engagement)
        ):
            raise HTTPException(409)
        visit = db.execute("""
            SELECT id FROM visits WHERE engagement_id=%s ORDER BY id LIMIT 1
        """, (engagement["id"],)).fetchone()
        db.execute("""
            UPDATE technician_offers SET state='expired'
            WHERE visit_id=%s AND state='offered' AND expires_at<=statement_timestamp()
        """, (visit["id"],))
        if db.execute("""
            SELECT 1 FROM technician_offers WHERE visit_id=%s AND membership_id=%s
            AND state='offered' AND expires_at>now()
        """, (visit["id"],payload.membership_id)).fetchone():
            raise HTTPException(409)
        return db.execute("""
            INSERT INTO technician_offers (organization_id,visit_id,membership_id,expires_at)
            VALUES (%s,%s,%s,now()+interval '5 minutes') RETURNING id,state,expires_at
        """, (engagement["organization_id"],visit["id"],payload.membership_id)).fetchone()

    @router.get("/technician-offers")
    def technician_queue(auth=context):
        db, actor, _ = auth
        return db.execute("""
            SELECT f.id,f.expires_at,o.district_code,o.scheduled_at,o.service_type_id
            FROM technician_offers f JOIN memberships m ON m.id=f.membership_id
            JOIN visits v ON v.id=f.visit_id JOIN service_orders o ON o.id=v.order_id
            JOIN provider_engagements e ON e.id=v.engagement_id
            JOIN organizations z ON z.id=e.organization_id
            WHERE m.user_id=%s AND m.state='active' AND f.state='offered'
              AND f.expires_at>now() AND e.ended_at IS NULL AND z.state='active'
            ORDER BY f.expires_at,f.id
        """, (actor,)).fetchall()

    @router.post("/technician-offers/{offer}/{decision}", response_model=OrderResult)
    def technician_decision(offer: UUID, decision: str, auth=context):
        db, actor, _ = auth
        if decision not in {"accept","decline"}:
            raise HTTPException(404)
        lookup = db.execute("""
            SELECT f.membership_id,f.organization_id,v.order_id,v.engagement_id,f.visit_id
            FROM technician_offers f JOIN visits v ON v.id=f.visit_id JOIN memberships m ON m.id=f.membership_id
            WHERE f.id=%s AND m.user_id=%s
        """, (offer,actor)).fetchone()
        if not lookup:
            raise HTTPException(404)
        row = _lock_order(db,lookup["order_id"])
        active = require_role(db,actor,lookup["organization_id"],("technician",),lock=True)
        if active["id"]!=lookup["membership_id"]:
            raise HTTPException(404)
        engagement = db.execute("""
            SELECT * FROM provider_engagements WHERE id=%s AND ended_at IS NULL
        """, (lookup["engagement_id"],)).fetchone()
        if not engagement or row["state"]!="requested":
            raise HTTPException(409)
        applied = db.execute("""
            UPDATE technician_offers SET state=%s WHERE id=%s AND state='offered'
            AND expires_at>statement_timestamp() RETURNING id
        """, ("accepted" if decision=="accept" else "declined",offer)).fetchone()
        if not applied:
            raise HTTPException(409)
        if decision=="accept":
            if not any(item["membership_id"]==lookup["membership_id"] for item in _candidates(db,row,engagement)):
                raise HTTPException(409)
            db.execute("""
                INSERT INTO technician_assignments (organization_id,visit_id,membership_id,offer_id)
                VALUES (%s,%s,%s,%s)
            """, (lookup["organization_id"],lookup["visit_id"],lookup["membership_id"],offer))
            db.execute("UPDATE technician_offers SET state='cancelled' WHERE visit_id=%s AND state='offered'",
                       (lookup["visit_id"],))
            row = _update_state(db,row["id"],actor,"assigned","technician_accepted")
        return order_reply(row,engagement)

    @router.post("/orders/{order}/transitions", response_model=OrderResult)
    def transition(order: UUID, payload: Transition, auth=context):
        db, actor, _ = auth
        row, engagement, role = order_subject(db,order,actor,lock=True)
        if payload.expected_version != row["version"]:
            raise HTTPException(409)
        status = payload.status
        technician_next = {"assigned":"en_route","en_route":"arrived","arrived":"in_progress","in_progress":"completed"}
        allowed = (
            role=="technician" and technician_next.get(row["state"])==status
            or role in {"customer","operations"} and status=="cancelled"
            and row["state"] in {"requested","assigned","en_route","arrived"}
        )
        if not allowed:
            raise HTTPException(409)
        if status in {"completed","cancelled"}:
            close_assignments(db,order)
            _cancel_provider_offers(db,order)
        elif status=="en_route":
            db.execute("""
                INSERT INTO tracking_sessions (organization_id,assignment_id,expires_at)
                SELECT a.organization_id,a.id,now()+interval '2 hours'
                FROM technician_assignments a
                JOIN visits v ON v.id=a.visit_id
                JOIN memberships m ON m.id=a.membership_id
                WHERE v.engagement_id=%s AND a.ended_at IS NULL
                    AND m.user_id=%s AND m.state='active' AND m.role_key='technician'
                ON CONFLICT (assignment_id) WHERE ended_at IS NULL DO NOTHING
            """, (engagement["id"],actor))
        elif status=="arrived":
            db.execute("""
                UPDATE tracking_sessions s SET ended_at=now()
                FROM technician_assignments a JOIN visits v ON v.id=a.visit_id
                WHERE s.assignment_id=a.id AND v.order_id=%s AND s.ended_at IS NULL
            """, (order,))
        return order_reply(_update_state(db,order,actor,status,None),engagement)

    @router.post("/orders/{order}/reschedule", response_model=OrderResult)
    def reschedule(order: UUID, payload: Reschedule, auth=context):
        db, actor, _ = auth
        row, engagement, role = order_subject(db, order, actor, lock=True)
        if role not in {"customer", "operations"}:
            raise HTTPException(404)
        if payload.scheduled_at <= datetime.now(timezone.utc):
            raise HTTPException(422)
        if row["state"] not in {"requested", "assigned"}:
            raise HTTPException(409)
        if row["scheduled_at"] == payload.scheduled_at:
            return order_reply(row, engagement)
        if row["version"] != payload.expected_version:
            raise HTTPException(409)
        if engagement:
            organization = engagement["organization_id"]
            service = engagement["service_id"]
            lock_booking(db, organization)
            # Ignore this visit's old reservation in the capacity check. A rejected
            # change rolls back the temporary release in the same transaction.
            visits = db.execute("UPDATE visits SET scheduled_until=NULL WHERE engagement_id=%s",
                                (engagement["id"],)).rowcount
            if visits != 1 or not _available_services(
                db, organization, row["district_code"], [payload.scheduled_at], service=service, limit=1,
            ):
                raise HTTPException(409)
            timing = _booking_timing(db, organization, service, payload.scheduled_at)
            db.execute("""
                UPDATE visits SET scheduled_at=%s,scheduled_until=%s,booking_timezone=%s WHERE engagement_id=%s
            """, (payload.scheduled_at, timing["scheduled_until"], timing["timezone"], engagement["id"]))
        close_assignments(db, order)
        _cancel_provider_offers(db, order)
        updated = db.execute("""
            UPDATE service_orders SET state='requested',scheduled_at=%s,version=version+1,
                changed_by=%s,change_reason='rescheduled' WHERE id=%s RETURNING *
        """, (payload.scheduled_at, actor, order)).fetchone()
        return order_reply(updated, engagement)

    @router.post("/orders/{order}/reassign", response_model=OrderResult)
    def reassign(order: UUID, payload: Reassign, auth=context):
        db, actor, _ = auth
        row, engagement, role = order_subject(db,order,actor,lock=True)
        if role!="operations" and not (role=="customer" and payload.provider_offer_id):
            raise HTTPException(404)
        if row["version"]!=payload.expected_version or row["state"] not in {"assigned","en_route","arrived"} or not engagement:
            raise HTTPException(409)
        new_offer = None
        if payload.provider_offer_id:
            if role!="customer":
                raise HTTPException(403)
            new_offer = db.execute("""
                SELECT f.* FROM provider_offers f JOIN organizations o ON o.id=f.organization_id
                WHERE f.id=%s AND f.order_id=%s AND f.state='transfer_ready' AND f.expires_at>now() AND o.state='active'
                FOR UPDATE OF f
            """, (payload.provider_offer_id,order)).fetchone()
            if not new_offer or new_offer["organization_id"]==engagement["organization_id"]:
                raise HTTPException(409)
            eligible = next((item for item in _eligible_services(
                db,new_offer["organization_id"],row["district_code"],row["scheduled_at"],
            ) if item["id"]==new_offer["service_id"]),None)
            if not eligible or eligible["amount_minor"]!=new_offer["amount_minor"] or eligible["currency"]!=new_offer["currency"]:
                raise HTTPException(409)
        close_assignments(db,order)
        if new_offer:
            db.execute("UPDATE provider_engagements SET ended_at=now() WHERE id=%s", (engagement["id"],))
            db.execute("UPDATE provider_offers SET state='accepted' WHERE id=%s", (new_offer["id"],))
            engagement = _engage(db,order,new_offer["organization_id"],new_offer["service_id"],
                                 new_offer["amount_minor"],new_offer["currency"],row["scheduled_at"])
            _cancel_provider_offers(db,order,new_offer["id"])
        return order_reply(_update_state(db,order,actor,"requested",payload.reason),engagement)

    @router.post("/orders/{order}/extras", status_code=201)
    def extra(order: UUID, payload: Extra, auth=context):
        db, actor, _ = auth
        row, engagement, role = order_subject(db,order,actor,lock=True)
        if role not in {"operations","technician"} or not engagement:
            raise HTTPException(404)
        if row["state"]!="in_progress":
            raise HTTPException(409)
        return db.execute("""
            INSERT INTO extra_work (order_id,item_key,amount_minor,currency,engagement_id,organization_id)
            VALUES (%s,%s,%s,%s,%s,%s) RETURNING id,amount_minor,currency,decision,version
        """, (order,payload.item_key,payload.amount_minor,engagement["currency"],engagement["id"],
              engagement["organization_id"])).fetchone()

    @router.put("/orders/{order}/extras/{item}/decision")
    def decide_extra(order: UUID, item: UUID, payload: ExtraDecision, auth=context):
        db, actor, _ = auth
        row, engagement, role = order_subject(db,order,actor,lock=True)
        if role!="customer" or not engagement:
            raise HTTPException(404)
        current = db.execute("""
            SELECT id,amount_minor,currency,version,decision,decided_by FROM extra_work
            WHERE id=%s AND order_id=%s AND engagement_id=%s FOR UPDATE
        """, (item,order,engagement["id"])).fetchone()
        if not current:
            raise HTTPException(404)
        if current["amount_minor"]!=payload.amount_minor:
            raise HTTPException(409)
        if current["decision"]==payload.decision and current["version"]==payload.version+1 and current["decided_by"]==actor:
            return {key:value for key,value in current.items() if key!="decided_by"}
        if current["version"]!=payload.version or current["decision"]!="pending" or row["state"]!="in_progress":
            raise HTTPException(409)
        return db.execute("""
            UPDATE extra_work SET version=version+1,decision=%s,decided_by=%s WHERE id=%s
            RETURNING id,amount_minor,currency,version,decision
        """, (payload.decision,actor,item)).fetchone()

    return router
