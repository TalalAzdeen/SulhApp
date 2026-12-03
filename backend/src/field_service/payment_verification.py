import http.client
import json
from base64 import b64encode
from hmac import compare_digest
from typing import Annotated, Literal
from uuid import UUID

import psycopg
from fastapi import APIRouter, HTTPException, Response
from psycopg.rows import dict_row
from pydantic import BaseModel, Field, SecretStr, StrictBool, StrictInt

from .config import Settings
from .http_support import request_id


class PaymentReference(BaseModel):
    id: UUID


class AuthenticatedNotification(BaseModel):
    id: Annotated[str, Field(min_length=1, max_length=128)]
    secret_token: Annotated[SecretStr, Field(min_length=1, max_length=256)]


class MoyasarNotification(AuthenticatedNotification):
    type: Annotated[str, Field(min_length=1, max_length=64)]
    live: StrictBool
    data: PaymentReference


class WebhookChallenge(BaseModel):
    webhook_id: UUID
    verification_code: Annotated[SecretStr, Field(min_length=6, max_length=6)]


class MoyasarVerification(AuthenticatedNotification):
    type: Literal["webhook_verification"]
    live: StrictBool = False
    data: WebhookChallenge


class VerifiedPayment(BaseModel):
    id: UUID
    status: str
    amount: Annotated[StrictInt, Field(gt=0)]
    currency: Annotated[str, Field(pattern=r"^[A-Z]{3}$")]
    refunded: Annotated[StrictInt, Field(ge=0)]
    metadata: dict[str, str] | None = None
    live: StrictBool = False


def moyasar_request(
    method: str, path: str, key: str, payload: dict[str, str] | None = None,
) -> bytes:
    connection = http.client.HTTPSConnection("api.moyasar.com", timeout=5)
    credentials = b64encode((key + ":").encode("ascii")).decode("ascii")
    try:
        headers = {"Authorization": f"Basic {credentials}", "Accept": "application/json"}
        if payload is None:
            connection.request(method, path, headers=headers)
        else:
            headers["Content-Type"] = "application/json"
            connection.request(method, path, body=json.dumps(payload), headers=headers)
        response = connection.getresponse()
        if response.status in {400, 404, 422}:
            raise HTTPException(409)
        if not 200 <= response.status < 300:
            raise HTTPException(503)
        body = response.read(65_537)
        if len(body) > 65_536:
            raise HTTPException(503)
        return body
    except (OSError, http.client.HTTPException):
        raise HTTPException(503) from None
    finally:
        connection.close()


def fetch_test_payment(payment: UUID, key: str) -> VerifiedPayment:
    try:
        return VerifiedPayment.model_validate_json(moyasar_request("GET", f"/v1/payments/{payment}", key))
    except ValueError:
        raise HTTPException(503) from None


def confirm_payment(db, event_id: str, payment: VerifiedPayment) -> None:
    reference = db.execute("""
        SELECT id, order_id, amount_minor, currency FROM payment_references
        WHERE provider='moyasar' AND environment='sandbox' AND provider_reference=%s
            AND engagement_id IS NOT NULL AND organization_id IS NOT NULL
        FOR UPDATE
    """, (str(payment.id),)).fetchone()
    if not reference:
        raise HTTPException(409)
    if (
        payment.amount != reference["amount_minor"] or payment.currency != reference["currency"]
        or (payment.metadata or {}).get("order_id") != str(reference["order_id"])
    ):
        raise HTTPException(409)

    db.execute("""
        INSERT INTO payment_events (provider, environment, provider_event_id, payment_id)
        VALUES ('moyasar', 'sandbox', %s, %s) ON CONFLICT DO NOTHING
    """, (event_id, reference["id"]))
    recorded = db.execute("""
        SELECT payment_id FROM payment_events
        WHERE provider='moyasar' AND environment='sandbox' AND provider_event_id=%s
    """, (event_id,)).fetchone()
    if recorded["payment_id"] != reference["id"]:
        raise HTTPException(409)

    db.execute("""
        INSERT INTO payment_confirmations (payment_id, provider, environment, provider_event_id)
        VALUES (%s, 'moyasar', 'sandbox', %s) ON CONFLICT (payment_id) DO NOTHING
    """, (reference["id"], event_id))


def payment_verification_router(settings: Settings) -> APIRouter:
    router = APIRouter(prefix="/v1/payments")

    @router.post("/moyasar/test-webhook", status_code=204, response_class=Response)
    def verify_moyasar_test_payment(event: MoyasarVerification | MoyasarNotification) -> Response:
        key, secret = settings.moyasar_test_key, settings.moyasar_webhook_secret
        if not key or not secret:
            raise HTTPException(503)
        if not compare_digest(event.secret_token.get_secret_value().encode(), secret.encode()):
            raise HTTPException(403)
        if event.live:
            raise HTTPException(403)
        if isinstance(event, MoyasarVerification):
            code = event.data.verification_code.get_secret_value()
            if not code.isascii() or not code.isdigit():
                raise HTTPException(422)
            moyasar_request("POST", f"/v1/webhooks/{event.data.webhook_id}/verify", key, {"code": code})
            return Response(status_code=204)
        if event.type != "payment_paid":
            return Response(status_code=204)

        payment = fetch_test_payment(event.data.id, key)
        if payment.id != event.data.id or payment.live or payment.status != "paid" or payment.refunded:
            raise HTTPException(409)
        try:
            with psycopg.connect(settings.database_url, row_factory=dict_row, connect_timeout=2) as db:
                db.execute("SELECT set_config('field_service.request_id', %s, true)", (request_id.get() or "",))
                confirm_payment(db, event.id, payment)
        except psycopg.errors.CheckViolation:
            raise HTTPException(409) from None
        except (psycopg.OperationalError, psycopg.errors.SerializationFailure, psycopg.errors.DeadlockDetected):
            raise HTTPException(503) from None
        return Response(status_code=204)

    return router
