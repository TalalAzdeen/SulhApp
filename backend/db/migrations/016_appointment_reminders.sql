CREATE TABLE appointment_reminders (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id uuid NOT NULL REFERENCES service_orders,
    scheduled_at timestamptz NOT NULL,
    due_at timestamptz NOT NULL,
    state text NOT NULL DEFAULT 'pending' CHECK (state IN ('pending','published','cancelled','expired')),
    published_at timestamptz,
    CHECK (state <> 'published' OR published_at IS NOT NULL)
);
CREATE UNIQUE INDEX appointment_reminder_current_idx ON appointment_reminders (order_id,scheduled_at)
    WHERE state IN ('pending','published');
CREATE INDEX appointment_reminder_due_idx ON appointment_reminders (due_at,id) WHERE state='pending';

CREATE FUNCTION enqueue_appointment_reminder(target_order uuid, appointment timestamptz)
RETURNS void LANGUAGE sql AS $$
    INSERT INTO appointment_reminders (order_id,scheduled_at,due_at)
    SELECT target_order,appointment,appointment - interval '1 hour'
    WHERE appointment > statement_timestamp()
    ON CONFLICT (order_id,scheduled_at) WHERE state IN ('pending','published') DO NOTHING;
$$;

CREATE FUNCTION schedule_visit_reminder() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF EXISTS (SELECT 1 FROM provider_engagements WHERE id=NEW.engagement_id AND ended_at IS NULL) THEN
        PERFORM enqueue_appointment_reminder(NEW.order_id,NEW.scheduled_at);
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER visit_reminder AFTER INSERT ON visits
    FOR EACH ROW EXECUTE FUNCTION schedule_visit_reminder();

CREATE FUNCTION update_order_reminders() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.state IN ('completed','cancelled') OR NEW.scheduled_at IS DISTINCT FROM OLD.scheduled_at THEN
        UPDATE appointment_reminders SET state='cancelled'
        WHERE order_id=NEW.id AND state IN ('pending','published');
    END IF;
    IF NEW.scheduled_at IS DISTINCT FROM OLD.scheduled_at AND NEW.state NOT IN ('completed','cancelled')
        AND EXISTS (SELECT 1 FROM provider_engagements WHERE order_id=NEW.id AND ended_at IS NULL) THEN
        PERFORM enqueue_appointment_reminder(NEW.id,NEW.scheduled_at);
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER order_reminders AFTER UPDATE OF scheduled_at,state ON service_orders
    FOR EACH ROW EXECUTE FUNCTION update_order_reminders();

INSERT INTO appointment_reminders (order_id,scheduled_at,due_at)
SELECT o.id,o.scheduled_at,o.scheduled_at - interval '1 hour'
FROM service_orders o JOIN provider_engagements e ON e.order_id=o.id
WHERE o.scheduled_at > statement_timestamp() AND o.state NOT IN ('completed','cancelled') AND e.ended_at IS NULL;

CREATE OR REPLACE FUNCTION record_order_transition() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.version <> 1 OR NEW.state <> 'requested' THEN
            RAISE EXCEPTION 'New orders must begin at requested, version 1' USING ERRCODE = '23514';
        END IF;
        INSERT INTO order_events (order_id,version,state,actor_id,reason)
        VALUES (NEW.id,NEW.version,NEW.state,NEW.changed_by,NEW.change_reason);
    ELSIF NEW.state IS DISTINCT FROM OLD.state OR NEW.scheduled_at IS DISTINCT FROM OLD.scheduled_at THEN
        IF NEW.version <> OLD.version + 1 THEN
            RAISE EXCEPTION 'Order change requires next version' USING ERRCODE = '23514';
        END IF;
        INSERT INTO order_events (order_id,version,previous_state,state,actor_id,reason)
        VALUES (NEW.id,NEW.version,OLD.state,NEW.state,NEW.changed_by,NEW.change_reason);
    ELSIF NEW.version <> OLD.version THEN
        RAISE EXCEPTION 'Order version requires state or appointment change' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;
