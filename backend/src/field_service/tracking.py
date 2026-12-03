from datetime import datetime, timedelta, timezone
from typing import Annotated, Literal
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Response
from pydantic import AwareDatetime, BaseModel, Field, ValidationError

from .access import active_session_user, authenticated_exchange, order_subject
from .config import Settings
from .routing_provider import Estimate, estimate_route
from .service_models import Latitude, Longitude, Payload


class Point(Payload):
    sequence: Annotated[int, Field(ge=0, le=2**63 - 1)]
    captured_at: AwareDatetime
    latitude: Latitude
    longitude: Longitude
    accuracy_meters: Annotated[float, Field(ge=0, allow_inf_nan=False)]


class ActiveTracking(BaseModel):
    session_id: UUID
    last_sequence: int | None


class VisibleLocation(BaseModel):
    status: Literal["inactive", "awaiting_point", "available"]
    session_id: UUID | None = None
    point: Point | None = None


class Destination(BaseModel):
    latitude: Latitude
    longitude: Longitude


class TripRoute(BaseModel):
    status: Literal["available", "awaiting_location", "unavailable"]
    estimate: Estimate | None = None


def _visible_location(db, order, user, *, lock=True):
    row, engagement, _ = order_subject(db, order, user, lock=lock)
    if row["state"] != "en_route" or engagement is None:
        return row, VisibleLocation(status="inactive")
    current = db.execute("""
        SELECT s.id AS session_id,l.sequence,l.captured_at,l.latitude,l.longitude,l.accuracy_meters
        FROM tracking_sessions s
        JOIN technician_assignments a ON a.id=s.assignment_id
        JOIN memberships m ON m.id=a.membership_id
        JOIN visits v ON v.id=a.visit_id
        LEFT JOIN latest_locations l ON l.session_id=s.id
        WHERE v.engagement_id=%s AND m.state='active' AND m.role_key='technician'
            AND a.ended_at IS NULL AND s.ended_at IS NULL
            AND s.expires_at > statement_timestamp()
        ORDER BY s.started_at DESC,s.id LIMIT 1
    """, (engagement["id"],)).fetchone()
    if current is None:
        return row, VisibleLocation(status="inactive")
    session_id = current.pop("session_id")
    if current["sequence"] is None:
        return row, VisibleLocation(status="awaiting_point", session_id=session_id)
    return row, VisibleLocation(status="available", session_id=session_id, point=Point(**current))


def _active_session(db, order, user, session=None, *, lock=False):
    row, engagement, role = order_subject(db, order, user, lock=lock)
    if role != "technician" or engagement is None:
        raise HTTPException(404)
    if row["state"] != "en_route":
        raise HTTPException(409)
    current = db.execute("""
        SELECT s.id AS session_id,l.sequence AS last_sequence FROM tracking_sessions s
        JOIN technician_assignments a ON a.id=s.assignment_id
        JOIN memberships m ON m.id=a.membership_id
        JOIN visits v ON v.id=a.visit_id
        LEFT JOIN latest_locations l ON l.session_id=s.id
        WHERE (%s::uuid IS NULL OR s.id=%s) AND s.organization_id=%s AND v.engagement_id=%s
            AND m.user_id=%s AND m.state='active' AND m.role_key='technician'
            AND a.ended_at IS NULL AND s.ended_at IS NULL
            AND s.expires_at > statement_timestamp()
        ORDER BY s.started_at DESC,s.id LIMIT 1
    """, (session, session, engagement["organization_id"], engagement["id"], user)).fetchone()
    if current is None:
        raise HTTPException(404)
    return current


def tracking_router(settings: Settings) -> APIRouter:
    router = APIRouter(prefix="/v1")
    context = Depends(authenticated_exchange(settings))

    @router.get("/orders/{order}/tracking", response_model=ActiveTracking)
    def current_tracking(order: UUID, response: Response, auth=context):
        db, user, _ = auth
        response.headers["Cache-Control"] = "no-store"
        return _active_session(db, order, user)

    @router.get("/orders/{order}/tracking/location", response_model=VisibleLocation)
    def latest_location(order: UUID, response: Response, auth=context):
        db, user, _ = auth
        response.headers["Cache-Control"] = "no-store"
        _, location = _visible_location(db, order, user)
        return location

    @router.get("/orders/{order}/tracking/route", response_model=TripRoute)
    def tracking_route(order: UUID, response: Response, auth=context):
        db, user, digest = auth
        response.headers["Cache-Control"] = "no-store"
        row, location = _visible_location(db, order, user, lock=False)
        point = location.point
        if point is None or datetime.now(timezone.utc) - point.captured_at > timedelta(minutes=2):
            return TripRoute(status="awaiting_location")
        if settings.osrm_origin is None:
            return TripRoute(status="unavailable")
        try:
            destination = Destination.model_validate(row["address_snapshot"])
        except ValidationError:
            return TripRoute(status="unavailable")
        # End the read transaction before reaching the provider. Recheck session,
        # assignment and point before returning geometry from outside the process.
        db.commit()
        estimate = estimate_route(settings.osrm_origin, (point.longitude, point.latitude),
                                  (destination.longitude, destination.latitude))
        active_session_user(db, digest)
        _, current = _visible_location(db, order, user)
        if current != location:
            return TripRoute(status="awaiting_location")
        return TripRoute(status="available" if estimate else "unavailable", estimate=estimate)

    @router.delete("/orders/{order}/tracking/{session}", status_code=204)
    def stop_tracking(order: UUID, session: UUID, auth=context):
        db, user, _ = auth
        _active_session(db, order, user, session, lock=True)
        db.execute(
            "UPDATE tracking_sessions SET ended_at=statement_timestamp() WHERE id=%s",
            (session,),
        )
        return Response(status_code=204, headers={"Cache-Control": "no-store"})

    @router.post("/orders/{order}/tracking/{session}/points", status_code=204)
    def record_point(order: UUID, session: UUID, point: Point, auth=context):
        db, user, _ = auth
        _active_session(db, order, user, session, lock=True)

        values = (session, point.sequence, point.captured_at, point.latitude,
                  point.longitude, point.accuracy_meters)
        saved = db.execute("SELECT save_latest_location(%s,%s,%s,%s,%s,%s) AS saved", values).fetchone()
        if not saved["saved"] and not db.execute("""
            SELECT 1 FROM latest_locations WHERE session_id=%s AND sequence=%s
                AND captured_at=%s AND latitude=%s AND longitude=%s AND accuracy_meters=%s
        """, values).fetchone():
            raise HTTPException(409)
        return Response(status_code=204, headers={"Cache-Control": "no-store"})

    return router
