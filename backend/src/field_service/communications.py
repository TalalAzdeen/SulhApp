from typing import Annotated
from uuid import UUID

from fastapi import APIRouter, Depends, HTTPException, Query, Response
from pydantic import Field, StringConstraints

from .access import authenticated_exchange, order_subject
from .config import Settings
from .service_models import Payload, Text


class Message(Payload):
    body: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=2000)]


class Ticket(Payload):
    subject: Text


class Review(Payload):
    rating: Annotated[int, Field(ge=1, le=5)]
    comment: Annotated[str, StringConstraints(strip_whitespace=True, min_length=1, max_length=1000)] | None = None


def communications_router(settings: Settings) -> APIRouter:
    router = APIRouter(prefix="/v1/orders")
    context = Depends(authenticated_exchange(settings))

    @router.get("/{order}/messages")
    def messages(order: UUID, response: Response, after: UUID | None = None,
                 limit: Annotated[int, Query(ge=1, le=100)] = 30, auth=context):
        db, user, _ = auth
        _, engagement, _ = order_subject(db, order, user, lock=True)
        if engagement is None:
            raise HTTPException(404)
        cursor = None
        if after is not None:
            cursor = db.execute("SELECT created_at FROM order_messages WHERE id=%s AND engagement_id=%s",
                                (after, engagement["id"])).fetchone()
            if cursor is None:
                raise HTTPException(404)
        after_time = cursor["created_at"] if cursor else None
        rows = db.execute("""
            SELECT id,sender_role,body,created_at FROM order_messages WHERE engagement_id=%s
            AND (%s::timestamptz IS NULL OR (created_at,id)>(%s,%s))
            ORDER BY created_at,id LIMIT %s
        """, (engagement["id"], after_time, after_time, after, limit + 1)).fetchall()
        response.headers["Cache-Control"] = "no-store"
        return {"items": rows[:limit], "after": rows[limit-1]["id"] if len(rows) > limit else None}

    @router.post("/{order}/messages", status_code=201)
    def send_message(order: UUID, payload: Message, response: Response, auth=context):
        db, user, _ = auth
        row, engagement, role = order_subject(db, order, user, lock=True)
        if engagement is None:
            raise HTTPException(404)
        if row["state"] in {"completed", "cancelled"}:
            raise HTTPException(409)
        response.headers["Cache-Control"] = "no-store"
        return db.execute("""
            INSERT INTO order_messages (organization_id,order_id,engagement_id,sender_id,sender_role,body)
            VALUES (%s,%s,%s,%s,%s,%s) RETURNING id,sender_role,body,created_at
        """, (engagement["organization_id"], order, engagement["id"], user, role, payload.body)).fetchone()

    @router.post("/{order}/support-tickets", status_code=201)
    def open_ticket(order: UUID, payload: Ticket, response: Response, auth=context):
        db, user, _ = auth
        order_subject(db, order, user, lock=True)
        response.headers["Cache-Control"] = "no-store"
        return db.execute("""
            INSERT INTO support_tickets (order_id,requester_id,subject) VALUES (%s,%s,%s)
            RETURNING id,order_id,subject,opened_at
        """, (order, user, payload.subject)).fetchone()

    @router.get("/{order}/support-tickets")
    def support_tickets(order: UUID, response: Response, auth=context):
        db, user, _ = auth
        order_subject(db, order, user, lock=True)
        response.headers["Cache-Control"] = "no-store"
        return db.execute("""
            SELECT id,order_id,subject,opened_at FROM support_tickets WHERE order_id=%s AND requester_id=%s
            ORDER BY opened_at DESC,id LIMIT 100
        """, (order, user)).fetchall()

    @router.post("/{order}/review", status_code=201)
    def create_review(order: UUID, payload: Review, response: Response, auth=context):
        db, user, _ = auth
        row, _, role = order_subject(db, order, user, lock=True)
        if role != "customer":
            raise HTTPException(404)
        if row["state"] != "completed":
            raise HTTPException(409)
        review = db.execute("""
            INSERT INTO order_reviews (order_id,customer_id,rating,comment) VALUES (%s,%s,%s,%s)
            ON CONFLICT (order_id) DO NOTHING RETURNING order_id,rating,comment,created_at
        """, (order, user, payload.rating, payload.comment)).fetchone()
        if review is None:
            raise HTTPException(409)
        response.headers["Cache-Control"] = "no-store"
        return review

    @router.get("/{order}/review")
    def read_review(order: UUID, response: Response, auth=context):
        db, user, _ = auth
        order_subject(db, order, user, lock=True)
        review = db.execute("SELECT order_id,rating,comment,created_at FROM order_reviews WHERE order_id=%s",
                            (order,)).fetchone()
        if review is None:
            raise HTTPException(404)
        response.headers["Cache-Control"] = "no-store"
        return review

    return router
