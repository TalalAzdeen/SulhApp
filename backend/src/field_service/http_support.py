import logging
import re
import time
from collections import OrderedDict
from contextvars import ContextVar
from uuid import uuid4

from starlette.responses import JSONResponse

request_id = ContextVar("request_id", default=None)
logger = logging.getLogger("field_service.http")
FIELD_PART = re.compile(r"^[a-z][a-z0-9_]{0,47}$", re.ASCII)


def problem(code, *, fields=()):
    return {"error": {"code": code, "request_id": request_id.get(), "fields": list(fields)}}


class RequestPolicy:
    def __init__(self, app, *, body_limit: int, requests_per_minute: int):
        self.app = app
        self.body_limit = body_limit
        self.requests_per_minute = requests_per_minute
        self.counters: OrderedDict[str, tuple[int, int]] = OrderedDict()

    def throttled(self, client: str | None, window: int) -> bool:
        if client is None:
            return False
        while self.counters:
            oldest = next(iter(self.counters))
            if self.counters[oldest][0] == window:
                break
            self.counters.popitem(last=False)
        previous_window, count = self.counters.get(client, (window, 0))
        if previous_window == window and count >= self.requests_per_minute:
            return True
        if client not in self.counters and len(self.counters) >= 10_000:
            return True
        self.counters[client] = (window, count + 1)
        return False

    async def __call__(self, scope, receive, send):
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        correlation = uuid4().hex
        token = request_id.set(correlation)
        started = time.monotonic()
        status = 500
        response_started = False

        async def respond(message):
            nonlocal status, response_started
            if message["type"] == "http.response.start":
                status = message["status"]
                response_started = True
                message["headers"] = [*message.get("headers", []), (b"x-request-id", correlation.encode())]
            await send(message)

        async def reject(code, status_code, headers=None):
            response = JSONResponse(problem(code), status_code=status_code, headers=headers)
            await response(scope, receive, respond)

        try:
            raw_lengths = [value for key, value in scope["headers"] if key == b"content-length"]
            if raw_lengths:
                if len(raw_lengths) != 1 or len(raw_lengths[0]) > 16 or not raw_lengths[0].isdigit():
                    await reject("invalid_content_length", 400)
                    return
                if int(raw_lengths[0]) > self.body_limit:
                    await reject("body_too_large", 413)
                    return
            if not scope["path"].startswith("/health/"):
                client = scope.get("client")
                second = int(started)
                if self.throttled(client[0] if client else None, second // 60):
                    await reject("rate_limited", 429, {"Retry-After": str(60 - second % 60)})
                    return
            # Buffer at most the configured limit, including chunked requests.
            chunks = []
            received = 0
            while True:
                message = await receive()
                if message["type"] == "http.disconnect":
                    return
                data = message.get("body", b"")
                received += len(data)
                if received > self.body_limit:
                    await reject("body_too_large", 413)
                    return
                if data:
                    chunks.append(data)
                if not message.get("more_body", False):
                    break
            body = b"".join(chunks)

            async def buffered_receive():
                nonlocal body
                if body is None:
                    return await receive()
                first = body
                body = None
                return {"type": "http.request", "body": first, "more_body": False}

            await self.app(scope, buffered_receive, respond)
        except Exception as exc:
            logger.error("request_error id=%s exception=%s", correlation, type(exc).__name__)
            if response_started:
                raise
            await reject("internal_error", 500)
        finally:
            template = getattr(scope.get("route"), "path", "unmatched")
            logger.info(
                "request id=%s route=%s status=%d duration_ms=%d",
                correlation, template, status, round((time.monotonic() - started) * 1000),
            )
            request_id.reset(token)
