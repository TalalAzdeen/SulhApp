import os
from dataclasses import dataclass, field
from typing import Mapping
from urllib.parse import urlsplit

from psycopg import ProgrammingError
from psycopg.conninfo import conninfo_to_dict


@dataclass(frozen=True)
class Settings:
    environment: str
    database_url: str = field(repr=False)
    body_limit_bytes: int = 1_048_576
    requests_per_minute: int = 120
    oidc_issuer: str | None = None
    oidc_audience: str | None = None
    osrm_origin: str | None = None
    moyasar_test_key: str | None = field(default=None, repr=False)
    moyasar_webhook_secret: str | None = field(default=None, repr=False)

    def __post_init__(self) -> None:
        key, secret = self.moyasar_test_key, self.moyasar_webhook_secret
        if key is None and secret is None:
            return
        if self.environment not in {"local", "test", "staging"}:
            raise ValueError("Moyasar sandbox payments cannot run in production")
        if (
            not key or not key.isascii() or not key.startswith("sk_test_")
            or not key.removeprefix("sk_test_").isalnum()
            or not secret or not 16 <= len(secret) <= 256 or secret == key
        ):
            raise ValueError("Moyasar requires a test key and a distinct webhook secret")

    @classmethod
    def load(cls, environ: Mapping[str, str] | None = None) -> "Settings":
        env = os.environ if environ is None else environ
        environment = env.get("APP_ENV", "")
        if environment not in {"local", "test", "staging", "production"}:
            raise ValueError("APP_ENV must be local, test, staging, or production")
        database_url = env.get("DATABASE_URL", "")
        try:
            connection = conninfo_to_dict(database_url)
        except (ProgrammingError, ValueError):
            raise ValueError("DATABASE_URL must be a valid PostgreSQL URL") from None
        if (
            not database_url.startswith(("postgres://", "postgresql://"))
            or not connection.get("dbname")
            or not (connection.get("host") or connection.get("hostaddr"))
        ):
            raise ValueError("DATABASE_URL must identify a PostgreSQL host and database")
        issuer = env.get("OIDC_ISSUER") or None
        audience = env.get("OIDC_AUDIENCE") or None
        if bool(issuer) != bool(audience):
            raise ValueError("OIDC_ISSUER and OIDC_AUDIENCE must be configured together")
        if issuer:
            try:
                parsed = urlsplit(issuer)
                allowed = parsed.scheme == "https" or (
                    parsed.scheme == "http" and environment in {"local", "test"}
                    and parsed.hostname in {"localhost", "127.0.0.1", "::1"}
                )
            except ValueError:
                allowed = False
            if (
                not allowed or not parsed.hostname or parsed.username or parsed.password
                or parsed.query or parsed.fragment or issuer.endswith("/")
            ):
                raise ValueError("OIDC_ISSUER must be a trusted HTTPS issuer URL")
        osrm = env.get("OSRM_ORIGIN") or None
        if osrm:
            try:
                origin = urlsplit(osrm)
                allowed_origin = (
                    origin.scheme == "https" or (origin.scheme == "http" and environment in {"local", "test"}
                    and origin.hostname in {"localhost", "127.0.0.1", "::1"})
                ) and origin.hostname and (origin.port is None or origin.port > 0)
            except ValueError:
                allowed_origin = False
            if (
                not allowed_origin or origin.username is not None or origin.password is not None
                or origin.path not in {"", "/"} or origin.query or origin.fragment
            ):
                raise ValueError("OSRM_ORIGIN must be a trusted HTTPS origin")
        return cls(
            environment, database_url,
            _integer(env, "BODY_LIMIT_BYTES", 1_048_576, 256, 16 * 1024 * 1024),
            _integer(env, "REQUESTS_PER_MINUTE", 120, 1, 100_000),
            issuer, audience, osrm.rstrip("/") if osrm else None,
            env.get("MOYASAR_TEST_SECRET_KEY"), env.get("MOYASAR_TEST_WEBHOOK_SECRET"),
        )


def _integer(env: Mapping[str, str], key: str, default: int, minimum: int, maximum: int) -> int:
    try:
        value = int(env.get(key, str(default)))
    except ValueError:
        raise ValueError(f"{key} must be an integer") from None
    if not minimum <= value <= maximum:
        raise ValueError(f"{key} outside supported range")
    return value
