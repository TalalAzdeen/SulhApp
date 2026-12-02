CREATE TABLE users (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    display_name text NOT NULL CHECK (btrim(display_name) <> ''),
    disabled_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE identity_links (
    provider text NOT NULL,
    subject text NOT NULL,
    user_id uuid NOT NULL REFERENCES users,
    PRIMARY KEY (provider, subject),
    CHECK (btrim(provider) <> '' AND btrim(subject) <> '')
);
CREATE INDEX identity_links_user_idx ON identity_links (user_id);

CREATE TABLE organizations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    slug text NOT NULL UNIQUE CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    display_name text NOT NULL CHECK (btrim(display_name) <> ''),
    logo_url text,
    state text NOT NULL DEFAULT 'pending' CHECK (state IN ('pending', 'active', 'suspended'))
);

CREATE TABLE organization_roles (
    organization_id uuid NOT NULL REFERENCES organizations,
    role_key text NOT NULL CHECK (role_key IN ('owner', 'operations', 'finance', 'technician')),
    PRIMARY KEY (organization_id, role_key)
);

CREATE TABLE memberships (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL,
    user_id uuid NOT NULL REFERENCES users,
    role_key text NOT NULL,
    state text NOT NULL DEFAULT 'pending' CHECK (state IN ('pending', 'active', 'revoked')),
    updated_at timestamptz NOT NULL DEFAULT now(),
    FOREIGN KEY (organization_id, role_key) REFERENCES organization_roles,
    UNIQUE (organization_id, user_id, role_key),
    UNIQUE (organization_id, id),
    UNIQUE (organization_id, id, role_key)
);
CREATE INDEX memberships_user_active_idx ON memberships (user_id, organization_id) WHERE state = 'active';
