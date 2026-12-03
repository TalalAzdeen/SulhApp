from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Query, Response

from .access import authenticated_exchange
from .service_models import Payload


class NotificationPreferences(Payload):
    order_events: bool
    payment_events: bool


def queue_device_notifications(db, key, event_type, order, state=None):
    payment = event_type == "payment.confirmed"
    db.execute("""
        INSERT INTO device_notifications (device_id,event_key,event_type,order_id,order_state)
        SELECT d.id,%s,%s,%s,%s
        FROM notification_recipients(%s,%s) r JOIN app_sessions s ON s.user_id=r.user_id
        JOIN users u ON u.id=s.user_id JOIN notification_devices d ON d.session_hash=s.token_hash
        WHERE s.revoked_at IS NULL AND s.expires_at>statement_timestamp() AND u.disabled_at IS NULL
            AND CASE WHEN %s THEN d.payment_events ELSE d.order_events END
        ON CONFLICT (device_id,event_key) DO NOTHING
    """, (key, event_type, order, state, order, payment, payment))


def current_device(db, installation, session):
    device = db.execute("""
        SELECT id FROM notification_devices WHERE installation=%s AND session_hash=%s
    """, (installation, session)).fetchone()
    if not device:
        raise HTTPException(404)
    return device["id"]


def notification_router(settings):
    router = APIRouter(prefix="/v1/notification-devices")
    context = Depends(authenticated_exchange(settings), scope="function")

    @router.put("/{installation}", response_model=NotificationPreferences)
    def register_device(installation: UUID, payload: NotificationPreferences, auth=context):
        db, _, session = auth
        if not db.execute("""
            SELECT 1 FROM app_sessions WHERE token_hash=%s AND revoked_at IS NULL
                AND expires_at>statement_timestamp() FOR SHARE
        """, (session,)).fetchone():
            raise HTTPException(401)
        db.execute("""
            INSERT INTO notification_devices (installation,session_hash,order_events,payment_events)
            VALUES (%s,%s,%s,%s) ON CONFLICT (session_hash,installation) DO UPDATE
            SET order_events=EXCLUDED.order_events,payment_events=EXCLUDED.payment_events
        """, (installation, session, payload.order_events, payload.payment_events))
        return payload

    @router.delete("/{installation}", status_code=204)
    def deregister_device(installation: UUID, auth=context):
        db, _, session = auth
        db.execute("DELETE FROM notification_devices WHERE installation=%s AND session_hash=%s",
                   (installation, session))
        return Response(status_code=204)

    @router.get("/{installation}/notifications")
    def list_notifications(installation: UUID, response: Response,
                           limit: Annotated[int, Query(ge=1, le=100)] = 30, auth=context):
        db, user, session = auth
        device = current_device(db, installation, session)
        response.headers["Cache-Control"] = "no-store"
        return db.execute("""
            SELECT n.id,n.event_type,n.order_id,n.order_state,n.created_at FROM device_notifications n
            JOIN notification_devices d ON d.id=n.device_id
            WHERE n.device_id=%s AND n.acknowledged_at IS NULL
                AND CASE WHEN n.event_type='payment.confirmed' THEN d.payment_events ELSE d.order_events END
                AND %s IN (SELECT user_id FROM notification_recipients(n.order_id,n.event_type='payment.confirmed'))
            ORDER BY n.id LIMIT %s
        """, (device, user, limit)).fetchall()

    @router.post("/{installation}/notifications/{notification}/ack", status_code=204)
    def acknowledge_notification(installation: UUID, notification: int, auth=context):
        db, user, session = auth
        device = current_device(db, installation, session)
        changed = db.execute("""
            UPDATE device_notifications
            SET acknowledged_at=coalesce(acknowledged_at,statement_timestamp())
            WHERE id=%s AND device_id=%s
                AND %s IN (SELECT user_id FROM notification_recipients(order_id,event_type='payment.confirmed'))
        """, (notification, device, user)).rowcount
        if not changed:
            raise HTTPException(404)
        return Response(status_code=204)

    return router
