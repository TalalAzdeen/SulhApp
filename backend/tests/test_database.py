import os
import shutil
import tempfile
import unittest
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from threading import Barrier
from uuid import uuid4

import psycopg
from fastapi.testclient import TestClient
from psycopg import sql
from psycopg.conninfo import conninfo_to_dict, make_conninfo
from psycopg.types.json import Jsonb

from field_service.config import Settings
from field_service.main import create_app
from field_service.migrate import migrate, migration_directory
from field_service.worker import process_next, project_order_event, replay_dead

DATABASE = os.environ.get("TEST_DATABASE_URL")


@contextmanager
def isolated_schema():
    name = "test_" + uuid4().hex
    with psycopg.connect(DATABASE, autocommit=True) as admin:
        admin.execute(sql.SQL("CREATE SCHEMA {}").format(sql.Identifier(name)))
    url = make_conninfo(DATABASE, options=f"-c search_path={name},public")
    try:
        yield url
    finally:
        with psycopg.connect(DATABASE, autocommit=True) as admin:
            admin.execute(sql.SQL("DROP SCHEMA {} CASCADE").format(sql.Identifier(name)))


@unittest.skipUnless(DATABASE, "TEST_DATABASE_URL must point at isolated PostgreSQL test database")
class DatabaseTests(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        if Settings.load({"APP_ENV": "test", "DATABASE_URL": DATABASE}).database_url != DATABASE:
            raise ValueError("Missing test database")
        scope = isolated_schema()
        cls.url = scope.__enter__()
        cls.addClassCleanup(scope.__exit__, None, None, None)
        migrate(cls.url, migration_directory())

    def setUp(self):
        self.db = psycopg.connect(self.url)
        self.addCleanup(self.db.close)

    def insert(self, query, args=()):
        return self.db.execute(query, args).fetchone()[0]

    def user(self):
        return self.insert("INSERT INTO users (display_name) VALUES ('Test participant') RETURNING id")

    def org(self):
        org = self.insert(
            "INSERT INTO organizations (slug,display_name,state) VALUES (%s,'Test org','active') RETURNING id",
            (uuid4().hex,),
        )
        self.db.execute("INSERT INTO organization_roles VALUES (%s,'technician'),(%s,'operations')", (org, org))
        return org

    def member(self, organization, user, role="technician"):
        return self.insert("""
            INSERT INTO memberships (organization_id,user_id,role_key,state)
            VALUES (%s,%s,%s,'active') RETURNING id
        """, (organization, user, role))

    def service_type(self):
        return self.insert("INSERT INTO service_types (code,label_ar) VALUES (%s,'صيانة') RETURNING id", (uuid4().hex,))

    def service(self, org, kind):
        return self.insert("""
            INSERT INTO organization_services (organization_id,service_type_id,amount_minor,currency,duration_minutes)
            VALUES (%s,%s,5000,'SAR',60) RETURNING id
        """, (org, kind))

    def order(self, user, kind):
        return self.insert("""
            INSERT INTO service_orders (customer_id,service_type_id,address_snapshot,amount_minor,currency,changed_by)
            VALUES (%s,%s,%s,5000,'SAR',%s) RETURNING id
        """, (user, kind, Jsonb({"district": "test"}), user))

    def trip(self):
        org, tech, client, kind = self.org(), self.user(), self.user(), self.service_type()
        service, member, order = self.service(org, kind), self.member(org, tech), self.order(client, kind)
        engagement = self.insert("""
            INSERT INTO provider_engagements (organization_id,order_id,service_id,amount_minor,currency)
            VALUES (%s,%s,%s,5000,'SAR') RETURNING id
        """, (org, order, service))
        visit = self.insert("""
            INSERT INTO visits (organization_id,order_id,engagement_id) VALUES (%s,%s,%s) RETURNING id
        """, (org, order, engagement))
        return org, member, visit, order, engagement

    def offer(self, org, member, visit):
        return self.insert("""
            INSERT INTO technician_offers (organization_id,visit_id,membership_id,expires_at)
            VALUES (%s,%s,%s,now()+interval '5 minutes') RETURNING id
        """, (org, visit, member))

    def rejects(self, error, statement, parameters=()):
        with self.assertRaises(error), self.db.transaction():
            self.db.execute(statement, parameters)

    def test_live_database_readiness(self):
        with TestClient(create_app(Settings("test", DATABASE))) as client:
            self.assertEqual(client.get("/health/ready").json(), {"status": "ready"})

    def test_empty_upgrade_repeat_and_modified_version(self):
        with isolated_schema() as url, tempfile.TemporaryDirectory() as scratch:
            from pathlib import Path

            directory = Path(scratch)
            files = sorted(migration_directory().glob("*.sql"))
            shutil.copy2(files[0], directory)
            self.assertEqual(migrate(url, directory), [1])
            marker = "kept across migrations"
            with psycopg.connect(url) as db:
                db.execute("INSERT INTO users (display_name) VALUES (%s)", (marker,))
            for source in files[1:]:
                shutil.copy2(source, directory)
            self.assertEqual(migrate(url, directory), list(range(2, len(files) + 1)))
            self.assertEqual(migrate(url, directory), [])
            with psycopg.connect(url) as db:
                self.assertEqual(db.execute("SELECT display_name FROM users").fetchone()[0], marker)
            with (directory / files[0].name).open("a") as editable:
                editable.write("\n-- changed\n")
            with self.assertRaisesRegex(ValueError, "has changed"):
                migrate(url, directory)

    def test_identity_memberships_isolate_organization_and_role(self):
        first, second, user = self.org(), self.org(), self.user()
        self.member(first, user)
        other = self.member(second, user, "operations")
        self.db.execute("INSERT INTO identity_links VALUES ('oidc','test-subject',%s)", (user,))
        self.rejects(
            psycopg.errors.UniqueViolation, "INSERT INTO identity_links VALUES ('oidc','test-subject',%s)", (user,),
        )
        self.rejects(
            psycopg.errors.UniqueViolation,
            "INSERT INTO memberships (organization_id,user_id,role_key) VALUES (%s,%s,'technician')",
            (first, user),
        )
        self.db.execute("UPDATE memberships SET state='revoked' WHERE id=%s", (other,))
        active = self.db.execute("SELECT organization_id FROM memberships WHERE user_id=%s AND state='active'", (user,)).fetchall()
        self.assertEqual(active, [(first,)])

    def test_catalog_rejects_cross_org_and_lists_availability(self):
        first, second, tech, kind = self.org(), self.org(), self.user(), self.service_type()
        service, member = self.service(first, kind), self.member(first, tech)
        area = self.insert("INSERT INTO service_areas (organization_id,code,label_ar) VALUES (%s,'north','شمال') RETURNING id", (first,))
        wrong = self.insert("INSERT INTO service_areas (organization_id,code,label_ar) VALUES (%s,'north','شمال') RETURNING id", (second,))
        self.rejects(psycopg.errors.ForeignKeyViolation, "INSERT INTO service_coverage VALUES (%s,%s,%s)", (first, service, wrong))
        self.db.execute("INSERT INTO service_coverage VALUES (%s,%s,%s)", (first, service, area))
        self.db.execute("INSERT INTO technician_skills (organization_id,membership_id,service_id) VALUES (%s,%s,%s)", (first, member, service))
        self.db.execute("""
            INSERT INTO availability_windows (organization_id,membership_id,service_id,area_id,starts_at,ends_at)
            VALUES (%s,%s,%s,%s,now()-interval '1 hour',now()+interval '1 hour')
        """, (first, member, service, area))
        self.assertEqual(self.db.execute("""
            SELECT membership_id FROM availability_windows
            WHERE organization_id=%s AND service_id=%s AND area_id=%s AND now()>=starts_at AND now()<ends_at
        """, (first, service, area)).fetchall(), [(member,)])

    def test_order_snapshot_and_one_active_provider(self):
        org, _, _, order, engagement = self.trip()
        reference, address, amount, version = self.db.execute(
            "SELECT public_reference,address_snapshot,amount_minor,version FROM service_orders WHERE id=%s", (order,),
        ).fetchone()
        other = self.org()
        kind = self.insert("SELECT service_type_id FROM service_orders WHERE id=%s", (order,))
        other_service = self.service(other, kind)
        statement = """
            INSERT INTO provider_engagements (organization_id,order_id,service_id,amount_minor,currency)
            VALUES (%s,%s,%s,7000,'SAR')
        """
        self.rejects(psycopg.errors.UniqueViolation, statement, (other, order, other_service))
        self.db.execute("UPDATE provider_engagements SET ended_at=now() WHERE id=%s", (engagement,))
        self.db.execute(statement, (other, order, other_service))
        self.assertEqual(self.db.execute(
            "SELECT public_reference,address_snapshot,amount_minor,version FROM service_orders WHERE id=%s", (order,),
        ).fetchone(), (reference, address, amount, version))

    def test_assignments_concurrent_and_membership_scope(self):
        org, first_member, visit, _, _ = self.trip()
        second_member = self.member(org, self.user())
        outsider = self.member(self.org(), self.user())
        self.rejects(psycopg.errors.ForeignKeyViolation, """
            INSERT INTO technician_offers (organization_id,visit_id,membership_id,expires_at)
            VALUES (%s,%s,%s,now()+interval '5 minutes')
        """, (org, visit, outsider))
        offers = [(member, self.offer(org, member, visit)) for member in (first_member, second_member)]
        self.db.commit()
        barrier = Barrier(2)

        def assign(item):
            member, offer_id = item
            try:
                with psycopg.connect(self.url) as db:
                    barrier.wait(timeout=10)
                    db.execute("""
                        INSERT INTO technician_assignments (organization_id,visit_id,membership_id,offer_id)
                        VALUES (%s,%s,%s,%s)
                    """, (org, visit, member, offer_id))
            except psycopg.errors.UniqueViolation:
                return False
            return True

        with ThreadPoolExecutor(2) as executor:
            self.assertEqual(sorted(executor.map(assign, offers)), [False, True])
        self.assertEqual(self.insert("SELECT count(*) FROM technician_assignments WHERE visit_id=%s", (visit,)), 1)

    def test_events_and_outbox_atomic_with_rollback(self):
        marker = uuid4()
        self.db.execute("SELECT set_config('field_service.request_id',%s,true)", (marker.hex,))
        customer, kind = self.user(), self.service_type()
        order = self.order(customer, kind)
        statement = "UPDATE service_orders SET state='assigned',version=version+1,change_reason='test' WHERE id=%s"
        with self.assertRaisesRegex(ValueError, "rollback"), self.db.transaction():
            self.db.execute(statement, (order,))
            self.assertEqual(self.insert("SELECT count(*) FROM order_events WHERE order_id=%s", (order,)), 2)
            raise ValueError("rollback")
        self.assertEqual(self.insert("SELECT count(*) FROM order_events WHERE order_id=%s", (order,)), 1)
        self.assertEqual(self.insert("SELECT count(*) FROM outbox_events WHERE correlation_id=%s", (marker,)), 1)
        self.rejects(psycopg.errors.CheckViolation, "UPDATE service_orders SET state='assigned' WHERE id=%s", (order,))
        self.db.execute(statement, (order,))
        self.assertEqual(self.db.execute("""
            SELECT version,previous_state,state,actor_id FROM order_events WHERE order_id=%s ORDER BY version
        """, (order,)).fetchall(), [(1, None, "requested", customer), (2, "requested", "assigned", customer)])
        self.assertEqual(self.insert("SELECT count(*) FROM outbox_events WHERE correlation_id=%s", (marker,)), 2)

    def test_tracking_accepts_increasing_points_and_stops_after_end(self):
        org, member, visit, _, engagement = self.trip()
        offer = self.offer(org, member, visit)
        assignment = self.insert("""
            INSERT INTO technician_assignments (organization_id,visit_id,membership_id,offer_id)
            VALUES (%s,%s,%s,%s) RETURNING id
        """, (org, visit, member, offer))
        session = self.insert("""
            INSERT INTO tracking_sessions (organization_id,assignment_id,expires_at)
            VALUES (%s,%s,now()+interval '30 minutes') RETURNING id
        """, (org, assignment))
        submit = "SELECT save_latest_location(%s,%s,now(),24.7,46.7,15)"
        self.assertFalse(self.insert(submit, (uuid4(), 1)))
        self.assertTrue(self.insert(submit, (session, 2)))
        self.assertFalse(self.insert(submit, (session, 1)))
        self.assertFalse(self.insert(submit, (session, 2)))
        self.assertTrue(self.insert(submit, (session, 3)))
        self.db.execute("UPDATE provider_engagements SET ended_at=now() WHERE id=%s", (engagement,))
        self.assertFalse(self.insert(submit, (session, 4)))
        self.assertEqual(self.insert("SELECT sequence FROM latest_locations WHERE session_id=%s", (session,)), 3)

    def test_idempotency_scope_and_worker_retry_dead_replay(self):
        with isolated_schema() as url:
            migrate(url, migration_directory())
            with psycopg.connect(url, autocommit=True) as db:
                account = db.execute("INSERT INTO users (display_name) VALUES ('test') RETURNING id").fetchone()[0]
                correlation = uuid4()
                entry = "INSERT INTO idempotency_keys (account_id,operation,request_key,request_hash) VALUES (%s,%s,'key',%s)"
                db.execute(entry, (account, "order.create", "a" * 64))
                with self.assertRaises(psycopg.errors.UniqueViolation):
                    db.execute(entry, (account, "order.create", "b" * 64))
                db.execute(entry, (account, "order.cancel", "b" * 64))
                event_id = db.execute("""
                    INSERT INTO outbox_events (event_key,event_type,correlation_id,payload)
                    VALUES ('test','order.changed',%s,%s) RETURNING id
                """, (correlation, Jsonb({"order_id": str(uuid4()), "version": 1, "state": "requested"}))).fetchone()[0]

                def fail_after_write(*args):
                    project_order_event(*args)
                    raise ValueError("test payload not for logs")

                with self.assertLogs("field_service.worker", level="INFO") as logs:
                    self.assertTrue(process_next(db, fail_after_write, max_attempts=2))
                    self.assertEqual(db.execute("SELECT state FROM outbox_events").fetchone(), ("pending",))
                    self.assertFalse(process_next(db, fail_after_write, max_attempts=2))
                    db.execute("UPDATE outbox_events SET available_at=now()")
                    self.assertTrue(process_next(db, fail_after_write, max_attempts=2))
                    self.assertEqual(db.execute("SELECT state FROM outbox_events").fetchone(), ("dead",))
                    self.assertEqual(db.execute("SELECT count(*) FROM worker_events").fetchone(), (0,))
                    self.assertTrue(replay_dead(db, event_id))
                    self.assertTrue(process_next(db))
                    self.assertFalse(process_next(db))
                self.assertTrue(all(correlation.hex in line for line in logs.output))
                self.assertEqual(db.execute("SELECT count(*) FROM worker_events").fetchone(), (1,))
                self.assertEqual(db.execute("SELECT state FROM outbox_events").fetchone(), ("processed",))

    def test_vault_enforces_attachment_engagement_and_payment_environment(self):
        org, member, _, order, engagement = self.trip()
        owner = self.insert("SELECT user_id FROM memberships WHERE id=%s", (member,))
        self.rejects(psycopg.errors.ForeignKeyViolation, """
            INSERT INTO attachments (owner_id,organization_id,order_id,engagement_id,object_key,purpose)
            VALUES (%s,%s,%s,%s,'test-key','visit_evidence')
        """, (owner, self.org(), order, engagement))
        payment = self.insert("""
            INSERT INTO payment_references (order_id,provider,environment,provider_reference,amount_minor,currency)
            VALUES (%s,'gateway','sandbox','test-1',5000,'SAR') RETURNING id
        """, (order,))
        self.rejects(psycopg.errors.ForeignKeyViolation, "INSERT INTO payment_events VALUES ('gateway','live','a',%s)", (payment,))
        self.db.execute("INSERT INTO payment_events VALUES ('gateway','sandbox','a',%s)", (payment,))
        self.rejects(psycopg.errors.UniqueViolation, "INSERT INTO payment_events VALUES ('gateway','sandbox','a',%s)", (payment,))

    def test_retention_and_query_plans(self):
        from field_service.worker import purge_tracking

        org, member, visit, order, _ = self.trip()
        offer = self.offer(org, member, visit)
        assignment = self.insert("""
            INSERT INTO technician_assignments (organization_id,visit_id,membership_id,offer_id)
            VALUES (%s,%s,%s,%s) RETURNING id
        """, (org, visit, member, offer))
        session = self.insert("""
            INSERT INTO tracking_sessions (organization_id,assignment_id,expires_at)
            VALUES (%s,%s,now()+interval '30 minutes') RETURNING id
        """, (org, assignment))
        self.assertTrue(self.insert("SELECT save_latest_location(%s,1,now(),24.7,46.7,15)", (session,)))
        self.assertEqual(purge_tracking(self.db), 0)
        self.db.execute("UPDATE tracking_sessions SET ended_at=now() WHERE id=%s", (session,))
        self.assertEqual(purge_tracking(self.db), 1)
        self.assertEqual(self.insert("SELECT count(*) FROM tracking_sessions WHERE id=%s", (session,)), 1)
        self.assertEqual(self.insert("SELECT count(*) FROM latest_locations WHERE session_id=%s", (session,)), 0)
        expired = self.insert("""
            INSERT INTO tracking_sessions (organization_id,assignment_id,started_at,expires_at)
            VALUES (%s,%s,now()-interval '2 hours',now()+interval '1 minute') RETURNING id
        """, (org, assignment))
        self.assertTrue(self.insert("SELECT save_latest_location(%s,1,now()-interval '1 hour',24.7,46.7,15)", (expired,)))
        self.db.execute("UPDATE tracking_sessions SET expires_at=now()-interval '1 second' WHERE id=%s", (expired,))
        events_before = self.insert("SELECT count(*) FROM order_events WHERE order_id=%s", (order,))
        self.assertEqual(purge_tracking(self.db), 1)
        self.assertEqual(purge_tracking(self.db), 0)
        self.assertEqual(self.insert("SELECT count(*) FROM order_events WHERE order_id=%s", (order,)), events_before)
        self.assertEqual(self.insert("SELECT count(*) FROM latest_locations WHERE session_id=%s", (expired,)), 0)
        customer = self.insert("SELECT customer_id FROM service_orders WHERE id=%s", (order,))
        self.db.execute("SET LOCAL enable_seqscan = off")
        customer_plan = self.db.execute("""
            EXPLAIN SELECT id FROM service_orders WHERE customer_id=%s ORDER BY created_at DESC,id LIMIT 20
        """, (customer,)).fetchall()
        organization_plan = self.db.execute("""
            EXPLAIN SELECT id FROM provider_engagements WHERE organization_id=%s
            ORDER BY started_at DESC,id LIMIT 20
        """, (org,)).fetchall()
        self.assertIn("service_orders_customer_list_idx", str(customer_plan))
        self.assertIn("provider_org_orders_idx", str(organization_plan))

    @unittest.skipUnless(os.environ.get("PG_TEST_BIN"), "PG_TEST_BIN must contain pg_dump and pg_restore")
    def test_backup_restore_order_and_events(self):
        import subprocess
        from pathlib import Path

        with isolated_schema() as source_url, tempfile.TemporaryDirectory() as scratch:
            migrate(source_url, migration_directory())
            with psycopg.connect(source_url) as source:
                source_name = source.execute("SELECT current_schema()").fetchone()[0]
                customer = source.execute("INSERT INTO users (display_name) VALUES ('Backup marker') RETURNING id").fetchone()[0]
                kind = source.execute("INSERT INTO service_types (code,label_ar) VALUES ('restore','ترميم') RETURNING id").fetchone()[0]
                order = source.execute("""
                    INSERT INTO service_orders (customer_id,service_type_id,address_snapshot,changed_by)
                    VALUES (%s,%s,'{"district":"test"}',%s) RETURNING id
                """, (customer, kind, customer)).fetchone()[0]
            bins = Path(os.environ["PG_TEST_BIN"])
            archive = Path(scratch) / "backup.dump"
            target_name = "restore_" + uuid4().hex
            with psycopg.connect(DATABASE, autocommit=True) as admin:
                admin.execute(sql.SQL("CREATE DATABASE {}").format(sql.Identifier(target_name)))
            try:
                for program, connection, args in [
                    ("pg_dump", DATABASE, ["-Fc", "-n", source_name, "-f", str(archive)]),
                    ("pg_restore", make_conninfo(DATABASE, dbname=target_name),
                     ["--dbname", target_name, "--no-owner", "--exit-on-error", str(archive)]),
                ]:
                    result = subprocess.run(
                        [str(bins / program), *args],
                        env={**os.environ, **{
                            "PG" + k.upper(): v for k, v in conninfo_to_dict(connection).items()
                            if k in {"host", "port", "user", "password", "sslmode"}
                        }, "PGDATABASE": conninfo_to_dict(connection)["dbname"]},
                        text=True, capture_output=True,
                    )
                    # Keep connection strings and tool diagnostics out of failing CI output.
                    self.assertEqual(result.returncode, 0, f"{program} unsuccessful")
                target_url = make_conninfo(DATABASE, dbname=target_name, options=f"-c search_path={source_name},public")
                with psycopg.connect(target_url) as target:
                    self.assertEqual(target.execute("SELECT count(*) FROM service_orders WHERE id=%s", (order,)).fetchone(), (1,))
                    self.assertEqual(target.execute("SELECT count(*) FROM order_events WHERE order_id=%s", (order,)).fetchone(), (1,))
            finally:
                with psycopg.connect(DATABASE, autocommit=True) as admin:
                    admin.execute(sql.SQL("DROP DATABASE {} WITH (FORCE)").format(sql.Identifier(target_name)))
