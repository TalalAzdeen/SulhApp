from fastapi import APIRouter, Depends, Response

from .access import authenticated_exchange


def publish_next_reminder(db):
    with db.transaction():
        return bool(db.execute("""
            WITH reminder AS (
                SELECT id FROM appointment_reminders WHERE state='pending' AND due_at<=statement_timestamp()
                ORDER BY due_at,id FOR UPDATE SKIP LOCKED LIMIT 1
            ), eligible AS (
                SELECT r.id,r.scheduled_at>statement_timestamp()
                    AND o.scheduled_at=r.scheduled_at AND o.state NOT IN ('completed','cancelled')
                    AND EXISTS (SELECT 1 FROM provider_engagements e WHERE e.order_id=o.id AND e.ended_at IS NULL)
                    AS valid
                FROM reminder next JOIN appointment_reminders r USING (id)
                JOIN service_orders o ON o.id=r.order_id
            )
            UPDATE appointment_reminders r
            SET state=CASE WHEN eligible.valid THEN 'published' ELSE 'expired' END,
                published_at=CASE WHEN eligible.valid THEN statement_timestamp() END
            FROM eligible WHERE r.id=eligible.id
        """).rowcount)


def reminder_router(settings):
    router = APIRouter(prefix="/v1")
    context = Depends(authenticated_exchange(settings), scope="function")

    @router.get("/appointments/reminders")
    def list_reminders(response: Response, auth=context):
        db, user, _ = auth
        response.headers["Cache-Control"] = "no-store"
        return db.execute("""
            SELECT r.id,r.order_id,r.scheduled_at,r.published_at
            FROM appointment_reminders r JOIN service_orders o ON o.id=r.order_id
            WHERE o.customer_id=%s AND r.state='published'
            ORDER BY r.published_at DESC,r.id LIMIT 100
        """, (user,)).fetchall()

    return router
