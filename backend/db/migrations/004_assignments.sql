CREATE TABLE technician_offers (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL,
    visit_id uuid NOT NULL,
    membership_id uuid NOT NULL,
    role_key text NOT NULL DEFAULT 'technician' CHECK (role_key = 'technician'),
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL CHECK (expires_at > created_at),
    state text NOT NULL DEFAULT 'offered' CHECK (state IN ('offered', 'accepted', 'declined', 'expired', 'cancelled')),
    FOREIGN KEY (organization_id, visit_id) REFERENCES visits (organization_id, id),
    FOREIGN KEY (organization_id, membership_id, role_key) REFERENCES memberships (organization_id, id, role_key),
    UNIQUE (organization_id, visit_id, membership_id, id)
);
CREATE INDEX technician_offer_expiry_idx ON technician_offers (expires_at) WHERE state = 'offered';

CREATE TABLE technician_assignments (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL,
    visit_id uuid NOT NULL,
    membership_id uuid NOT NULL,
    offer_id uuid NOT NULL UNIQUE,
    started_at timestamptz NOT NULL DEFAULT now(),
    ended_at timestamptz CHECK (ended_at >= started_at),
    FOREIGN KEY (organization_id, visit_id, membership_id, offer_id)
        REFERENCES technician_offers (organization_id, visit_id, membership_id, id),
    UNIQUE (organization_id, id)
);
CREATE UNIQUE INDEX technician_one_active_idx ON technician_assignments (visit_id) WHERE ended_at IS NULL;
