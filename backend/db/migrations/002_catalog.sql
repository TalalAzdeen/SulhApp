CREATE TABLE service_types (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    code text NOT NULL UNIQUE,
    label_ar text NOT NULL CHECK (btrim(label_ar) <> '')
);

CREATE TABLE service_areas (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL REFERENCES organizations,
    code text NOT NULL,
    label_ar text NOT NULL,
    UNIQUE (organization_id, code),
    UNIQUE (organization_id, id)
);

CREATE TABLE organization_services (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL REFERENCES organizations,
    service_type_id uuid NOT NULL REFERENCES service_types,
    amount_minor bigint NOT NULL CHECK (amount_minor >= 0),
    currency varchar(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    duration_minutes integer NOT NULL CHECK (duration_minutes > 0),
    active boolean NOT NULL DEFAULT true,
    UNIQUE (organization_id, service_type_id),
    UNIQUE (organization_id, id)
);

CREATE TABLE service_coverage (
    organization_id uuid NOT NULL,
    service_id uuid NOT NULL,
    area_id uuid NOT NULL,
    PRIMARY KEY (organization_id, service_id, area_id),
    FOREIGN KEY (organization_id, service_id) REFERENCES organization_services (organization_id, id),
    FOREIGN KEY (organization_id, area_id) REFERENCES service_areas (organization_id, id)
);

CREATE TABLE technician_skills (
    organization_id uuid NOT NULL,
    membership_id uuid NOT NULL,
    service_id uuid NOT NULL,
    role_key text NOT NULL DEFAULT 'technician' CHECK (role_key = 'technician'),
    PRIMARY KEY (organization_id, membership_id, service_id),
    FOREIGN KEY (organization_id, membership_id, role_key) REFERENCES memberships (organization_id, id, role_key),
    FOREIGN KEY (organization_id, service_id) REFERENCES organization_services (organization_id, id)
);

CREATE TABLE availability_windows (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL,
    membership_id uuid NOT NULL,
    service_id uuid NOT NULL,
    area_id uuid NOT NULL,
    starts_at timestamptz NOT NULL,
    ends_at timestamptz NOT NULL CHECK (ends_at > starts_at),
    FOREIGN KEY (organization_id, membership_id, service_id) REFERENCES technician_skills,
    FOREIGN KEY (organization_id, service_id, area_id) REFERENCES service_coverage
);
CREATE INDEX availability_area_time_idx ON availability_windows
    (organization_id, service_id, area_id, starts_at, ends_at);
