from fastapi import APIRouter, HTTPException
import psycopg
from psycopg.rows import dict_row


def payment_fee_router(settings):
    router = APIRouter(prefix="/v1/payments")

    @router.get("/fee-policy")
    def read_fee_policy():
        try:
            with psycopg.connect(settings.database_url, row_factory=dict_row, connect_timeout=2) as db:
                policy = db.execute("""
                    SELECT id,provider,environment,currency,rate_basis_points,effective_at
                    FROM payment_fee_policies WHERE environment='sandbox' AND provider='moyasar'
                        AND currency='SAR' AND effective_at<=statement_timestamp()
                    ORDER BY effective_at DESC LIMIT 1
                """).fetchone()
        except psycopg.OperationalError:
            raise HTTPException(503) from None
        if not policy:
            raise HTTPException(404)
        return policy

    return router
