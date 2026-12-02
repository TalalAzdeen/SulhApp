CREATE TABLE idempotency_keys (
    account_id uuid NOT NULL REFERENCES users,
    operation text NOT NULL,
    request_key text NOT NULL,
    request_hash text NOT NULL CHECK (request_hash ~ '^[0-9a-f]{64}$'),
    response jsonb,
    created_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (account_id, operation, request_key),
    CHECK (length(request_key) BETWEEN 1 AND 128)
);

CREATE TABLE outbox_events (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_key text NOT NULL UNIQUE,
    event_type text NOT NULL,
    correlation_id uuid NOT NULL,
    payload jsonb NOT NULL CHECK (jsonb_typeof(payload) = 'object'),
    state text NOT NULL DEFAULT 'pending' CHECK (state IN ('pending', 'processed', 'dead')),
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    available_at timestamptz NOT NULL DEFAULT now(),
    processed_at timestamptz,
    last_error_code text,
    CHECK ((state = 'processed') = (processed_at IS NOT NULL))
);
CREATE INDEX outbox_due_idx ON outbox_events (available_at, id) WHERE state = 'pending';

CREATE TABLE worker_events (
    event_key text PRIMARY KEY,
    event_type text NOT NULL,
    accepted_at timestamptz NOT NULL DEFAULT now()
);

-- Publish the order version atomically with its state and audit record.
CREATE FUNCTION enqueue_order_event() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    correlation uuid := coalesce(nullif(current_setting('field_service.request_id', true), '')::uuid, gen_random_uuid());
BEGIN
    INSERT INTO outbox_events (event_key, event_type, correlation_id, payload)
    VALUES (
        'order:' || NEW.order_id || ':' || NEW.version, 'order.changed', correlation,
        jsonb_build_object('order_id', NEW.order_id, 'version', NEW.version, 'state', NEW.state)
    );
    RETURN NEW;
END;
$$;
CREATE TRIGGER order_event_outbox AFTER INSERT ON order_events
FOR EACH ROW EXECUTE FUNCTION enqueue_order_event();
