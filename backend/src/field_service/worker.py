import argparse
import logging
import time
from collections.abc import Callable

import psycopg

from .config import Settings
from .notifications import queue_device_notifications
from .reminders import publish_next_reminder

logger = logging.getLogger("field_service.worker")
Handler = Callable[[psycopg.Connection, str, str, dict], None]


def project_order_event(db: psycopg.Connection, key: str, event_type: str, payload: dict):
    if event_type == "order.changed" and {"order_id", "version", "state"} <= payload.keys():
        state = payload["state"]
    elif event_type == "payment.confirmed" and {"order_id", "payment_id"} <= payload.keys():
        confirmed = db.execute("""
            SELECT 1 FROM payment_confirmations c JOIN payment_references p ON p.id=c.payment_id
            WHERE c.payment_id=%s AND p.order_id=%s
        """, (payload["payment_id"], payload["order_id"])).fetchone()
        if not confirmed:
            raise ValueError("Payment confirmation is missing")
        state = None
    else:
        raise ValueError("Unsupported order event")
    inserted = db.execute(
        """INSERT INTO worker_events (event_key, event_type) VALUES (%s, %s)
           ON CONFLICT (event_key) DO NOTHING""",
        (key, event_type),
    ).rowcount
    if inserted:
        queue_device_notifications(db, key, event_type, payload["order_id"], state)


def process_next(db: psycopg.Connection, handler: Handler = project_order_event, *, max_attempts=5) -> bool:
    if max_attempts < 1:
        raise ValueError("max_attempts must be positive")
    with db.transaction():
        event = db.execute("""
            SELECT id, event_key, event_type, correlation_id, payload, attempts
            FROM outbox_events WHERE state = 'pending' AND available_at <= now()
            ORDER BY available_at, id FOR UPDATE SKIP LOCKED LIMIT 1
        """).fetchone()
        if event is None:
            return False
        event_id, key, event_type, correlation, payload, attempts = event
        try:
            # Handlers write through this transaction. External delivery requires
            # its own idempotent integration and is handled in a subsequent task.
            with db.transaction():
                handler(db, key, event_type, payload)
        except Exception as exc:
            state = "dead" if attempts + 1 >= max_attempts else "pending"
            delay = min(15 * 2 ** min(attempts, 8), 3600)
            db.execute("""
                UPDATE outbox_events
                SET attempts = attempts + 1, state = %s, last_error_code = %s,
                    available_at = now() + %s * interval '1 second'
                WHERE id = %s
            """, (state, type(exc).__name__, delay, event_id))
            logger.warning("outbox_failed id=%s event_id=%s state=%s", correlation.hex, event_id, state)
        else:
            db.execute("""
                UPDATE outbox_events SET attempts = attempts + 1, state = 'processed',
                    processed_at = now(), last_error_code = NULL WHERE id = %s
            """, (event_id,))
            logger.info("outbox_processed id=%s event_id=%s", correlation.hex, event_id)
    return True


def replay_dead(db: psycopg.Connection, event_id: int) -> bool:
    with db.transaction():
        return bool(db.execute("""
            UPDATE outbox_events SET state = 'pending', attempts = 0,
                available_at = now(), last_error_code = NULL
            WHERE id = %s AND state = 'dead'
        """, (event_id,)).rowcount)


def purge_tracking(db: psycopg.Connection) -> int:
    with db.transaction():
        count = db.execute("SELECT purge_latest_locations(statement_timestamp(), 500)").fetchone()[0]
    if count:
        logger.info("tracking_locations_purged count=%s", count)
    return count


def main():
    parser = argparse.ArgumentParser(description="Process durable field-service events")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--once", action="store_true")
    mode.add_argument("--replay-dead", type=int)
    mode.add_argument("--purge-tracking", action="store_true")
    args = parser.parse_args()
    logging.basicConfig(level=logging.INFO, format="%(levelname)s %(name)s %(message)s")
    with psycopg.connect(Settings.load().database_url, autocommit=True) as db:
        if args.replay_dead is not None:
            if not replay_dead(db, args.replay_dead):
                parser.exit(1, "Event is missing or is not in the dead queue\n")
            return
        if args.purge_tracking:
            purge_tracking(db)
            return
        next_purge = 0.0
        while True:
            if time.monotonic() >= next_purge:
                count = purge_tracking(db)
                next_purge = time.monotonic() + (1 if count == 500 else 60)
            reminder_published = publish_next_reminder(db)
            worked = process_next(db) or reminder_published
            if args.once:
                return
            if not worked:
                time.sleep(1)


if __name__ == "__main__":
    main()
