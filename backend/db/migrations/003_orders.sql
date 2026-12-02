CREATE TABLE service_orders (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    public_reference uuid NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    customer_id uuid NOT NULL REFERENCES users,
    service_type_id uuid NOT NULL REFERENCES service_types,
    state text NOT NULL DEFAULT 'requested'
        CHECK (state IN ('requested', 'assigned', 'en_route', 'arrived', 'in_progress', 'completed', 'cancelled')),
    version bigint NOT NULL DEFAULT 1 CHECK (version > 0),
    address_snapshot jsonb NOT NULL CHECK (jsonb_typeof(address_snapshot) = 'object' AND address_snapshot <> '{}'::jsonb),
    amount_minor bigint CHECK (amount_minor >= 0),
    currency varchar(3) CHECK (currency ~ '^[A-Z]{3}$'),
    changed_by uuid NOT NULL REFERENCES users,
    change_reason text,
    created_at timestamptz NOT NULL DEFAULT now(),
    CHECK ((amount_minor IS NULL) = (currency IS NULL))
);
CREATE INDEX service_orders_customer_list_idx ON service_orders (customer_id, created_at DESC, id);

CREATE TABLE provider_engagements (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL,
    order_id uuid NOT NULL REFERENCES service_orders,
    service_id uuid NOT NULL,
    amount_minor bigint NOT NULL CHECK (amount_minor >= 0),
    currency varchar(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    started_at timestamptz NOT NULL DEFAULT now(),
    ended_at timestamptz CHECK (ended_at >= started_at),
    FOREIGN KEY (organization_id, service_id) REFERENCES organization_services (organization_id, id),
    UNIQUE (organization_id, id),
    UNIQUE (organization_id, order_id, id)
);
CREATE UNIQUE INDEX provider_one_active_idx ON provider_engagements (order_id) WHERE ended_at IS NULL;
CREATE INDEX provider_org_orders_idx ON provider_engagements (organization_id, started_at DESC, id);

CREATE TABLE visits (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL,
    order_id uuid NOT NULL,
    engagement_id uuid NOT NULL,
    scheduled_at timestamptz,
    FOREIGN KEY (organization_id, order_id, engagement_id)
        REFERENCES provider_engagements (organization_id, order_id, id),
    UNIQUE (organization_id, id)
);
