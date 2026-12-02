import json
import os
import unittest
from pathlib import Path
from unittest.mock import patch

import psycopg
from fastapi.testclient import TestClient
from pydantic import BaseModel, Field

from field_service.config import Settings
from field_service.main import create_app


class HTTPTests(unittest.TestCase):
    def setUp(self):
        self.settings = Settings(
            "test",
            os.environ.get("TEST_DATABASE_URL", "postgresql://test@127.0.0.1:1/unavailable"),
        )

    def test_configuration_fails_fast_and_hides_credentials(self):
        with self.assertRaisesRegex(ValueError, "APP_ENV"):
            create_app(Settings.load({}))
        for value in ("", "postgresql://", "sqlite:/private"):
            with self.subTest(value=value), self.assertRaisesRegex(ValueError, "DATABASE_URL"):
                Settings.load({"APP_ENV": "test", "DATABASE_URL": value})
        with self.assertRaisesRegex(ValueError, "REQUESTS_PER_MINUTE"):
            Settings.load({"APP_ENV": "test", "DATABASE_URL": self.settings.database_url, "REQUESTS_PER_MINUTE": "0"})
        credential = "test-secret-canary-382"
        settings = Settings.load(
            {"APP_ENV": "local", "DATABASE_URL": f"postgresql://user:{credential}@localhost/db"}
        )
        self.assertNotIn(credential, repr(settings))
        self.assertEqual(settings.environment, "local")

    def test_version_and_locked_openapi_contract(self):
        with TestClient(create_app(self.settings)) as client:
            self.assertEqual(client.get("/v1/version").json(), {"version": "1"})
            contract = client.get("/openapi.json").json()
        path = Path(__file__).resolve().parents[1] / "openapi/v1.json"
        self.assertEqual(contract, json.loads(path.read_text()))
        self.assertEqual(contract["paths"]["/health/ready"]["get"]["responses"]["503"]["content"]
                         ["application/json"]["schema"]["$ref"], "#/components/schemas/Ready")

    def test_live_and_unavailable_are_distinct(self):
        with TestClient(create_app(self.settings)) as client:
            self.assertEqual(client.get("/health/live").json(), {"status": "ok"})
            with patch("field_service.main.psycopg.connect", side_effect=psycopg.OperationalError("test-password")):
                result = client.get("/health/ready")
        self.assertEqual(result.status_code, 503)
        self.assertEqual(result.json(), {"status": "unavailable"})

    def test_validation_omits_phone_location_and_request_data(self):
        class Payload(BaseModel):
            quantity: int = Field(ge=1, strict=True)

        app = create_app(self.settings)

        @app.post("/v1/example")
        def example(payload: Payload):
            return payload

        with TestClient(app) as client, self.assertLogs("field_service.http", level="INFO") as logs:
            result = client.post("/v1/example?location=24.5555", json={"quantity": "0555555555"})
        self.assertEqual(result.status_code, 422)
        error = result.json()["error"]
        self.assertEqual(error["code"], "invalid_request")
        self.assertEqual(error["fields"], [{"field": "body.quantity", "code": "int_type"}])
        self.assertEqual(error["request_id"], result.headers["x-request-id"])
        self.assertIn(error["request_id"], logs.output[0])
        for sensitive in ["0555555555", "24.5555"]:
            self.assertNotIn(sensitive, result.text + "".join(logs.output))

    def test_error_correlation_and_route_based_logging(self):
        app = create_app(self.settings)

        @app.get("/v1/example/{identifier}")
        def example(identifier: str):
            raise RuntimeError("location and phone must not be logged")

        with TestClient(app) as client, self.assertLogs("field_service.http", level="INFO") as logs:
            result = client.get("/v1/example/private-id")
        message = "".join(logs.output)
        self.assertEqual(result.status_code, 500)
        identifier = result.headers["x-request-id"]
        self.assertEqual(result.json()["error"]["request_id"], identifier)
        self.assertEqual(message.count(identifier), 2)
        self.assertIn("/v1/example/{identifier}", message)
        self.assertNotIn("private-id", message)
        self.assertNotIn("phone must", message)

    def test_body_limits_and_rate_limits_isolate_clients(self):
        settings = Settings("test", self.settings.database_url, 256, 2)
        app = create_app(settings)
        with TestClient(app, client=("127.0.0.2", 5000)) as first:
            oversized = first.post("/v1/version", content=b"A" * 257)
            self.assertEqual(oversized.status_code, 413)
            chunked = first.post("/v1/version", content=iter([b"A" * 200, b"B" * 100]))
            self.assertEqual(chunked.status_code, 413)
            self.assertEqual(first.get("/v1/version").status_code, 200)
            limited = first.get("/v1/version")
            self.assertEqual(limited.status_code, 429)
            self.assertGreater(int(limited.headers["Retry-After"]), 0)
            self.assertEqual(first.get("/health/live").status_code, 200)
        with TestClient(app, client=("127.0.0.3", 5000)) as second:
            self.assertEqual(second.get("/v1/version").status_code, 200)
