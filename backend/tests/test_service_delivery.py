import json
import os
import secrets
import subprocess
import sys
import unittest
from concurrent.futures import ThreadPoolExecutor
from datetime import datetime, timedelta, timezone
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from io import BytesIO
from pathlib import Path
from threading import Barrier, Thread
from unittest.mock import patch
from urllib.parse import parse_qsl, quote, urlencode, urlsplit
from uuid import uuid4

import psycopg
from fastapi.testclient import TestClient
from PIL import Image, PngImagePlugin
from psycopg.conninfo import conninfo_to_dict
from psycopg.rows import dict_row

from field_service.config import Settings
from field_service.identity import _session_digest
from field_service.migrate import migrate, migration_directory
from field_service.service_app import create_service_app
from field_service.worker import process_next
from test_database import DATABASE, isolated_schema


@unittest.skipUnless(DATABASE, "isolated PostgreSQL required")
class ServiceDeliveryTests(unittest.TestCase):
    def setUp(self):
        scope = isolated_schema()
        self.url = scope.__enter__()
        self.addCleanup(scope.__exit__, None, None, None)
        migrate(self.url, migration_directory())
        self.app = create_service_app(Settings("test",self.url,requests_per_minute=10_000))
        self.client = self.enterContext(TestClient(self.app))
        self.when = datetime.now(timezone.utc) + timedelta(hours=3)
        self.reviewer = self.actor("Platform reviewer")
        self.execute("INSERT INTO platform_reviewers VALUES (%s)", (self.reviewer[0],))
        self.customer = self.actor("Customer")
        self.type = self.execute("INSERT INTO service_types (code,label_ar) VALUES ('repair','صيانة') RETURNING id")["id"]
        self.address = self.call("POST","/v1/addresses",self.customer,201,self.address_fields())["id"]

    def execute(self, query, args=()):
        with psycopg.connect(self.url,row_factory=dict_row) as db:
            cursor = db.execute(query,args)
            return cursor.fetchone() if cursor.description else None

    def actor(self, name, user=None):
        if user is None:
            user = self.execute("INSERT INTO users (display_name) VALUES (%s) RETURNING id", (name,))["id"]
        token = secrets.token_urlsafe(32)
        self.execute("""
            INSERT INTO app_sessions (token_hash,user_id,issuer,provider_token_id,expires_at)
            VALUES (%s,%s,'test-fixture',%s,now()+interval '20 minutes')
        """, (_session_digest(token),user,secrets.token_hex(12)))
        return user,token

    def call(self, method, path, actor, status, data=None, **headers):
        response = self.client.request(method,path,headers={"Authorization":f"Bearer {actor[1]}",**headers},json=data)
        self.assertEqual(response.status_code,status,f"{method} {path}: {response.text[:400]}")
        if response.headers.get("content-type","").startswith("application/json"):
            return response.json()
        return response.text

    def address_fields(self, street="Test street"):
        return {"label":"المنزل","district_code":"north","street":street,"latitude":24.7,"longitude":46.7}

    def organization(self, code, approve=True):
        owner = self.actor(code)
        result = self.call("POST","/v1/organizations",owner,201,{"slug":code,"display_name":code})
        org = result["id"]
        if not approve:
            return org,owner,None,None
        self.call("POST",f"/v1/review/organizations/{org}/approve",self.reviewer,200)
        self.call("POST",f"/v1/review/organizations/{org}/approve",self.reviewer,409)
        service = self.execute("""
            INSERT INTO organization_services (organization_id,service_type_id,amount_minor,currency,duration_minutes)
            VALUES (%s,%s,9000,'SAR',45) RETURNING id
        """, (org,self.type))["id"]
        area = self.execute("INSERT INTO service_areas (organization_id,code,label_ar) VALUES (%s,'north','شمال') RETURNING id",
                            (org,))["id"]
        self.execute("INSERT INTO service_coverage VALUES (%s,%s,%s)", (org,service,area))
        return org,owner,service,area

    def member(self, organization, owner, actor, role):
        invitation = self.call("POST",f"/v1/organizations/{organization}/invitations",owner,201,
                               {"user_id":str(actor[0]),"role":role})
        return self.call("POST","/v1/membership-invitations/accept",actor,201,{"token":invitation["token"]})["id"]

    def technician(self, organization, owner, service, area, location, approve=True, actor=None):
        actor = actor or self.actor("Technician")
        member = self.member(organization,owner,actor,"technician")
        self.call("POST","/v1/technician-profile",actor,201)
        if approve:
            self.call("POST",f"/v1/review/technicians/{actor[0]}/approve",self.reviewer,200)
        self.call("PUT",f"/v1/organizations/{organization}/technicians/{member}/skills/{service}",owner,200)
        self.call("PUT",f"/v1/organizations/{organization}/technician-preferences",actor,200 if approve else 403,{
            "available":True,"service_id":str(service),"area_id":str(area),
            "starts_at":(self.when-timedelta(hours=1)).isoformat(),
            "ends_at":(self.when+timedelta(hours=2)).isoformat(),"latitude":location,"longitude":46.7,
        })
        return actor,member

    def make_quote(self, org, service):
        return self.call("POST","/v1/quotes",self.customer,201,{
            "organization_id":org,"service_id":str(service),"district_code":"north","scheduled_at":self.when.isoformat(),
        })

    def order_payload(self, quote=None):
        return {"service_type_id":str(self.type),"address_id":self.address,"scheduled_at":self.when.isoformat(),
                "quote_id":quote}

    def make_order(self, key, quote=None):
        return self.call("POST","/v1/orders",self.customer,201,self.order_payload(quote),**{"Idempotency-Key":key})

    def offer(self, order, owner, member):
        return self.call("POST",f"/v1/orders/{order}/technician-offers",owner,201,{"membership_id":member})["id"]

    def competing_posts(self, requests):
        barrier = Barrier(len(requests))
        def submit(item):
            route, actor = item
            with TestClient(self.app) as client:
                barrier.wait(timeout=10)
                return client.post(route, headers={"Authorization":f"Bearer {actor[1]}"}).status_code
        with ThreadPoolExecutor(max_workers=len(requests)) as pool:
            return sorted(pool.map(submit,requests))

    def test_organization_catalog_permissions_and_coverage(self):
        org, owner, service, area = self.organization("first-catalog")
        other, other_owner, _, other_area = self.organization("second-catalog")
        operator = self.actor("Catalog operator")
        self.member(org, owner, operator, "operations")
        technician, _ = self.technician(org, owner, service, area, 24.7)
        route = f"/v1/organizations/{org}"
        foreign_route = f"/v1/organizations/{other}"
        brand = {"display_name": "مؤسسة الاختبار", "logo_url": "https://example.test/identity.png"}
        self.call("PUT", f"{route}/settings", operator, 404, brand)
        self.call("PUT", f"{route}/settings", owner, 422,
                  {**brand, "logo_url": "https://user:secret@example.test/identity.png"})
        self.call("PUT", f"{route}/settings", owner, 200, brand)
        self.call("GET", f"{foreign_route}/settings", owner, 404)
        self.call("PUT", f"{foreign_route}/settings", owner, 404, brand)
        self.call("GET", f"{route}/settings", technician, 404)
        self.assertEqual(self.call("GET", f"{foreign_route}/settings", other_owner, 200)
                         ["identity"]["display_name"], "second-catalog")

        shop = self.call("POST", f"{route}/shops", operator, 201, {"display_name": "المحل الأول"})
        foreign_shop = self.call("POST", f"{foreign_route}/shops", other_owner, 201,
                                 {"display_name": "محل مستقل"})
        shop_name = {"display_name": "محل الصيانة"}
        self.call("PUT", f"{route}/shops/{shop['id']}", technician, 404, shop_name)
        self.call("PUT", f"{route}/shops/{foreign_shop['id']}", operator, 404, shop_name)
        self.call("PUT", f"{route}/shops/{shop['id']}", operator, 200, shop_name)

        service_route = f"{route}/services/{self.type}"
        service_fields = {"amount_minor": 13500, "duration_minutes": 60, "currency": "SAR", "active": True}
        saved_service = self.call("PUT", service_route, operator, 200, service_fields)
        self.assertEqual(saved_service["id"], str(service))
        self.assertEqual(self.make_quote(org, service)["amount_minor"], 13500)
        type_id = self.execute("""
            INSERT INTO service_types (code,label_ar) VALUES ('inspection','فحص') RETURNING id
        """)["id"]
        new_service = self.call("PUT", f"{route}/services/{type_id}", operator, 200, service_fields)
        self.assertNotEqual(new_service["id"], str(service))
        district = self.call("PUT", f"{route}/areas/south", operator, 200, {"label_ar": "الجنوب"})
        self.call("PUT", f"{route}/services/{service}/coverage/{other_area}", operator, 404, {"active": True})
        self.call("PUT", f"{route}/services/{new_service['id']}/coverage/{district['id']}",
                  operator, 200, {"active": True})

        quote = self.make_quote(org, service)
        existing = self.make_order("catalog-existing-order", self.make_quote(org, service)["id"])
        quote_request = {"organization_id": org, "service_id": str(service), "district_code": "north",
                         "scheduled_at": self.when.isoformat()}
        coverage_route = f"{route}/services/{service}/coverage/{area}"
        self.call("PUT", coverage_route, operator, 200, {"active": False})
        self.call("POST", "/v1/quotes", self.customer, 409, quote_request)
        self.call("POST", "/v1/orders", self.customer, 409, self.order_payload(quote["id"]),
                  **{"Idempotency-Key": "catalog-disabled-coverage"})
        self.assertEqual(self.call("GET", f"/v1/orders/{existing['id']}", self.customer, 200), existing)
        self.call("PUT", coverage_route, operator, 200, {"active": True})
        self.assertEqual(self.make_quote(org, service)["amount_minor"], 13500)
        self.call("PUT", service_route, operator, 200, {**service_fields, "active": False})
        self.call("POST", "/v1/quotes", self.customer, 409, quote_request)
        saved = self.call("GET", f"{route}/settings", operator, 200)
        self.assertEqual({key: saved["identity"][key] for key in brand}, brand)
        self.assertEqual(saved["shops"], [{"id": shop["id"], "label": shop_name["display_name"]}])
        repair = next(item for item in saved["services"] if item["id"] == str(service))
        self.assertEqual(repair["duration_minutes"], 60)
        self.assertFalse(repair["active"])
        self.assertIn({"service_id": new_service["id"], "area_id": district["id"], "active": True},
                      saved["coverage"])

    def test_catalog_and_technician_availability_survive_app_restart(self):
        org, owner, service, area = self.organization("persistent-catalog")
        other_org, _, _, other_area = self.organization("isolated-catalog")
        technician, _ = self.technician(org, owner, service, area, 24.7)
        route = f"/v1/organizations/{org}"
        preferences = f"{route}/technician-preferences"
        start = self.when - timedelta(minutes=30)
        end = self.when + timedelta(hours=2)
        window = {"service_id": str(service), "area_id": str(area), "starts_at": start.isoformat(),
                  "ends_at": end.isoformat(), "available": True, "latitude": 24.71, "longitude": 46.72}
        service_path = f"{route}/services/{self.type}"
        terms = {"amount_minor": 11750, "currency": "SAR", "duration_minutes": 55, "active": True}
        settings = Settings("test", self.url, requests_per_minute=10_000)
        owner_headers = {"Authorization": f"Bearer {owner[1]}"}
        technician_headers = {"Authorization": f"Bearer {technician[1]}"}
        with TestClient(create_service_app(settings)) as app:
            self.assertEqual(app.put(service_path, json=terms, headers=owner_headers).status_code, 200)
            self.assertEqual(app.put(preferences, json=window, headers=technician_headers).status_code, 200)
            invalid = app.put(preferences, json={**window, "ends_at": start.isoformat()}, headers=technician_headers)
            self.assertEqual(invalid.status_code, 422)
            self.assertIn({"field": "body.ends_at", "code": "availability_end_before_start"},
                          invalid.json()["error"]["fields"])
            for field, value in (("amount_minor", -1), ("duration_minutes", 0), ("currency", "SR")):
                invalid = app.put(service_path, json={**terms, field: value}, headers=owner_headers)
                self.assertEqual(invalid.status_code, 422)
                self.assertIn(f"body.{field}", {issue["field"] for issue in invalid.json()["error"]["fields"]})
            self.assertEqual(app.put(preferences, json={**window, "area_id": str(other_area)},
                                     headers=technician_headers).status_code, 404)
        with TestClient(create_service_app(settings)) as restarted:
            settings_response = restarted.get(f"{route}/settings", headers=owner_headers)
            self.assertEqual(settings_response.status_code, 200)
            saved_service = settings_response.json()["services"][0]
            self.assertEqual({key: saved_service[key] for key in terms}, terms)
            response = restarted.get(preferences, headers=technician_headers)
            self.assertEqual(response.status_code, 200)
            self.assertEqual(response.headers["cache-control"], "no-store")
            saved = response.json()
            self.assertEqual((saved["available"], saved["latitude"], saved["longitude"]), (True, 24.71, 46.72))
            self.assertEqual(len(saved["windows"]), 1)
            entry = saved["windows"][0]
            self.assertEqual((entry["service_id"], entry["area_id"], entry["active"]), (str(service), str(area), True))
            self.assertEqual(datetime.fromisoformat(entry["starts_at"]), start)
            self.assertEqual(datetime.fromisoformat(entry["ends_at"]), end)
            self.assertEqual(restarted.get(f"/v1/organizations/{other_org}/technician-preferences",
                                           headers=technician_headers).status_code, 404)
        coverage = f"{route}/services/{service}/coverage/{area}"
        self.call("PUT", coverage, owner, 200, {"active": False})
        self.call("PUT", preferences, technician, 404, window)
        self.call("PUT", preferences, technician, 200, {**window, "available": False})
        self.assertFalse(self.call("GET", preferences, technician, 200)["windows"][0]["active"])

    def test_booking_hours_alternatives_and_concurrent_capacity(self):
        self.when = (self.when + timedelta(days=1)).replace(hour=6, minute=0, second=0, microsecond=0)
        org, owner, service, area = self.organization("booking-capacity")
        technician, _ = self.technician(org, owner, service, area, 24.7)
        booking = f"/v1/organizations/{org}/booking-settings"
        hours = {"weekday": self.when.isoweekday(), "opens_minute": 540, "closes_minute": 720}
        policy = {"timezone": "Asia/Riyadh", "capacity": 1, "hours": [hours]}
        self.call("PUT", booking, technician, 404, policy)
        self.call("PUT", booking, owner, 422, {**policy, "hours": [hours, {**hours, "opens_minute": 600}]})
        self.call("PUT", booking, owner, 200, policy)
        self.assertEqual(self.call("GET", booking, owner, 200), policy)

        def catalog(start):
            query = urlencode({"district": "north", "scheduled_at": start.isoformat(), "service_id": str(service)})
            return self.call("GET", f"/v1/organizations/{org}/catalog?{query}", self.customer, 200)

        closed = catalog(self.when - timedelta(minutes=15))
        self.assertEqual((closed["status"], closed["timezone"]), ("no_availability", "Asia/Riyadh"))
        self.assertEqual(datetime.fromisoformat(closed["alternatives"][0]["scheduled_at"]), self.when)
        quotes = [self.make_quote(org, service), self.make_quote(org, service)]
        barrier = Barrier(2)

        def reserve(index):
            with TestClient(self.app) as client:
                barrier.wait(timeout=10)
                return client.post("/v1/orders", json=self.order_payload(quotes[index]["id"]), headers={
                    "Authorization": f"Bearer {self.customer[1]}", "Idempotency-Key": f"booking-race-{index}",
                })

        with ThreadPoolExecutor(max_workers=2) as pool:
            replies = sorted(pool.map(reserve, range(2)), key=lambda response: response.status_code)
        self.assertEqual([reply.status_code for reply in replies], [201, 409])
        order = replies[0].json()
        visit = self.execute("SELECT scheduled_until,booking_timezone FROM visits WHERE order_id=%s", (order["id"],))
        self.assertEqual(visit, {"scheduled_until": self.when + timedelta(minutes=45), "booking_timezone": "Asia/Riyadh"})
        full = catalog(self.when)
        self.assertEqual(full["status"], "no_availability")
        alternative = datetime.fromisoformat(full["alternatives"][0]["scheduled_at"])
        self.assertEqual(alternative, self.when + timedelta(minutes=45))
        self.assertEqual(catalog(alternative)["status"], "available")
        self.call("POST", f"/v1/orders/{order['id']}/transitions", self.customer, 200,
                  {"status": "cancelled", "expected_version": order["version"]})
        self.assertEqual(catalog(self.when)["status"], "available")
        self.assertEqual(self.make_order("capacity-after-cancel", self.make_quote(org, service)["id"])["status"], "requested")

    def test_private_images_and_expiring_session_bound_downloads(self):
        org, owner, service, area = self.organization("attachment-owner")
        _, foreign_owner, _, _ = self.organization("attachment-foreign")
        technician, member = self.technician(org, owner, service, area, 24.71)
        dispatcher = self.actor("Attachment operations")
        dispatcher_member = self.member(org, owner, dispatcher, "operations")
        order = self.make_order("attachments", self.make_quote(org, service)["id"])
        scope = f"/v1/orders/{order['id']}/attachments"
        file = BytesIO()
        metadata = PngImagePlugin.PngInfo()
        metadata.add_text("Author", "synthetic verification")
        Image.new("RGB", (32, 24), "teal").save(file, format="PNG", pnginfo=metadata)
        original = file.getvalue()

        def upload(path, actor, expected, content=original, media_type="image/png"):
            response = self.client.post(path, content=content, headers={
                "Authorization": f"Bearer {actor[1]}", "Content-Type": media_type,
            })
            self.assertEqual(response.status_code, expected, response.text[:300])
            return response.json()

        upload(f"{scope}?phase=before", technician, 404)
        offer = self.offer(order["id"], owner, member)
        self.call("POST", f"/v1/technician-offers/{offer}/accept", technician, 200)
        upload(f"{scope}?phase=before", owner, 415, b"text/plain data", "text/plain")
        upload(f"{scope}?phase=before", owner, 422, b"not an image")
        upload(f"{scope}?phase=before", owner, 413, b"x" * 1_048_577)
        customer_image = upload(f"{scope}?phase=before", self.customer, 201)
        technician_image = upload(f"{scope}?phase=after", technician, 201)
        self.assertEqual(self.call("GET", scope, technician, 200), [{**technician_image, "can_remove": True}])
        self.assertEqual({item["id"] for item in self.call("GET", scope, self.customer, 200)},
                         {customer_image["id"], technician_image["id"]})
        self.call("GET", scope, foreign_owner, 404)

        link_route = f"/v1/attachments/{customer_image['id']}/download-link"
        self.call("POST", link_route, technician, 404)
        self.call("POST", link_route, foreign_owner, 404)
        link = self.call("POST", link_route, dispatcher, 201)
        response = self.client.get(link["download_path"], headers={"Authorization": f"Bearer {dispatcher[1]}"})
        self.assertEqual(response.status_code, 200)
        self.assertEqual(response.headers["Cache-Control"], "no-store")
        self.assertTrue(response.headers["Content-Disposition"].startswith("attachment;"))
        with Image.open(BytesIO(response.content)) as downloaded:
            self.assertEqual(downloaded.size, (32, 24))
            self.assertNotIn("Author", downloaded.info)
        self.call("GET", link["download_path"], self.actor("Second session", user=dispatcher[0]), 404)
        self.execute("UPDATE attachment_download_grants SET expires_at=now()-interval '1 second' WHERE attachment_id=%s",
                     (customer_image["id"],))
        self.call("GET", link["download_path"], dispatcher, 404)
        new_link = self.call("POST", link_route, dispatcher, 201)["download_path"]
        self.call("DELETE", f"/v1/organizations/{org}/memberships/{dispatcher_member}", owner, 204)
        self.call("GET", new_link, dispatcher, 404)

        docs = f"/v1/technicians/{technician[0]}/verification-documents"
        upload("/v1/technician-profile/documents", self.customer, 404)
        document = upload("/v1/technician-profile/documents", technician, 201)
        self.call("GET", docs, foreign_owner, 404)
        self.call("GET", docs, owner, 404)
        self.assertEqual(self.call("GET", docs, self.reviewer, 200)[0]["id"], document["id"])
        self.assertEqual(self.call("GET", docs, technician, 200)[0]["id"], document["id"])
        link_route = f"/v1/attachments/{document['id']}/download-link"
        self.call("POST", link_route, owner, 404)
        doc_link = self.call("POST", link_route, technician, 201)["download_path"]
        self.call("DELETE", "/v1/auth/session", technician, 204)
        self.call("GET", doc_link, technician, 401)

        applicant = self.actor("Verification applicant")
        self.call("POST", "/v1/technician-profile", applicant, 201)
        self.assertEqual(self.call("GET", "/v1/technician-profile", applicant, 200)["state"], "pending")
        disposable = upload("/v1/technician-profile/documents", applicant, 201)
        disposable_link = f"/v1/attachments/{disposable['id']}"
        granted = self.call("POST", f"{disposable_link}/download-link", applicant, 201)["download_path"]
        self.call("DELETE", disposable_link, self.reviewer, 404)
        self.call("DELETE", disposable_link, applicant, 204)
        self.call("GET", granted, applicant, 404)
        pending_document = upload("/v1/technician-profile/documents", applicant, 201)
        review_queue = "/v1/review/technicians/pending-documents"
        self.call("GET", review_queue, owner, 403)
        queue = self.call("GET", review_queue, self.reviewer, 200)
        self.assertIn(str(applicant[0]), {item["user_id"] for item in queue})
        approval = f"/v1/review/technicians/{applicant[0]}/approve"
        self.call("POST", approval, applicant, 403)
        self.call("POST", approval, self.reviewer, 200)
        self.assertEqual(self.call("GET", "/v1/technician-profile", applicant, 200)["state"], "approved")
        self.call("DELETE", f"/v1/attachments/{pending_document['id']}", applicant, 409)

    def test_reschedule_replaces_reminder_once_across_worker_restarts(self):
        self.when = datetime.now(timezone.utc) + timedelta(minutes=20)
        org, owner, service, area = self.organization("rescheduled-reminder")
        technician, member = self.technician(org, owner, service, area, 24.71)
        order = self.make_order("reminder", self.make_quote(org, service)["id"])
        original = order["scheduled_at"]
        after = self.when + timedelta(minutes=15)
        route = f"/v1/orders/{order['id']}/reschedule"
        reminders = "/v1/appointments/reminders"
        offer = self.offer(order["id"], owner, member)
        assigned = self.call("POST", f"/v1/technician-offers/{offer}/accept", technician, 200)
        changed = {"scheduled_at": after.isoformat(), "expected_version": assigned["version"]}
        self.call("POST", route, technician, 404, changed)
        self.call("POST", route, self.customer, 409, {
            **changed, "scheduled_at": (self.when + timedelta(days=1)).isoformat(),
        })
        self.assertEqual(self.call("GET", f"/v1/orders/{order['id']}", self.customer, 200)["scheduled_at"], original)
        moved = self.call("POST", route, self.customer, 200, changed)
        self.assertEqual(moved["version"], assigned["version"] + 1)
        self.assertEqual(moved["status"], "requested")
        self.assertEqual(self.call("POST", route, self.customer, 200, changed), moved)
        self.assertEqual(self.call("GET", reminders, self.customer, 200), [])
        state = self.execute("""
            SELECT count(*) FILTER (WHERE state='cancelled') AS cancelled,
                   count(*) FILTER (WHERE state='pending') AS pending FROM appointment_reminders WHERE order_id=%s
        """, (order["id"],))
        self.assertEqual(state, {"cancelled": 1, "pending": 1})
        db_url = urlsplit(DATABASE)
        query = dict(parse_qsl(db_url.query))
        query["options"] = conninfo_to_dict(self.url)["options"]
        worker_url = db_url._replace(query=urlencode(query, quote_via=quote)).geturl()
        for _ in range(2):
            result = subprocess.run(
                [sys.executable, "-m", "field_service.worker", "--once"], timeout=10, capture_output=True, text=True,
                env={**os.environ, "APP_ENV": "test", "DATABASE_URL": worker_url},
            )
            self.assertEqual(result.returncode, 0, result.stderr)
        notices = self.call("GET", reminders, self.customer, 200)
        self.assertEqual(len(notices), 1)
        self.assertEqual(notices[0]["order_id"], order["id"])
        self.assertEqual(datetime.fromisoformat(notices[0]["scheduled_at"]), after)
        self.assertEqual(self.call("GET", reminders, owner, 200), [])
        self.call("POST", f"/v1/orders/{order['id']}/transitions", self.customer, 200,
                  {"status": "cancelled", "expected_version": moved["version"]})
        self.assertEqual(self.call("GET", reminders, self.customer, 200), [])

    def test_device_notifications_are_private_idempotent_and_revoke_on_logout(self):
        org, owner, service, area = self.organization("device-notices")
        self.technician(org, owner, service, area, 24.7)
        dispatcher = self.actor("Notification operations")
        member = self.member(org, owner, dispatcher, "operations")
        alternate = self.actor("Second customer session", user=self.customer[0])
        outsider = self.actor("Unrelated device")
        all_events = {"order_events": True, "payment_events": True}
        order_only = {"order_events": True, "payment_events": False}
        root = "/v1/notification-devices"
        first = f"{root}/{uuid4()}"
        second = f"{root}/{uuid4()}"
        operations = f"{root}/{uuid4()}"
        foreign = f"{root}/{uuid4()}"
        notices = "/notifications"
        for device, actor, preferences in (
            (first, self.customer, all_events), (second, alternate, order_only),
            (operations, dispatcher, all_events), (foreign, outsider, all_events),
        ):
            self.call("PUT", device, actor, 200, preferences)
        self.call("PUT", first, self.customer, 200, all_events)
        order = self.make_order("notify-order", self.make_quote(org, service)["id"])
        with psycopg.connect(self.url, autocommit=True) as db:
            self.assertTrue(process_next(db))
            db.execute("""
                UPDATE outbox_events SET state='pending',processed_at=NULL WHERE event_key=%s
            """, (f"order:{order['id']}:1",))
            self.assertTrue(process_next(db))
            self.assertFalse(process_next(db))
        first_order = self.call("GET", first + notices, self.customer, 200)
        second_order = self.call("GET", second + notices, alternate, 200)
        self.assertEqual(len(first_order), 1)
        self.assertEqual(len(second_order), 1)
        self.assertEqual(set(first_order[0]), {"id", "order_id", "order_state", "event_type", "created_at"})
        self.assertEqual(first_order[0]["order_id"], order["id"])
        self.assertEqual(self.call("GET", foreign + notices, outsider, 200), [])
        self.call("GET", first + notices, outsider, 404)
        self.call("POST", f"{second}{notices}/{first_order[0]['id']}/ack", alternate, 404)
        for _ in range(2):
            self.call("POST", f"{first}{notices}/{first_order[0]['id']}/ack", self.customer, 204)
        self.assertEqual(self.call("GET", first + notices, self.customer, 200), [])

        payment = self.execute("""
            INSERT INTO payment_references (order_id,provider,environment,provider_reference,amount_minor,currency)
            VALUES (%s,'test-gateway','sandbox','fixture-payment',9000,'SAR') RETURNING id
        """, (order["id"],))["id"]
        self.execute("""
            INSERT INTO payment_events (provider,environment,provider_event_id,payment_id)
            VALUES ('test-gateway','sandbox','fixture-event',%s)
        """, (payment,))
        with psycopg.connect(self.url, autocommit=True) as db:
            self.assertFalse(process_next(db))
        for _ in range(2):
            self.execute("""
                INSERT INTO payment_confirmations (payment_id,provider,environment,provider_event_id)
                VALUES (%s,'test-gateway','sandbox','fixture-event') ON CONFLICT DO NOTHING
            """, (payment,))
        with psycopg.connect(self.url, autocommit=True) as db:
            self.assertTrue(process_next(db))
            self.assertFalse(process_next(db))
        paid = self.call("GET", first + notices, self.customer, 200)
        self.assertEqual([(item["event_type"], item["order_id"]) for item in paid],
                         [("payment.confirmed", order["id"])])
        self.assertEqual(self.call("GET", second + notices, alternate, 200), second_order)
        self.call("DELETE", f"/v1/organizations/{org}/memberships/{member}", owner, 204)
        self.assertEqual(self.call("GET", operations + notices, dispatcher, 200), [])

        self.call("DELETE", "/v1/auth/session", self.customer, 204)
        self.call("GET", first + notices, self.customer, 401)
        self.assertEqual(self.execute("SELECT count(*) AS total FROM notification_devices WHERE session_hash=%s",
                                      (_session_digest(self.customer[1]),))["total"], 0)
        self.assertEqual(self.call("GET", second + notices, alternate, 200), second_order)

    def test_sandbox_fee_is_published_frozen_and_applied_only_after_confirmation(self):
        org, owner, service, area = self.organization("sandbox-fees")
        self.technician(org, owner, service, area, 24.7)
        self.execute("UPDATE organization_services SET amount_minor=105 WHERE id=%s", (service,))
        order = self.make_order("fee-test", self.make_quote(org, service)["id"])
        engagement = self.execute("SELECT id FROM provider_engagements WHERE order_id=%s", (order["id"],))["id"]
        result = self.client.get("/v1/payments/fee-policy")
        self.assertEqual(result.status_code, 200)
        policy = result.json()
        self.assertEqual((policy["provider"], policy["environment"], policy["currency"], policy["rate_basis_points"]),
                         ("moyasar", "sandbox", "SAR", 1000))

        def payment_in(environment):
            return self.execute("""
                INSERT INTO payment_references (order_id,provider,environment,provider_reference,
                    amount_minor,currency,organization_id,engagement_id)
                VALUES (%s,'moyasar',%s,%s,105,'SAR',%s,%s) RETURNING id
            """, (order["id"], environment, str(uuid4()), org, engagement))["id"]

        sandbox = payment_in("sandbox")
        live = payment_in("live")
        for payment, environment in ((sandbox, "sandbox"), (live, "live")):
            self.execute("""
                INSERT INTO payment_events (provider,environment,provider_event_id,payment_id)
                VALUES ('moyasar',%s,'paid-fixture',%s)
            """, (environment, payment))
        self.assertEqual(self.execute("SELECT count(*) AS total FROM payment_fee_results")["total"], 0)
        self.execute("""
            INSERT INTO payment_fee_policies VALUES ('later-sandbox-policy','moyasar','sandbox','SAR',2000,now())
        """)
        for _ in range(2):
            self.execute("""
                INSERT INTO payment_confirmations (payment_id,provider,environment,provider_event_id)
                VALUES (%s,'moyasar','sandbox','paid-fixture') ON CONFLICT DO NOTHING
            """, (sandbox,))
        self.execute("""
            INSERT INTO payment_confirmations (payment_id,provider,environment,provider_event_id)
            VALUES (%s,'moyasar','live','paid-fixture')
        """, (live,))
        totals = self.execute("""
            SELECT s.policy_id,s.rate_basis_points,s.amount_minor,f.platform_fee_minor,f.recipient_net_minor
            FROM payment_fee_terms s JOIN payment_fee_results f USING (payment_id) WHERE s.payment_id=%s
        """, (sandbox,))
        self.assertEqual(totals, {"policy_id": policy["id"], "rate_basis_points": 1000,
                                  "amount_minor": 105, "platform_fee_minor": 11, "recipient_net_minor": 94})
        self.assertEqual(self.execute("SELECT count(*) AS total FROM payment_fee_results")["total"], 1)
        self.assertIsNone(self.execute("SELECT payment_id FROM payment_fee_terms WHERE payment_id=%s", (live,)))

    def test_live_contract_snapshot(self):
        response = self.client.get("/openapi.json")
        snapshot = Path(__file__).resolve().parents[1] / "openapi/v1-delivery.json"
        self.assertEqual(response.json(),json.loads(snapshot.read_text(encoding="utf-8")))

    def test_order_scope_separates_customer_and_organization_workspaces(self):
        first, owner, first_service, first_area = self.organization("workspace-first")
        second, second_owner, second_service, second_area = self.organization("workspace-second")
        technician, member = self.technician(first, owner, first_service, first_area, 24.7)
        self.technician(second, second_owner, second_service, second_area, 24.7)
        self.member(second, second_owner, owner, "operations")
        finance = self.actor("Finance")
        self.member(first, owner, finance, "finance")
        first_order = self.make_order("workspace-first", self.make_quote(first, first_service)["id"])
        second_order = self.make_order("workspace-second", self.make_quote(second, second_service)["id"])
        offer = self.offer(first_order["id"], owner, member)
        self.call("POST", f"/v1/technician-offers/{offer}/accept", technician, 200)
        owner_address = self.call("POST", "/v1/addresses", owner, 201, self.address_fields())["id"]
        personal_order = self.call("POST", "/v1/orders", owner, 201, {
            **self.order_payload(), "address_id": owner_address,
        }, **{"Idempotency-Key": "workspace-personal"})

        def ids(path):
            return {item["id"] for item in self.call("GET", path, owner, 200)["items"]}

        self.assertEqual(ids("/v1/orders"), {first_order["id"], second_order["id"], personal_order["id"]})
        self.assertEqual(ids("/v1/orders?scope=customer"), {personal_order["id"]})
        self.assertEqual(ids(f"/v1/orders?scope=organization&organization={first}"), {first_order["id"]})
        self.assertEqual(ids(f"/v1/orders?scope=organization&organization={second}"), {second_order["id"]})
        assigned = self.call("GET", "/v1/orders?scope=technician", technician, 200)["items"]
        self.assertEqual([order["id"] for order in assigned], [first_order["id"]])
        self.assertEqual(self.call("GET", "/v1/orders?scope=customer", technician, 200)["items"], [])
        self.call("GET", f"/v1/orders?scope=organization&organization={first}", finance, 404)
        self.call("GET", "/v1/orders?scope=organization", owner, 422)

    def test_moyasar_sandbox_notification_checks_provider_and_records_one_confirmation(self):
        path = "/v1/payments/moyasar/test-webhook"
        secret = "fixture-webhook-secret"
        payment = uuid4()
        event = {"id": "event-1", "type": "payment_paid", "secret_token": secret,
                 "live": False, "data": {"id": str(payment), "amount": 1}}
        self.assertEqual(self.client.post(path, json=event).status_code, 503)
        with self.assertRaisesRegex(ValueError, "cannot run in production"):
            Settings("production", self.url, moyasar_test_key="sk_test_fixture", moyasar_webhook_secret=secret)
        with self.assertRaisesRegex(ValueError, "requires a test key"):
            Settings("test", self.url, moyasar_test_key="sk_live_fixture", moyasar_webhook_secret=secret)

        org, owner, service, area = self.organization("webhook-fees")
        self.technician(org, owner, service, area, 24.7)
        self.execute("UPDATE organization_services SET amount_minor=105 WHERE id=%s", (service,))
        order = self.make_order("webhook-order", self.make_quote(org, service)["id"])
        engagement = self.execute("SELECT id FROM provider_engagements WHERE order_id=%s", (order["id"],))["id"]

        def register_payment(provider_id, environment="sandbox"):
            return self.execute("""
                INSERT INTO payment_references (order_id,provider,environment,provider_reference,
                    amount_minor,currency,organization_id,engagement_id)
                VALUES (%s,'moyasar',%s,%s,105,'SAR',%s,%s) RETURNING id
            """, (order["id"], environment, str(provider_id), org, engagement))["id"]

        local_id = register_payment(payment)
        test_client = self.enterContext(TestClient(create_service_app(Settings(
            "test", self.url, requests_per_minute=10_000,
            moyasar_test_key="sk_test_fixture", moyasar_webhook_secret=secret,
        ))))
        provider = {"id": str(payment), "status": "paid", "amount": 105, "currency": "SAR",
                    "refunded": 0, "metadata": {"order_id": order["id"]}}
        with patch("field_service.payment_verification.http.client.HTTPSConnection") as connect:
            response = connect.return_value.getresponse.return_value
            response.status = 200
            response.read.return_value = json.dumps(provider).encode()

            self.assertEqual(test_client.post(path, json={**event, "secret_token": "wrong"}).status_code, 403)
            self.assertEqual(test_client.post(path, json={**event, "live": True}).status_code, 403)
            self.assertEqual(test_client.post(path, json={**event, "type": "payment_failed"}).status_code, 204)
            connect.assert_not_called()

            webhook_id = uuid4()
            challenge = {"id": "verify-1", "type": "webhook_verification", "secret_token": secret,
                         "data": {"webhook_id": str(webhook_id), "verification_code": "124530"}}
            response.status = 204
            response.read.return_value = b""
            self.assertEqual(test_client.post(path, json=challenge).status_code, 204)
            verification = connect.return_value.request.call_args
            self.assertEqual(verification.args, ("POST", f"/v1/webhooks/{webhook_id}/verify"))
            self.assertEqual(json.loads(verification.kwargs["body"]), {"code": "124530"})
            response.status = 200

            for mismatch in ({"amount": 1}, {"currency": "USD"}, {"status": "authorized"}, {"refunded": 1},
                             {"metadata": {"order_id": str(uuid4())}}, {"id": str(uuid4())}, {"live": True}):
                with self.subTest(mismatch=mismatch):
                    response.read.return_value = json.dumps({**provider, **mismatch}).encode()
                    self.assertEqual(test_client.post(path, json=event).status_code, 409)
            response.status = 302
            self.assertEqual(test_client.post(path, json=event).status_code, 503)
            self.assertEqual(self.execute("SELECT count(*) AS total FROM payment_events")["total"], 0)

            response.status = 200
            response.read.return_value = json.dumps(provider).encode()
            for event_id in ("event-1", "event-1", "event-2"):
                accepted = test_client.post(path, json={**event, "id": event_id})
                self.assertEqual(accepted.status_code, 204, accepted.text)
            connect.assert_called_with("api.moyasar.com", timeout=5)
            self.assertEqual(connect.return_value.request.call_args.args, ("GET", f"/v1/payments/{payment}"))

            other_payment = uuid4()
            register_payment(other_payment)
            response.read.return_value = json.dumps({**provider, "id": str(other_payment)}).encode()
            self.assertEqual(test_client.post(path, json={**event, "data": {"id": str(other_payment)}}).status_code, 409)

            live_payment = uuid4()
            register_payment(live_payment, "live")
            response.read.return_value = json.dumps({**provider, "id": str(live_payment)}).encode()
            self.assertEqual(test_client.post(path, json={
                **event, "id": "live-reference", "data": {"id": str(live_payment)},
            }).status_code, 409)

        self.assertEqual(self.execute("SELECT count(*) AS total FROM payment_events")["total"], 2)
        self.assertEqual(self.execute("SELECT count(*) AS total FROM payment_confirmations")["total"], 1)
        self.assertEqual(self.execute("""
            SELECT platform_fee_minor, recipient_net_minor FROM payment_fee_results WHERE payment_id=%s
        """, (local_id,)), {"platform_fee_minor": 11, "recipient_net_minor": 94})
        self.assertEqual(self.execute("""
            SELECT count(*) AS total FROM outbox_events WHERE event_type='payment.confirmed'
        """)["total"], 1)

    def test_memberships_reviews_shops_and_account_disable(self):
        org, owner, svc, area = self.organization("first")
        other, other_owner, _, _ = self.organization("second")
        pending, pending_owner, _, _ = self.organization("pending",approve=False)
        self.call("POST",f"/v1/review/organizations/{pending}/approve",pending_owner,403)
        self.call("GET",f"/v1/organizations/{pending}/provider-offers",pending_owner,404)
        ops, fin = self.actor("operations"), self.actor("finance")
        ops_id = self.member(org,owner,ops,"operations")
        self.member(other,other_owner,ops,"operations")
        self.member(org,owner,fin,"finance")
        pending_tech, pending_id = self.technician(org,owner,svc,area,24.8,approve=False)
        self.call("POST",f"/v1/review/technicians/{pending_tech[0]}/approve",owner,403)
        self.call("POST",f"/v1/organizations/{org}/shops",pending_tech,404,{"display_name":"shop"})
        self.call("POST",f"/v1/organizations/{org}/shops",fin,404,{"display_name":"shop"})
        self.call("POST",f"/v1/organizations/{org}/shops",ops,201,{"display_name":"shop"})
        self.call("GET",f"/v1/organizations/{org}/finance",fin,200)
        self.call("GET",f"/v1/organizations/{org}/finance",ops,404)
        self.call("GET",f"/v1/organizations/{org}/orders/export",fin,404)
        self.call("GET",f"/v1/organizations/{org}/orders/export",ops,200)
        self.call("DELETE",f"/v1/organizations/{org}/memberships/{ops_id}",owner,204)
        self.call("GET",f"/v1/organizations/{org}/orders/export",ops,404)
        self.call("GET",f"/v1/organizations/{other}/orders/export",ops,200)
        self.call("DELETE","/v1/account",ops,204)
        self.call("GET","/v1/me",ops,401)
        self.call("GET",f"/v1/organizations/{other}/orders/export",ops,401)
        invitee = self.actor("invitee")
        invite = self.call("POST",f"/v1/organizations/{org}/invitations",owner,201,
                           {"user_id":str(invitee[0]),"role":"operations"})
        self.call("POST","/v1/membership-invitations/accept",fin,404,{"token":invite["token"]})
        self.execute("UPDATE membership_invitations SET expires_at=now()-interval '1 second' WHERE token_hash=%s",
                     (_session_digest(invite["token"]),))
        self.call("POST","/v1/membership-invitations/accept",invitee,404,{"token":invite["token"]})

    def test_dispatcher_invites_and_assigns_technician_within_own_organization(self):
        organization, owner, service, area = self.organization("dispatch")
        other, other_owner, other_service, other_area = self.organization("unrelated")
        self.technician(other, other_owner, other_service, other_area, 24.72)
        dispatcher = self.actor("Dispatcher")
        technician = self.actor("Technician invitee")
        dispatcher_membership = self.member(organization, owner, dispatcher, "operations")
        invitations = f"/v1/organizations/{organization}/invitations"
        payload = {"user_id": str(technician[0]), "role": "technician"}
        self.call("POST", f"/v1/organizations/{other}/invitations", dispatcher, 404, payload)
        for unauthorized_role in ("operations", "finance"):
            self.call("POST", invitations, dispatcher, 404, {**payload, "role": unauthorized_role})

        invite = self.call("POST", invitations, dispatcher, 201, payload)
        member = self.call("POST", "/v1/membership-invitations/accept", technician, 201,
                           {"token": invite["token"]})["id"]
        self.call("POST", "/v1/technician-profile", technician, 201)
        self.call("POST", f"/v1/review/technicians/{technician[0]}/approve", self.reviewer, 200)
        self.call("PUT", f"/v1/organizations/{organization}/technicians/{member}/skills/{service}", dispatcher, 200)
        preferences = f"/v1/organizations/{organization}/technician-preferences"
        self.call("PUT", preferences, technician, 200, {
            "available": True, "service_id": str(service), "area_id": str(area),
            "starts_at": (self.when - timedelta(hours=1)).isoformat(),
            "ends_at": (self.when + timedelta(hours=2)).isoformat(),
            "latitude": 24.71, "longitude": 46.7,
        })
        order = self.make_order("dispatch-test", self.make_quote(organization, service)["id"])
        unrelated = self.make_order("dispatch-unrelated", self.make_quote(other, other_service)["id"])
        offers = f"/v1/orders/{order['id']}/technician-offers"
        self.call("POST", f"/v1/orders/{unrelated['id']}/technician-offers", dispatcher, 404,
                  {"membership_id": member})
        offer = self.call("POST", offers, dispatcher, 201, {"membership_id": member})
        assignment = self.call("POST", f"/v1/technician-offers/{offer['id']}/accept", technician, 200)
        self.assertEqual((assignment["id"], assignment["status"]), (order["id"], "assigned"))

        membership = f"/v1/organizations/{organization}/memberships/{member}"
        self.call("DELETE", membership, dispatcher, 404)
        self.call("DELETE", membership, other_owner, 404)
        self.call("DELETE", membership, owner, 204)
        self.call("GET", f"/v1/orders/{order['id']}", technician, 404)
        self.call("POST", offers, dispatcher, 409, {"membership_id": member})

        pending = self.call("POST", invitations, dispatcher, 201, payload)
        self.call("DELETE", f"/v1/organizations/{organization}/memberships/{dispatcher_membership}", owner, 204)
        self.call("POST", "/v1/membership-invitations/accept", technician, 404, {"token": pending["token"]})

    def test_customer_quote_expiry_snapshot_idempotency_and_reopened_session(self):
        org, owner, service, area = self.organization("central")
        self.technician(org,owner,service,area,24.8)
        closed, _, _, _ = self.organization("closed",approve=False)
        self.assertEqual(self.call("GET",f"/v1/organizations/{closed}/catalog?district=north&scheduled_at={self.when.isoformat().replace('+','%2B')}",self.customer,200)["status"],"organization_unavailable")
        self.assertEqual(self.call("GET",f"/v1/organizations/{org}/catalog?district=south&scheduled_at={self.when.isoformat().replace('+','%2B')}",self.customer,200)["status"],"district_not_covered")
        payload = self.make_quote(org,service)
        self.execute("UPDATE organization_services SET amount_minor=10000 WHERE id=%s", (service,))
        self.call("POST","/v1/orders",self.customer,409,self.order_payload(payload["id"]),**{"Idempotency-Key":"changed"})
        payload = self.make_quote(org,service)
        self.execute("UPDATE service_quotes SET expires_at=now()-interval '1 minute' WHERE id=%s", (payload["id"],))
        self.call("POST","/v1/orders",self.customer,409,self.order_payload(payload["id"]),**{"Idempotency-Key":"expired"})
        payload = self.make_quote(org,service)
        first = self.make_order("committed",payload["id"])
        self.assertEqual(first,self.make_order("committed",payload["id"]))
        self.call("POST","/v1/orders",self.customer,409,self.order_payload(),**{"Idempotency-Key":"committed"})
        self.call("PUT","/v1/profile",self.customer,200,{"display_name":"تحديث اسم العميل"})
        self.call("PUT",f"/v1/addresses/{self.address}",self.customer,200,self.address_fields("Changed"))
        self.assertEqual(self.execute("SELECT address_snapshot FROM service_orders WHERE id=%s",(first["id"],))["address_snapshot"]["street"],"Test street")
        self.assertEqual(first["amount_minor"],10000)
        self.assertEqual(first["organization_id"],org)
        self.call("DELETE","/v1/auth/session",self.customer,204)
        self.call("GET",f"/v1/orders/{first['id']}",self.customer,401)
        renewed = self.actor("again",user=self.customer[0])
        self.assertEqual(self.call("GET",f"/v1/orders/{first['id']}",renewed,200),first)
        intruder = self.actor("outside")
        self.call("GET",f"/v1/orders/{first['id']}",intruder,404)
        self.call("PUT",f"/v1/addresses/{self.address}",intruder,404,self.address_fields())
        self.call("POST",f"/v1/orders/{first['id']}/transitions",intruder,404,{"expected_version":1,"status":"cancelled"})

    def test_concurrent_provider_and_technician_acceptance(self):
        first, first_owner, svc1, area1 = self.organization("first")
        second, second_owner, svc2, area2 = self.organization("second")
        teams = {}
        for org,owner,svc,area in [(first,first_owner,svc1,area1),(second,second_owner,svc2,area2)]:
            teams[org] = (owner,[self.technician(org,owner,svc,area,24.71),self.technician(org,owner,svc,area,24.72)])
        order = self.make_order("open")["id"]
        provider_requests = []
        for org,owner,svc in [(first,first_owner,svc1),(second,second_owner,svc2)]:
            offer = self.call("POST",f"/v1/organizations/{org}/orders/{order}/provider-offers",self.customer,201,
                              {"service_id":str(svc)})["id"]
            queue = self.call("GET",f"/v1/organizations/{org}/provider-offers",owner,200)
            self.assertNotIn("street",queue[0])
            self.assertNotIn("latitude",queue[0])
            self.call("GET",f"/v1/orders/{order}",owner,404)
            provider_requests.append((f"/v1/organizations/{org}/provider-offers/{offer}/accept",owner))
        self.assertEqual(self.competing_posts(provider_requests),[200,409])
        org = self.call("GET",f"/v1/orders/{order}",self.customer,200)["organization_id"]
        owner, team = teams[org]
        requests = [(f"/v1/technician-offers/{self.offer(order,owner,member)}/accept",actor) for actor,member in team]
        self.assertEqual(self.competing_posts(requests),[200,409])
        self.assertEqual(self.execute("""
            SELECT count(*) FROM technician_assignments a JOIN visits v ON v.id=a.visit_id
            WHERE v.order_id=%s AND a.ended_at IS NULL
        """, (order,))["count"],1)

    def test_candidates_decline_expiry_and_provider_transfer(self):
        first, owner, svc, area = self.organization("near")
        other, other_owner, other_svc, other_area = self.organization("far")
        closest, near_id = self.technician(first,owner,svc,area,24.701)
        second, next_id = self.technician(first,owner,svc,area,24.702)
        third, third_id = self.technician(first,owner,svc,area,24.704)
        _, stale = self.technician(first,owner,svc,area,24.7001)
        self.technician(other,other_owner,other_svc,other_area,24.72)
        self.execute("UPDATE technician_preferences SET location_at=now()-interval '1 hour' WHERE membership_id=%s",(stale,))
        order = self.make_order("transfer",self.make_quote(first,svc)["id"])
        order_id = order["id"]
        self.assertEqual([i["membership_id"] for i in self.call("GET",f"/v1/orders/{order_id}/candidates",owner,200)],
                         [near_id,next_id,third_id])
        offer = self.offer(order_id,owner,near_id)
        self.call("POST",f"/v1/technician-offers/{offer}/decline",closest,200)
        expired = self.offer(order_id,owner,next_id)
        self.execute("UPDATE technician_offers SET created_at=now()-interval '2 hours',expires_at=now()-interval '1 hour' WHERE id=%s",(expired,))
        self.call("POST",f"/v1/technician-offers/{expired}/accept",second,409)
        self.assertEqual([i["membership_id"] for i in self.call("GET",f"/v1/orders/{order_id}/candidates",owner,200)], [third_id])
        accepted = self.offer(order_id,owner,third_id)
        self.assertEqual(self.call("GET",f"/v1/organizations/{first}/technician-preferences",self.actor("Renew",user=third[0]),200)["available"],True)
        assigned=self.call("POST",f"/v1/technician-offers/{accepted}/accept",third,200)
        moving=self.call("POST",f"/v1/orders/{order_id}/transitions",third,200,
                         {"expected_version":assigned["version"],"status":"en_route"})
        session=self.execute("""
            SELECT s.id FROM tracking_sessions s JOIN technician_assignments a ON a.id=s.assignment_id
            WHERE a.offer_id=%s AND s.ended_at IS NULL
        """,(accepted,))["id"]
        tracking_path = f"/v1/orders/{order_id}/tracking/location"
        self.call("POST", f"/v1/orders/{order_id}/tracking/{session}/points", third, 204, {
            "sequence": 1, "captured_at": datetime.now(timezone.utc).isoformat(),
            "latitude": 24.7, "longitude": 46.7, "accuracy_meters": 10,
        })
        self.assertEqual(self.call("GET", tracking_path, owner, 200)["point"]["sequence"], 1)
        self.call("GET", tracking_path, other_owner, 404)
        conversation = f"/v1/orders/{order_id}/messages"
        previous_message = self.call("POST", conversation, third, 201, {"body": "Old engagement"})
        proposal = self.call("POST",f"/v1/organizations/{other}/orders/{order_id}/provider-offers",self.customer,201,
                             {"service_id":str(other_svc)})["id"]
        self.call("POST",f"/v1/orders/{order_id}/reassign",self.customer,409,{
            "reason":"transfer","expected_version":moving["version"],"provider_offer_id":proposal})
        self.call("POST",f"/v1/organizations/{other}/provider-offers/{proposal}/authorize-transfer",other_owner,200)
        transferred=self.call("POST",f"/v1/orders/{order_id}/reassign",self.customer,200,{
            "reason":"transfer","expected_version":moving["version"],"provider_offer_id":proposal})
        self.assertEqual(transferred["reference"],order["reference"])
        self.assertEqual(transferred["organization_id"],other)
        self.assertFalse(self.execute("SELECT save_latest_location(%s,2,now(),24.7,46.7,10) AS written",(session,))["written"])
        self.call("POST", f"/v1/orders/{order_id}/tracking/{session}/points", third, 404, {
            "sequence": 2, "captured_at": datetime.now(timezone.utc).isoformat(),
            "latitude": 24.7, "longitude": 46.7, "accuracy_meters": 10,
        })
        self.call("GET",f"/v1/orders/{order_id}/events",third,404)
        self.call("GET", tracking_path, owner, 404)
        self.call("GET", tracking_path, third, 404)
        self.call("GET", conversation, third, 404)
        self.assertEqual(self.call("GET", conversation, other_owner, 200)["items"], [])
        self.call("GET", f"{conversation}?after={previous_message['id']}", other_owner, 404)
        self.assertEqual(self.call("GET", tracking_path, other_owner, 200),
                         {"status": "inactive", "session_id": None, "point": None})
        self.call("GET",f"/v1/orders/{order_id}",owner,404)
        self.assertEqual(self.execute("""
            SELECT count(*) FROM order_events WHERE order_id=%s AND reason='transfer'
        """,(order_id,))["count"],1)

    def test_order_departure_opens_one_tracking_session_until_arrival_or_cancellation(self):
        org, owner, service, area = self.organization("tracking-lifecycle")
        technician, membership = self.technician(org, owner, service, area, 24.71)
        for outcome in ("arrived", "cancelled"):
            with self.subTest(outcome=outcome):
                order = self.make_order(f"tracking-{outcome}", self.make_quote(org, service)["id"])
                offer = self.offer(order["id"], owner, membership)
                assigned = self.call("POST", f"/v1/technician-offers/{offer}/accept", technician, 200)
                query = """
                    SELECT s.id,s.ended_at,s.expires_at>s.started_at AS bounded
                    FROM tracking_sessions s JOIN technician_assignments a ON a.id=s.assignment_id
                    WHERE a.offer_id=%s AND s.organization_id=%s
                """
                self.assertIsNone(self.execute(query, (offer, org)))
                transitions = f"/v1/orders/{order['id']}/transitions"
                departure = {"status": "en_route", "expected_version": assigned["version"]}
                self.call("POST", transitions, self.customer, 409, departure)
                moving = self.call("POST", transitions, technician, 200, departure)
                session = self.execute(query, (offer, org))
                self.assertIsNone(session["ended_at"])
                self.assertTrue(session["bounded"])
                self.call("POST", transitions, technician, 409, departure)
                self.assertEqual(self.execute(query, (offer, org))["id"], session["id"])
                self.call("POST", transitions, technician if outcome=="arrived" else self.customer, 200,
                          {"status": outcome, "expected_version": moving["version"]})
                self.assertIsNotNone(self.execute(query, (offer, org))["ended_at"])
                self.assertFalse(self.execute("SELECT save_latest_location(%s,1,now(),24.7,46.7,10) AS written",
                                              (session["id"],))["written"])

    def test_tracking_point_requires_active_assignment_and_retries_do_not_move_it(self):
        org, owner, service, area = self.organization("point-ingest")
        technician, membership = self.technician(org, owner, service, area, 24.71)
        order = self.make_order("latest-point", self.make_quote(org, service)["id"])
        offer = self.offer(order["id"], owner, membership)
        assigned = self.call("POST", f"/v1/technician-offers/{offer}/accept", technician, 200)
        self.call("POST", f"/v1/orders/{order['id']}/transitions", technician, 200,
                  {"status": "en_route", "expected_version": assigned["version"]})
        session = self.execute("""
            SELECT s.id,s.started_at FROM tracking_sessions s
            JOIN technician_assignments a ON a.id=s.assignment_id WHERE a.offer_id=%s
        """, (offer,))
        active_route = f"/v1/orders/{order['id']}/tracking"
        visible_session = self.call("GET", active_route, technician, 200)
        self.assertEqual(visible_session, {"session_id": str(session["id"]), "last_sequence": None})
        route = f"{active_route}/{visible_session['session_id']}/points"
        now = self.execute("SELECT clock_timestamp() AS captured")["captured"]
        point = {"sequence": 1, "captured_at": now.isoformat(), "latitude": 24.7,
                 "longitude": 46.7, "accuracy_meters": 10}
        for actor in (self.customer, owner):
            self.call("GET", active_route, actor, 404)
            self.call("POST", route, actor, 404, point)
        self.call("POST", route, technician, 422, {**point, "captured_at": "2027-01-01T00:00:00"})
        for invalid in (session["started_at"] - timedelta(seconds=1), now + timedelta(hours=1)):
            self.call("POST", route, technician, 409, {**point, "captured_at": invalid.isoformat()})
        self.call("POST", route, technician, 204, point)
        query = "SELECT sequence,latitude,received_at FROM latest_locations WHERE session_id=%s"
        first = self.execute(query, (session["id"],))
        self.call("POST", route, technician, 204, point)
        self.call("POST", route, technician, 409, {**point, "latitude": 24.72})
        self.call("POST", route, technician, 409, {**point, "sequence": 0})
        self.assertEqual(self.execute(query, (session["id"],)), first)
        self.call("POST", route, technician, 204, {**point, "sequence": 2, "latitude": 24.72})
        latest = self.execute(query, (session["id"],))
        self.assertEqual((latest["sequence"], latest["latitude"]), (2, 24.72))
        self.assertEqual(self.call("GET", active_route, technician, 200),
                         {"session_id": str(session["id"]), "last_sequence": 2})

        stop = f"{active_route}/{visible_session['session_id']}"
        for actor in (self.customer, owner):
            self.call("DELETE", stop, actor, 404)
        self.assertEqual(self.call("GET", f"{active_route}/location", self.customer, 200)["status"], "available")
        self.call("DELETE", stop, technician, 204)
        self.call("GET", active_route, technician, 404)
        self.call("POST", route, technician, 404, {**point, "sequence": 3})
        self.assertEqual(self.call("GET", f"{active_route}/location", self.customer, 200)["status"], "inactive")

    def test_order_feed_resumes_and_rechecks_membership_before_returning_events(self):
        org, owner, service, area = self.organization("order-feed")
        technician, membership = self.technician(org, owner, service, area, 24.71)
        dispatcher = self.actor("Operations")
        operations = self.member(org, owner, dispatcher, "operations")
        unrelated = self.actor("Unrelated customer")
        order = self.make_order("feed", self.make_quote(org, service)["id"])
        path = f"/v1/orders/{order['id']}/events"
        before = self.call("GET", path, dispatcher, 200)
        self.assertIn(f"id: {order['version']}\n", before)
        self.call("GET", path, unrelated, 404)

        offer = self.offer(order["id"], owner, membership)
        assigned = self.call("POST", f"/v1/technician-offers/{offer}/accept", technician, 200)
        resumed = self.call("GET", path, dispatcher, 200, **{"Last-Event-ID": str(order["version"])})
        self.assertIn(f"id: {assigned['version']}\n", resumed)
        self.assertNotIn(f"id: {order['version']}\n", resumed)
        self.assertNotIn("latitude", resumed)
        self.assertEqual(self.call("GET", f"{path}?after={assigned['version']}", self.customer, 200), "")

        self.call("DELETE", f"/v1/organizations/{org}/memberships/{operations}", owner, 204)
        self.call("GET", path, dispatcher, 404, **{"Last-Event-ID": str(assigned["version"])})
        self.call("DELETE", "/v1/auth/session", technician, 204)
        self.call("GET", path, technician, 401, **{"Last-Event-ID": str(assigned["version"])})

    def test_trip_route_returns_provider_geometry_and_fails_closed(self):
        fixture = self
        calls = []
        provider_code = "Ok"
        revoke = False

        class RoutingFixture(BaseHTTPRequestHandler):
            def do_GET(self):
                calls.append(self.path)
                if revoke:
                    fixture.execute("UPDATE app_sessions SET revoked_at=now() WHERE token_hash=%s",
                                    (_session_digest(fixture.customer[1]),))
                body = json.dumps({"code": provider_code, "routes": [{
                    "distance": 950, "duration": 186,
                    "geometry": {"type": "LineString", "coordinates": [[46.71, 24.71], [46.7, 24.7]]},
                }]}).encode()
                self.send_response(200)
                self.send_header("Content-Length", str(len(body)))
                self.end_headers()
                self.wfile.write(body)

            def log_message(self, *_):
                pass

        provider = ThreadingHTTPServer(("127.0.0.1", 0), RoutingFixture)
        worker = Thread(target=provider.serve_forever, daemon=True)
        worker.start()
        self.addCleanup(provider.server_close)
        self.addCleanup(worker.join, 5)
        self.addCleanup(provider.shutdown)
        self.app = create_service_app(Settings("test", self.url, requests_per_minute=10_000,
            osrm_origin=f"http://127.0.0.1:{provider.server_port}"))
        self.client = self.enterContext(TestClient(self.app))

        org, owner, service, area = self.organization("routing")
        technician, membership = self.technician(org, owner, service, area, 24.71)
        order = self.make_order("route", self.make_quote(org, service)["id"])
        offer = self.offer(order["id"], owner, membership)
        assigned = self.call("POST", f"/v1/technician-offers/{offer}/accept", technician, 200)
        base = f"/v1/orders/{order['id']}/tracking"
        self.call("POST", f"/v1/orders/{order['id']}/transitions", technician, 200,
                  {"status": "en_route", "expected_version": assigned["version"]})
        self.assertEqual(self.call("GET", f"{base}/route", self.customer, 200)["status"], "awaiting_location")
        self.assertEqual(calls, [])
        session = self.call("GET", base, technician, 200)["session_id"]
        self.call("POST", f"{base}/{session}/points", technician, 204, {
            "sequence": 1, "captured_at": datetime.now(timezone.utc).isoformat(),
            "latitude": 24.71, "longitude": 46.71, "accuracy_meters": 10,
        })
        self.call("GET", f"{base}/route", self.actor("unrelated"), 404)
        self.assertEqual(calls, [])
        route = self.call("GET", f"{base}/route", self.customer, 200)
        self.assertEqual(route["status"], "available")
        estimate = route["estimate"]
        self.assertEqual((estimate["provider"], estimate["duration_seconds"], estimate["distance_meters"]),
                         ("osrm", 186, 950))
        self.assertEqual(estimate["geometry"]["coordinates"], [[46.71, 24.71], [46.7, 24.7]])
        self.assertEqual(calls, ["/route/v1/driving/46.710000,24.710000;46.700000,24.700000?overview=simplified&geometries=geojson"])

        provider_code = "NoRoute"
        self.assertEqual(self.call("GET", f"{base}/route", self.customer, 200),
                         {"status": "unavailable", "estimate": None})
        provider_code = "Ok"
        revoke = True
        self.call("GET", f"{base}/route", self.customer, 401)

    def test_scoped_order_messages_tickets_and_single_completion_review(self):
        org, owner, service, area = self.organization("communication")
        technician, membership = self.technician(org, owner, service, area, 24.71)
        outsider = self.actor("Outside account")
        order = self.make_order("communication", self.make_quote(org, service)["id"])
        base = f"/v1/orders/{order['id']}"
        messages, tickets, review = (f"{base}/{name}" for name in ("messages", "support-tickets", "review"))
        self.call("GET", messages, outsider, 404)
        self.call("POST", tickets, outsider, 404, {"subject": "Test"})
        self.call("POST", review, self.customer, 409, {"rating": 5})
        first = self.call("POST", messages, self.customer, 201, {"body": "موعد الزيارة"})
        second = self.call("POST", messages, owner, 201, {"body": "تم التأكيد"})
        self.assertEqual(first["sender_role"], "customer")
        self.assertEqual(second["sender_role"], "operations")
        page = self.call("GET", messages+"?limit=1", owner, 200)
        self.assertEqual(page["items"], [first])
        self.assertEqual(page["after"], first["id"])
        self.assertEqual(self.call("GET", messages+f"?after={page['after']}", self.customer, 200)["items"], [second])
        self.call("GET", messages, technician, 404)

        offer = self.offer(order["id"], owner, membership)
        state = self.call("POST", f"/v1/technician-offers/{offer}/accept", technician, 200)
        self.assertEqual(self.call("GET", messages, technician, 200)["items"], [first, second])
        ticket = self.call("POST", tickets, self.customer, 201, {"subject": "متابعة الخدمة"})
        self.assertEqual(ticket["order_id"], order["id"])
        self.assertEqual(self.call("GET", tickets, self.customer, 200), [ticket])
        self.assertEqual(self.call("GET", tickets, owner, 200), [])

        for transition in ("en_route", "arrived", "in_progress", "completed"):
            state = self.call("POST", f"{base}/transitions", technician, 200,
                              {"status": transition, "expected_version": state["version"]})
        self.call("POST", review, owner, 404, {"rating": 5})
        rating = self.call("POST", review, self.customer, 201, {"rating": 5, "comment": "شكرًا"})
        self.assertEqual(self.call("GET", review, self.customer, 200), rating)
        self.assertEqual(self.call("GET", review, owner, 200), rating)
        self.call("POST", review, self.customer, 409, {"rating": 4})
        self.assertEqual(self.call("GET", review, self.customer, 200)["rating"], 5)
        self.call("POST", messages, self.customer, 409, {"body": "بعد الإكمال"})

    def test_cancellation_race_and_account_order_pagination(self):
        org, owner, service, area = self.organization("race")
        tech, member = self.technician(org,owner,service,area,24.71)
        first = self.make_order("first",self.make_quote(org,service)["id"])
        second = self.make_order("second",self.make_quote(org,service)["id"])
        page = self.call("GET","/v1/orders?limit=1",self.customer,200)
        following = self.call("GET",f"/v1/orders?limit=1&after={page['after']}",self.customer,200)
        self.assertEqual({page["items"][0]["id"],following["items"][0]["id"]},{first["id"],second["id"]})
        self.assertEqual(len(self.call("GET","/v1/orders",owner,200)["items"]),2)
        self.assertEqual(self.call("GET","/v1/orders",tech,200)["items"],[])
        offer = self.offer(first["id"],owner,member)
        barrier = Barrier(2)
        def submit(item):
            path, actor, body = item
            with TestClient(self.app) as client:
                barrier.wait(timeout=10)
                return client.post(path,headers={"Authorization":f"Bearer {actor[1]}"},json=body).status_code
        requests = [
            (f"/v1/technician-offers/{offer}/accept",tech,None),
            (f"/v1/orders/{first['id']}/transitions",self.customer,
             {"status":"cancelled","expected_version":first["version"]}),
        ]
        with ThreadPoolExecutor(max_workers=2) as pool:
            self.assertEqual(sorted(pool.map(submit,requests)),[200,409])
        order = self.call("GET",f"/v1/orders/{first['id']}",self.customer,200)
        self.assertIn(order["status"],{"assigned","cancelled"})
        self.assertEqual(order["version"],first["version"]+1)
        self.call("DELETE",f"/v1/organizations/{org}/technicians/{member}/skills/{service}",owner,204)
        self.assertEqual(self.call("GET",f"/v1/orders/{second['id']}/candidates",owner,200),[])

    def test_state_extras_resources_and_revoked_membership(self):
        org,owner,svc,area=self.organization("test-scope")
        foreign,foreign_owner,_,_=self.organization("outside")
        tech,member=self.technician(org,owner,svc,area,24.71)
        denied,denied_id=self.technician(org,owner,svc,area,24.711,approve=False)
        order=self.make_order("states",self.make_quote(org,svc)["id"])["id"]
        self.call("POST",f"/v1/orders/{order}/technician-offers",owner,409,{"membership_id":denied_id})
        invitation=self.offer(order,owner,member)
        assigned=self.call("POST",f"/v1/technician-offers/{invitation}/accept",tech,200)
        self.call("GET",f"/v1/orders/{order}/events",foreign_owner,404)
        self.call("GET",f"/v1/organizations/{org}/orders/export",foreign_owner,404)
        attachment=self.execute("""
            INSERT INTO attachments (owner_id,organization_id,order_id,engagement_id,object_key,purpose)
            SELECT %s,organization_id,order_id,id,'test-evidence','visit_evidence'
            FROM provider_engagements WHERE order_id=%s RETURNING id
        """,(tech[0],order))["id"]
        self.call("GET",f"/v1/orders/{order}/attachments/{attachment}",foreign_owner,404)
        self.call("GET",f"/v1/orders/{order}/attachments/{attachment}",tech,200)
        self.call("POST",f"/v1/orders/{order}/transitions",owner,409,
                  {"status":"en_route","expected_version":assigned["version"]})
        current=assigned
        for state in ("en_route","arrived","in_progress"):
            current=self.call("POST",f"/v1/orders/{order}/transitions",tech,200,
                              {"status":state,"expected_version":current["version"]})
        extra=self.call("POST",f"/v1/orders/{order}/extras",tech,201,{"item_key":"part","amount_minor":2000})
        uri=f"/v1/orders/{order}/extras/{extra['id']}/decision"
        self.call("PUT",uri,tech,404,{"decision":"accepted","version":1,"amount_minor":2000})
        self.call("PUT",uri,self.customer,409,{"decision":"accepted","version":1,"amount_minor":2500})
        accepted=self.call("PUT",uri,self.customer,200,{"decision":"accepted","version":1,"amount_minor":2000})
        self.assertEqual(accepted,self.call("PUT",uri,self.customer,200,{"decision":"accepted","version":1,"amount_minor":2000}))
        self.assertEqual(self.execute("SELECT count(*) FROM extra_work WHERE order_id=%s AND decision='accepted'",(order,))["count"],1)
        completed=self.call("POST",f"/v1/orders/{order}/transitions",tech,200,
                            {"status":"completed","expected_version":current["version"]})
        self.assertEqual(completed["status"],"completed")
        active=self.make_order("revocation",self.make_quote(org,svc)["id"])["id"]
        offer=self.offer(active,owner,member)
        self.call("POST",f"/v1/technician-offers/{offer}/accept",tech,200)
        self.call("GET",f"/v1/orders/{active}/events",tech,200)
        self.call("DELETE",f"/v1/organizations/{org}/memberships/{member}",owner,204)
        self.call("GET",f"/v1/orders/{active}/events",tech,404)
        self.assertEqual(self.call("GET",f"/v1/orders/{active}",self.customer,200)["status"],"requested")
        self.execute("UPDATE app_sessions SET created_at=now()-interval '2 hours',expires_at=now()-interval '1 hour' WHERE token_hash=%s",
                     (_session_digest(self.customer[1]),))
        self.call("GET",f"/v1/orders/{active}",self.customer,401)
