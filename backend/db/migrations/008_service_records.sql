CREATE TABLE attachments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id uuid NOT NULL REFERENCES users,
    organization_id uuid REFERENCES organizations,
    order_id uuid,
    engagement_id uuid,
    object_key text NOT NULL UNIQUE CHECK (btrim(object_key) <> ''),
    purpose text NOT NULL CHECK (purpose IN ('verification', 'visit_evidence')),
    FOREIGN KEY (organization_id, order_id, engagement_id)
        REFERENCES provider_engagements (organization_id, order_id, id),
    CHECK (
        (purpose = 'verification' AND order_id IS NULL AND engagement_id IS NULL)
        OR (purpose = 'visit_evidence' AND organization_id IS NOT NULL AND order_id IS NOT NULL AND engagement_id IS NOT NULL)
    )
);

CREATE TABLE support_tickets (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id uuid NOT NULL REFERENCES service_orders,
    requester_id uuid NOT NULL REFERENCES users,
    subject text NOT NULL CHECK (btrim(subject) <> ''),
    opened_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE extra_work (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id uuid NOT NULL REFERENCES service_orders,
    item_key text NOT NULL,
    amount_minor bigint NOT NULL CHECK (amount_minor >= 0),
    currency varchar(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    decision text NOT NULL DEFAULT 'pending' CHECK (decision IN ('pending', 'accepted', 'rejected')),
    UNIQUE (order_id, item_key)
);

CREATE TABLE payment_references (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    order_id uuid NOT NULL REFERENCES service_orders,
    provider text NOT NULL,
    environment text NOT NULL CHECK (environment IN ('sandbox', 'live')),
    provider_reference text NOT NULL,
    amount_minor bigint NOT NULL CHECK (amount_minor > 0),
    currency varchar(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    UNIQUE (provider, environment, provider_reference),
    UNIQUE (provider, environment, id)
);

CREATE TABLE payment_events (
    provider text NOT NULL,
    environment text NOT NULL,
    provider_event_id text NOT NULL,
    payment_id uuid NOT NULL,
    received_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (provider, environment, payment_id) REFERENCES payment_references (provider, environment, id),
    PRIMARY KEY (provider, environment, provider_event_id)
);
