from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Response
from pydantic import AwareDatetime, BaseModel, Field

from .access import authenticated_exchange, order_subject
from .config import Settings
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
