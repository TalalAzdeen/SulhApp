CREATE TABLE order_events (
    order_id uuid NOT NULL REFERENCES service_orders,
    version bigint NOT NULL CHECK (version > 0),
    previous_state text,
    state text NOT NULL,
    actor_id uuid NOT NULL REFERENCES users,
    reason text,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (order_id, version)
);

CREATE FUNCTION record_order_transition() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.version <> 1 OR NEW.state <> 'requested' THEN
            RAISE EXCEPTION 'New orders must begin at requested, version 1' USING ERRCODE = '23514';
        END IF;
        INSERT INTO order_events (order_id, version, state, actor_id, reason)
        VALUES (NEW.id, NEW.version, NEW.state, NEW.changed_by, NEW.change_reason);
    ELSIF NEW.state IS DISTINCT FROM OLD.state THEN
        IF NEW.version <> OLD.version + 1 THEN
            RAISE EXCEPTION 'Order transition requires next version' USING ERRCODE = '23514';
        END IF;
        INSERT INTO order_events (order_id, version, previous_state, state, actor_id, reason)
        VALUES (NEW.id, NEW.version, OLD.state, NEW.state, NEW.changed_by, NEW.change_reason);
    ELSIF NEW.version <> OLD.version THEN
        RAISE EXCEPTION 'Order version requires state change' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER service_order_event
AFTER INSERT OR UPDATE ON service_orders FOR EACH ROW EXECUTE FUNCTION record_order_transition();
