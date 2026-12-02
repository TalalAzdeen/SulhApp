import base64
import hashlib
import html
import json
import os
import re
import secrets
import socket
import ssl
import time
import unittest
from email import policy
from email.parser import BytesParser
from html.parser import HTMLParser
from pathlib import Path
from queue import Queue
from urllib.parse import parse_qs, urljoin, urlsplit
from uuid import uuid4

import httpx
import psycopg
from fastapi.testclient import TestClient

from field_service.config import Settings
from field_service.service_app import create_service_app
from field_service.migrate import migrate, migration_directory
from test_database import DATABASE, isolated_schema

KEYCLOAK = os.environ.get("KEYCLOAK_TEST_URL", "").rstrip("/")
CALLBACK = "http://127.0.0.1:8765/oidc-callback"


class FormParser(HTMLParser):
    def __init__(self, content):
        super().__init__()
        self.forms = []
        self.links = []
        self.form = None
        self.feed(content)

    def handle_starttag(self, tag, attributes):
        attrs = dict(attributes)
        if tag == "form" and attrs.get("action"):
            self.form = (attrs["action"], {})
            self.forms.append(self.form)
        elif tag == "input" and self.form and attrs.get("name"):
            self.form[1][attrs["name"]] = attrs.get("value", "")
        elif tag == "a" and attrs.get("href"):
            self.links.append(attrs["href"])

    def handle_endtag(self, tag):
        if tag == "form":
            self.form = None


@unittest.skipUnless(KEYCLOAK and DATABASE, "Keycloak and PostgreSQL test environments required")
class IdentityProviderTests(unittest.TestCase):
    def test_email_verification_reset_and_local_session(self):
        from aiosmtpd.controller import Controller

        self.assertIn(urlsplit(KEYCLOAK).hostname, {"127.0.0.1", "::1", "localhost"})
        mailbox = Queue()

        class SMTP:
            async def handle_DATA(self, _server, _session, envelope):
                mailbox.put(envelope.content)
                return "250 Accepted"

        with socket.socket() as port:
            port.bind(("127.0.0.1", 0))
            smtp_port = port.getsockname()[1]
        sink = Controller(SMTP(), hostname="127.0.0.1", port=smtp_port)
        sink.start()
        self.addCleanup(sink.stop)
        tls = ssl.create_default_context(cafile=os.environ.get("KEYCLOAK_TEST_CA"))
        client = httpx.Client(timeout=15, trust_env=False, verify=tls)
        self.addCleanup(client.close)

        master = client.post(KEYCLOAK + "/realms/master/protocol/openid-connect/token", data={
            "client_id": "admin-cli", "grant_type": "password",
            "username": os.environ["KEYCLOAK_TEST_ADMIN"], "password": os.environ["KEYCLOAK_TEST_PASSWORD"],
        })
        self.assertEqual(master.status_code, 200, "Isolated Keycloak test admin login")
        admin = {"Authorization": "Bearer " + master.json()["access_token"]}
        realm = json.loads((Path(__file__).resolve().parents[1] / "identity/realm-test.json").read_text())
        realm_name = "field-test-" + uuid4().hex
        realm.update(
            realm=realm_name, smtpServer={
                "host": "127.0.0.1", "port": str(smtp_port), "from": "local-auth@example.test",
                "auth": "false", "ssl": "false", "starttls": "false",
            },
        )
        result = client.post(KEYCLOAK + "/admin/realms", headers=admin, json=realm)
        self.assertEqual(result.status_code, 201, "Create isolated realm")
        api = KEYCLOAK + "/admin/realms/" + realm_name
        self.addCleanup(lambda: client.delete(api, headers=admin))
        issuer = KEYCLOAK + "/realms/" + realm_name

        username = "test-" + uuid4().hex[:12]
        password = secrets.token_urlsafe(20)
        result = client.post(api + "/users", headers=admin, json={
            "username": username, "email": username + "@example.test",
            "firstName": "Test", "lastName": "Account",
            "enabled": True, "emailVerified": False,
            "credentials": [{"type": "password", "value": password, "temporary": False}],
        })
        self.assertEqual(result.status_code, 201)
        user_api = api + "/users/" + result.headers["Location"].rsplit("/", 1)[1]

        def mail_link():
            message = BytesParser(policy=policy.default).parsebytes(mailbox.get(timeout=15))
            body = message.get_body(preferencelist=("plain",)).get_content()
            links = [html.unescape(url) for url in re.findall(r"https?://[^\s<>]+", body)]
            action = next(url for url in links if "/login-actions/action-token?" in url)
            self.assertEqual(urlsplit(action).netloc, urlsplit(KEYCLOAK).netloc)
            return action

        def browser_action(browser, link):
            result = browser.get(link)
            if result.is_redirect:
                target = urljoin(str(result.url), result.headers["location"])
                if urlsplit(target).netloc == urlsplit(KEYCLOAK).netloc:
                    result = browser.get(target)
            for _ in range(3):
                links = FormParser(result.text).links
                action = next((href for href in links if "/login-actions/action-token?" in href), None)
                if not action:
                    return result
                target = urljoin(str(result.url), action)
                self.assertEqual(urlsplit(target).netloc, urlsplit(KEYCLOAK).netloc)
                result = browser.get(target)
            return result

        def submit(browser, page, values, match):
            action, fields = next((a,f) for a,f in FormParser(page.text).forms if match in f)
            target = urljoin(str(page.url), action)
            self.assertEqual(urlsplit(target).netloc, urlsplit(KEYCLOAK).netloc)
            return browser.post(target, data={**fields, **values})

        email_params = {"client_id": "field-service-preview", "redirect_uri": CALLBACK}
        sent = client.put(user_api + "/send-verify-email", headers=admin, params=email_params)
        self.assertEqual(sent.status_code, 204)
        with httpx.Client(timeout=15, trust_env=False, verify=tls) as browser:
            reply = browser_action(browser, mail_link())
            self.assertIn(reply.status_code, (200, 302, 303))
        self.assertTrue(client.get(user_api, headers=admin).json()["emailVerified"])
        self.assertEqual(client.put(user_api + "/send-verify-email", headers=admin, params={**email_params, "lifespan": 2}).status_code, 204)
        expiring = mail_link()
        time.sleep(3)
        with httpx.Client(timeout=15, trust_env=False, verify=tls) as browser:
            expired = browser.get(expiring)
            self.assertIn("expired", expired.text.lower())

        recovered = secrets.token_urlsafe(20)
        with httpx.Client(timeout=15, trust_env=False, verify=tls) as browser:
            reply = browser.get(issuer + "/protocol/openid-connect/auth", params=self.auth_parameters("A" * 43))
            forgot = next(a for a in FormParser(reply.text).links if "/login-actions/reset-credentials?" in a)
            reset = browser.get(urljoin(str(reply.url), forgot))
            result = submit(browser, reset, {"username": username}, "username")
            self.assertIn(result.status_code, (200, 302))
            reset_link = mail_link()
            page = browser_action(browser, reset_link)
            result = submit(browser, page, {"password-new": recovered, "password-confirm": recovered}, "password-new")
            self.assertIn(result.status_code, (200, 302, 303))

        with isolated_schema() as url:
            migrate(url, migration_directory())
            settings = Settings("test", url, oidc_issuer=issuer, oidc_audience="field-service-api")
            with TestClient(create_service_app(settings)) as api_client:
                issued_ids = []
                for index in range(2):
                    token = self.access_token(issuer, username, recovered, submit, tls)
                    headers = {"Authorization": "Bearer " + token}
                    response = api_client.post("/v1/auth/session", headers=headers)
                    self.assertEqual(response.status_code, 201, response.text if response.is_error else "")
                    self.assertEqual(response.headers["Cache-Control"], "no-store")
                    local = {"Authorization": "Bearer " + response.json()["token"]}
                    active = api_client.get("/v1/me", headers=local)
                    self.assertEqual(active.status_code, 200)
                    issued_ids.append(active.json()["id"])
                    self.assertEqual(api_client.post("/v1/auth/session", headers=headers).status_code, 409)
                    if index == 0:
                        self.assertEqual(api_client.delete("/v1/auth/session", headers=local).status_code, 204)
                    else:
                        with psycopg.connect(url) as db:
                            db.execute("""
                                UPDATE app_sessions SET created_at=now()-interval '2 hours',
                                   expires_at=now()-interval '1 hour' WHERE revoked_at IS NULL
                            """)
                    self.assertEqual(api_client.get("/v1/me", headers=local).status_code, 401)
                self.assertEqual(issued_ids[0], issued_ids[1])
                with psycopg.connect(url) as db:
                    self.assertEqual(db.execute("SELECT count(*) FROM users").fetchone(), (1,))

                existing_token = self.access_token(issuer, username, recovered, submit, tls)
                existing = api_client.post("/v1/auth/session", headers={"Authorization": "Bearer " + existing_token})
                self.assertEqual(existing.status_code, 201)
                old_session = {"Authorization": "Bearer " + existing.json()["token"]}
                self.assertEqual(api_client.get("/v1/me", headers=old_session).status_code, 200)

                changed_email = username + "-updated@example.test"
                changed = client.put(user_api, headers=admin, json={"email": changed_email, "emailVerified": False})
                self.assertEqual(changed.status_code, 204)
                self.assertFalse(client.get(user_api, headers=admin).json()["emailVerified"])
                self.assertEqual(client.put(user_api + "/send-verify-email", headers=admin, params=email_params).status_code, 204)
                with httpx.Client(timeout=15, trust_env=False, verify=tls) as browser:
                    verified = browser_action(browser, mail_link())
                    self.assertIn(verified.status_code, (200, 302, 303))
                self.assertTrue(client.get(user_api, headers=admin).json()["emailVerified"])
                proof = self.access_token(issuer, username, recovered, submit, tls)
                response = api_client.post("/v1/auth/recover-session", headers={"Authorization": "Bearer " + proof})
                self.assertEqual(response.status_code, 201, response.text if response.is_error else "")
                self.assertEqual(api_client.get("/v1/me", headers=old_session).status_code, 401)
                new_session = {"Authorization": "Bearer " + response.json()["token"]}
                self.assertEqual(api_client.get("/v1/me", headers=new_session).json()["id"],issued_ids[0])

    @staticmethod
    def auth_parameters(verifier):
        challenge = base64.urlsafe_b64encode(hashlib.sha256(verifier.encode()).digest()).decode().rstrip("=")
        return {
            "client_id": "field-service-preview", "redirect_uri": CALLBACK,
            "response_type": "code", "scope": "openid profile email",
            "code_challenge": challenge, "code_challenge_method": "S256", "state": "local-test",
        }

    def access_token(self, issuer, username, password, submit, tls):
        verifier = secrets.token_urlsafe(48)
        with httpx.Client(timeout=15, trust_env=False, verify=tls) as browser:
            reply = browser.get(issuer + "/protocol/openid-connect/auth", params=self.auth_parameters(verifier))
            result = submit(browser, reply, {"username": username, "password": password}, "username")
            self.assertEqual(result.status_code, 302)
            target = urlsplit(result.headers["location"])
            self.assertEqual(target.netloc, urlsplit(CALLBACK).netloc)
            callback = parse_qs(target.query)
            self.assertEqual(callback["state"], ["local-test"])
            exchange = browser.post(issuer + "/protocol/openid-connect/token", data={
                "grant_type": "authorization_code", "code": callback["code"][0],
                "client_id": "field-service-preview", "redirect_uri": CALLBACK, "code_verifier": verifier,
            })
            self.assertEqual(exchange.status_code, 200)
            return exchange.json()["access_token"]
