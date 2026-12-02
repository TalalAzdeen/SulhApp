import time

import jwt
import psycopg
from fastapi import APIRouter, Depends, HTTPException, Response
from jwt import PyJWKClient
from jwt.exceptions import InvalidTokenError, PyJWKClientConnectionError, PyJWKClientError

from .identity import SessionReply, _credential, _issue_session, _session_digest, bearer


def recovery_router(settings):
    router = APIRouter(prefix="/v1")
    keys = PyJWKClient(settings.oidc_issuer + "/protocol/openid-connect/certs", timeout=4) if settings.oidc_issuer else None

    @router.post("/auth/recover-session", status_code=201)
    def recover(response: Response, auth=Depends(bearer)) -> SessionReply:
        token = _credential(auth)
        if not keys:
            raise HTTPException(503)
        try:
            key = keys.get_signing_key_from_jwt(token)
            claims = jwt.decode(
                token, key.key, algorithms=["RS256"], issuer=settings.oidc_issuer, audience=settings.oidc_audience,
                options={"require": ["iss","aud","sub","exp","iat","jti","auth_time","email_verified"]},
            )
        except PyJWKClientConnectionError:
            raise HTTPException(503) from None
        except (InvalidTokenError, PyJWKClientError):
            raise HTTPException(401, headers={"WWW-Authenticate": "Bearer"}) from None
        if (
            claims.get("typ") != "Bearer" or claims["email_verified"] is not True
            or type(claims["auth_time"]) is not int or not 0 <= time.time() - claims["auth_time"] <= 300
            or not all(isinstance(claims[k], str) and 1 <= len(claims[k]) <= 255 for k in ("sub", "jti"))
        ):
            raise HTTPException(403)
        try:
            with psycopg.connect(settings.database_url, connect_timeout=2) as db:
                if not db.execute("SELECT 1 FROM identity_links WHERE provider=%s AND subject=%s",
                                  (claims["iss"],claims["sub"])).fetchone():
                    raise HTTPException(404)
                local = _issue_session(db, claims)
                digest = _session_digest(local.token)
                db.execute("""
                    UPDATE app_sessions SET revoked_at=now() WHERE user_id=(
                        SELECT user_id FROM app_sessions WHERE token_hash=%s
                    ) AND token_hash<>%s AND revoked_at IS NULL
                """, (digest,digest))
        except psycopg.Error:
            raise HTTPException(503) from None
        response.headers["Cache-Control"] = "no-store"
        return local

    return router
