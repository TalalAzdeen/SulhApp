CREATE TABLE order_messages (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL,
    order_id uuid NOT NULL,
    engagement_id uuid NOT NULL,
    sender_id uuid NOT NULL REFERENCES users,
    sender_role text NOT NULL CHECK (sender_role IN ('customer', 'operations', 'technician')),
    body text NOT NULL CHECK (length(btrim(body)) BETWEEN 1 AND 2000),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    FOREIGN KEY (organization_id, order_id, engagement_id)
        REFERENCES provider_engagements (organization_id, order_id, id)
);

CREATE INDEX order_messages_page_idx ON order_messages (engagement_id, created_at, id);

CREATE TABLE order_reviews (
    order_id uuid PRIMARY KEY REFERENCES service_orders,
    customer_id uuid NOT NULL REFERENCES users,
    rating smallint NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment text CHECK (length(btrim(comment)) BETWEEN 1 AND 1000),
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX support_tickets_requester_order_idx
    ON support_tickets (requester_id, order_id, opened_at DESC, id);
