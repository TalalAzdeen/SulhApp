CREATE TABLE notification_devices (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    installation uuid NOT NULL,
    session_hash bytea NOT NULL REFERENCES app_sessions ON DELETE CASCADE,
    order_events boolean NOT NULL,
    payment_events boolean NOT NULL,
    UNIQUE (session_hash,installation)
);

CREATE TABLE device_notifications (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    device_id uuid NOT NULL REFERENCES notification_devices ON DELETE CASCADE,
    event_key text NOT NULL REFERENCES worker_events,
    event_type text NOT NULL CHECK (event_type IN ('order.changed','payment.confirmed')),
    order_id uuid NOT NULL REFERENCES service_orders,
    order_state text,
    created_at timestamptz NOT NULL DEFAULT statement_timestamp(),
    acknowledged_at timestamptz,
    UNIQUE (device_id,event_key),
    CHECK (
        (event_type='payment.confirmed' AND order_state IS NULL) OR
        (event_type='order.changed' AND order_state IS NOT NULL
            AND order_state IN ('requested','assigned','en_route','arrived','in_progress','completed','cancelled'))
    )
);
CREATE INDEX device_pending_notification_idx ON device_notifications (device_id,id)
    WHERE acknowledged_at IS NULL;

CREATE FUNCTION deregister_notification_devices() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    DELETE FROM notification_devices WHERE session_hash=NEW.token_hash;
    RETURN NEW;
END;
$$;
CREATE TRIGGER session_notification_devices AFTER UPDATE OF revoked_at ON app_sessions
    FOR EACH ROW WHEN (OLD.revoked_at IS NULL AND NEW.revoked_at IS NOT NULL)
    EXECUTE FUNCTION deregister_notification_devices();

CREATE FUNCTION notification_recipients(target uuid, customer_only boolean)
RETURNS TABLE (user_id uuid) LANGUAGE sql STABLE AS $$
    SELECT o.customer_id FROM service_orders o WHERE o.id=target
    UNION
    SELECT m.user_id FROM provider_engagements e
    JOIN organizations org ON org.id=e.organization_id AND org.state='active'
    JOIN memberships m ON m.organization_id=e.organization_id AND m.state='active'
    WHERE NOT customer_only AND e.order_id=target AND e.ended_at IS NULL AND (
        m.role_key IN ('owner','operations') OR (
            m.role_key='technician' AND EXISTS (
                SELECT 1 FROM visits v JOIN technician_assignments a ON a.visit_id=v.id
                WHERE v.engagement_id=e.id AND a.membership_id=m.id AND a.ended_at IS NULL
            )
        )
    );
$$;

-- Only the payment integration records a confirmation after validating a
-- successful provider event. An event receipt alone is not a confirmation.
ALTER TABLE payment_events ADD UNIQUE (provider,environment,provider_event_id,payment_id);
CREATE TABLE payment_confirmations (
    payment_id uuid PRIMARY KEY,
    provider text NOT NULL,
    environment text NOT NULL,
    provider_event_id text NOT NULL,
    confirmed_at timestamptz NOT NULL DEFAULT statement_timestamp(),
    FOREIGN KEY (provider,environment,provider_event_id,payment_id)
        REFERENCES payment_events (provider,environment,provider_event_id,payment_id)
);

CREATE FUNCTION enqueue_payment_confirmation_notice() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO outbox_events (event_key,event_type,correlation_id,payload)
    SELECT 'payment-confirmed:' || p.id,'payment.confirmed',
        coalesce(nullif(current_setting('field_service.request_id',true),'')::uuid,gen_random_uuid()),
        jsonb_build_object('payment_id',p.id,'order_id',p.order_id)
    FROM payment_references p WHERE p.id=NEW.payment_id;
    RETURN NEW;
END;
$$;
CREATE TRIGGER payment_confirmation_notice AFTER INSERT ON payment_confirmations
    FOR EACH ROW EXECUTE FUNCTION enqueue_payment_confirmation_notice();
