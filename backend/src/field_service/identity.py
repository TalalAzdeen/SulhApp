import hashlib
import secrets
from datetime import datetime, timedelta, timezone
from uuid import UUID

import jwt
import psycopg
from fastapi import APIRouter, Depends, HTTPException, Response
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
from jwt import PyJWKClient
from jwt.exceptions import InvalidTokenError, PyJWKClientConnectionError, PyJWKClientError
from pydantic import BaseModel

from .config import Settings

bearer = HTTPBearer(auto_error=False)


class SessionReply(BaseModel):
    token: str
    expires_at: datetime


class AccountReply(BaseModel):
    id: UUID


def _credential(auth: HTTPAuthorizationCredentials | None) -> str:
    if auth is None or not 1 <= len(auth.credentials) <= 8192 or auth.scheme.lower() != "bearer":
        raise HTTPException(401, headers={"WWW-Authenticate": "Bearer"})
    return auth.credentials


def _session_digest(token: str) -> bytes:
    return hashlib.sha256(token.encode()).digest()


def _issue_session(db, claims):
    issuer, subject, token_id = (claims[key] for key in ("iss", "sub", "jti"))
    expires = min(
        datetime.fromtimestamp(claims["exp"], timezone.utc),
        datetime.now(timezone.utc) + timedelta(minutes=15),
    )
    token = secrets.token_urlsafe(32)
    # Serialize provisioning for the same identity, including first login.
    db.execute("SELECT pg_advisory_xact_lock(hashtextextended(%s, 73419))", (issuer + "\n" + subject,))
    identity = db.execute("""
        SELECT u.id,u.disabled_at FROM identity_links i JOIN users u ON u.id=i.user_id
        WHERE i.provider=%s AND i.subject=%s FOR UPDATE OF u
    """, (issuer, subject)).fetchone()
    if identity:
        user_id, disabled_at = identity
        if disabled_at:
            raise HTTPException(403)
    else:
        name = claims.get("preferred_username")
        if not isinstance(name, str) or not name.strip() or len(name) > 120:
            name = "مستخدم جديد"
        user_id = db.execute("INSERT INTO users (display_name) VALUES (%s) RETURNING id", (name,)).fetchone()[0]
        db.execute("INSERT INTO identity_links VALUES (%s,%s,%s)", (issuer, subject, user_id))
    result = db.execute("""
        INSERT INTO app_sessions (token_hash,user_id,issuer,provider_token_id,expires_at)
        VALUES (%s,%s,%s,%s,%s)
        ON CONFLICT (issuer,provider_token_id) DO NOTHING
    """, (_session_digest(token), user_id, issuer, token_id, expires))
    if result.rowcount != 1:
        raise HTTPException(409)
    return SessionReply(token=token, expires_at=expires)


def identity_router(settings: Settings) -> APIRouter:
    router = APIRouter(prefix="/v1")
    keys = PyJWKClient(
        settings.oidc_issuer + "/protocol/openid-connect/certs", timeout=4,
    ) if settings.oidc_issuer else None

    @router.post("/auth/session", operation_id="exchange_provider_token", status_code=201)
    def exchange(response: Response, auth: HTTPAuthorizationCredentials | None = Depends(bearer)) -> SessionReply:
        if keys is None:
            raise HTTPException(503)
        token = _credential(auth)
        try:
            public_key = keys.get_signing_key_from_jwt(token)
            claims = jwt.decode(
                token, public_key.key, algorithms=["RS256"], issuer=settings.oidc_issuer,
                audience=settings.oidc_audience,
                options={"require": ["iss", "aud", "sub", "exp", "iat", "jti", "email_verified"]},
            )
        except PyJWKClientConnectionError:
            raise HTTPException(503) from None
        except (InvalidTokenError, PyJWKClientError):
            raise HTTPException(401, headers={"WWW-Authenticate": "Bearer"}) from None
        if (
            claims.get("typ") != "Bearer" or claims["email_verified"] is not True
            or not all(isinstance(claims[k], str) and 1 <= len(claims[k]) <= 255 for k in ("sub", "jti"))
        ):
            raise HTTPException(403)
        try:
            with psycopg.connect(settings.database_url, connect_timeout=2) as db:
                issued = _issue_session(db, claims)
        except psycopg.Error:
            raise HTTPException(503) from None
        response.headers["Cache-Control"] = "no-store"
        return issued

    @router.get("/me", operation_id="get_local_account")
    def me(response: Response, auth: HTTPAuthorizationCredentials | None = Depends(bearer)) -> AccountReply:
        token = _credential(auth)
        try:
            with psycopg.connect(settings.database_url, connect_timeout=2) as db:
                row = db.execute("""
                    SELECT u.id FROM app_sessions s JOIN users u ON u.id=s.user_id
                    WHERE s.token_hash=%s AND s.expires_at > now()
                      AND s.revoked_at IS NULL AND u.disabled_at IS NULL
                """, (_session_digest(token),)).fetchone()
        except psycopg.Error:
            raise HTTPException(503) from None
        if row is None:
            raise HTTPException(401, headers={"WWW-Authenticate": "Bearer"})
        response.headers["Cache-Control"] = "no-store"
        return AccountReply(id=row[0])

    @router.delete("/auth/session", operation_id="revoke_local_session", status_code=204)
    def logout(auth: HTTPAuthorizationCredentials | None = Depends(bearer)) -> Response:
        try:
            with psycopg.connect(settings.database_url, connect_timeout=2) as db:
                db.execute("""
                    UPDATE app_sessions SET revoked_at=now()
                    WHERE token_hash=%s AND revoked_at IS NULL
                """, (_session_digest(_credential(auth)),))
        except psycopg.Error:
            raise HTTPException(503) from None
        return Response(status_code=204, headers={"Cache-Control": "no-store"})

    return router
