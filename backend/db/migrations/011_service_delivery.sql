CREATE TABLE platform_reviewers (user_id uuid PRIMARY KEY REFERENCES users);
CREATE TABLE organization_applications (
    organization_id uuid PRIMARY KEY REFERENCES organizations,
    applicant_id uuid NOT NULL REFERENCES users,
    reviewed_by uuid REFERENCES users,
    reviewed_at timestamptz
);
CREATE UNIQUE INDEX organization_active_owner_idx ON memberships (organization_id)
    WHERE role_key = 'owner' AND state = 'active';

CREATE TABLE technician_profiles (
    user_id uuid PRIMARY KEY REFERENCES users,
    state text NOT NULL DEFAULT 'pending' CHECK (state IN ('pending', 'approved')),
    reviewed_by uuid REFERENCES users,
    reviewed_at timestamptz
);

CREATE TABLE customer_addresses (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id uuid NOT NULL REFERENCES users,
    label text NOT NULL CHECK (btrim(label) <> ''),
    district_code text NOT NULL CHECK (district_code ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    street text NOT NULL CHECK (btrim(street) <> ''),
    latitude double precision NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude double precision NOT NULL CHECK (longitude BETWEEN -180 AND 180)
);

CREATE TABLE membership_invitations (
    token_hash bytea PRIMARY KEY CHECK (octet_length(token_hash) = 32),
    organization_id uuid NOT NULL,
    intended_user_id uuid NOT NULL REFERENCES users,
    role_key text NOT NULL CHECK (role_key IN ('operations','finance','technician')),
    invited_by uuid NOT NULL REFERENCES users,
    expires_at timestamptz NOT NULL,
    accepted_at timestamptz,
    FOREIGN KEY (organization_id, role_key) REFERENCES organization_roles
);

CREATE TABLE organization_shops (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL REFERENCES organizations,
    label text NOT NULL CHECK (btrim(label) <> '')
);

CREATE TABLE technician_preferences (
    organization_id uuid NOT NULL,
    membership_id uuid NOT NULL,
    role_key text NOT NULL DEFAULT 'technician' CHECK (role_key = 'technician'),
    available boolean NOT NULL DEFAULT false,
    latitude double precision CHECK (latitude BETWEEN -90 AND 90),
    longitude double precision CHECK (longitude BETWEEN -180 AND 180),
    location_at timestamptz,
    PRIMARY KEY (organization_id, membership_id),
    FOREIGN KEY (organization_id, membership_id, role_key) REFERENCES memberships (organization_id, id, role_key),
    CHECK ((latitude IS NULL) = (longitude IS NULL) AND (latitude IS NULL) = (location_at IS NULL))
);

CREATE TABLE service_quotes (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id uuid NOT NULL REFERENCES users,
    organization_id uuid NOT NULL,
    service_id uuid NOT NULL,
    area_id uuid NOT NULL,
    scheduled_at timestamptz NOT NULL,
    amount_minor bigint NOT NULL CHECK (amount_minor >= 0),
    currency varchar(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    expires_at timestamptz NOT NULL,
    consumed_at timestamptz,
    FOREIGN KEY (organization_id, service_id, area_id) REFERENCES service_coverage
);

ALTER TABLE service_orders ADD COLUMN scheduled_at timestamptz;
ALTER TABLE service_orders ADD COLUMN district_code text;

CREATE TABLE provider_offers (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL,
    order_id uuid NOT NULL REFERENCES service_orders,
    service_id uuid NOT NULL,
    amount_minor bigint NOT NULL CHECK (amount_minor >= 0),
    currency varchar(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    expires_at timestamptz NOT NULL,
    state text NOT NULL DEFAULT 'offered' CHECK (state IN ('offered','transfer_ready','accepted','declined','expired','cancelled')),
    FOREIGN KEY (organization_id, service_id) REFERENCES organization_services (organization_id, id)
);
CREATE UNIQUE INDEX provider_open_offer_idx ON provider_offers (organization_id, order_id)
    WHERE state IN ('offered','transfer_ready');

ALTER TABLE extra_work ADD COLUMN engagement_id uuid;
ALTER TABLE extra_work ADD COLUMN organization_id uuid;
ALTER TABLE extra_work ADD COLUMN version integer NOT NULL DEFAULT 1 CHECK (version > 0);
ALTER TABLE extra_work ADD COLUMN decided_by uuid REFERENCES users;
ALTER TABLE extra_work ADD FOREIGN KEY (organization_id, order_id, engagement_id)
    REFERENCES provider_engagements (organization_id, order_id, id);
ALTER TABLE extra_work ADD CHECK ((engagement_id IS NULL) = (organization_id IS NULL));

ALTER TABLE payment_references ADD COLUMN organization_id uuid;
ALTER TABLE payment_references ADD COLUMN engagement_id uuid;
ALTER TABLE payment_references ADD FOREIGN KEY (organization_id, order_id, engagement_id)
    REFERENCES provider_engagements (organization_id, order_id, id);
ALTER TABLE payment_references ADD CHECK ((organization_id IS NULL) = (engagement_id IS NULL));
