from typing import Literal

import psycopg
from fastapi import FastAPI, Request
from fastapi.exceptions import RequestValidationError
from pydantic import BaseModel, Field
from starlette.exceptions import HTTPException
from starlette.responses import JSONResponse

from .config import Settings
from .http_support import FIELD_PART, RequestPolicy, problem
from .identity import identity_router


class FieldIssue(BaseModel):
    field: str
    code: str


class ErrorDetail(BaseModel):
    code: str
    request_id: str
    fields: list[FieldIssue]


class ErrorResponse(BaseModel):
    error: ErrorDetail


class Live(BaseModel):
    status: Literal["ok"] = Field(examples=["ok"])


class Ready(BaseModel):
    status: Literal["ready", "unavailable"] = Field(examples=["ready"])


class Version(BaseModel):
    version: Literal["1"] = Field(examples=["1"])


def create_app(settings: Settings | None = None) -> FastAPI:
    settings = settings or Settings.load()
    app = FastAPI(
        title="Field Service Platform API",
        version="1.0.0",
        responses={
            413: {"model": ErrorResponse, "description": "Request body limit exceeded"},
            429: {"model": ErrorResponse, "description": "Rate limit exceeded",
                  "headers": {"Retry-After": {"schema": {"type": "integer"}}}},
        },
    )
    app.add_middleware(
        RequestPolicy, body_limit=settings.body_limit_bytes,
        requests_per_minute=settings.requests_per_minute,
    )

    @app.exception_handler(RequestValidationError)
    async def validation_error(_request: Request, exc: RequestValidationError):
        # Report declared field names and error type. Raw inputs are private.
        fields = []
        for failure in exc.errors():
            field = ".".join(
                part for part in failure["loc"]
                if isinstance(part, str) and FIELD_PART.fullmatch(part)
            ) if failure["type"] != "extra_forbidden" else ""
            fields.append({"field": field or "request", "code": failure["type"]})
        return JSONResponse(problem("invalid_request", fields=fields), status_code=422)

    @app.exception_handler(HTTPException)
    async def http_error(_request: Request, exc: HTTPException):
        codes = {401: "unauthenticated", 403: "forbidden", 404: "not_found",
                 405: "method_not_allowed", 409: "conflict", 503: "unavailable"}
        return JSONResponse(
            problem(codes.get(exc.status_code, "request_rejected")),
            status_code=exc.status_code, headers=exc.headers,
        )

    @app.get("/health/live", operation_id="liveness")
    def live() -> Live:
        return Live(status="ok")

    @app.get("/health/ready", operation_id="readiness", response_model=Ready, responses={503: {"model": Ready}})
    def ready() -> Ready | JSONResponse:
        try:
            with psycopg.connect(settings.database_url, connect_timeout=2) as db:
                db.execute("SELECT 1")
        except psycopg.Error:
            return JSONResponse({"status": "unavailable"}, status_code=503)
        return Ready(status="ready")

    @app.get("/v1/version", operation_id="api_version")
    def version() -> Version:
        return Version(version="1")

    app.include_router(identity_router(settings), responses={
        status: {"model": ErrorResponse} for status in (401, 403, 409, 503)
    })
    return app
