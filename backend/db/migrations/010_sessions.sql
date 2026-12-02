CREATE TABLE app_sessions (
    token_hash bytea PRIMARY KEY CHECK (octet_length(token_hash) = 32),
    user_id uuid NOT NULL REFERENCES users,
    issuer text NOT NULL,
    provider_token_id text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL CHECK (expires_at > created_at),
    revoked_at timestamptz,
    UNIQUE (issuer, provider_token_id)
);
CREATE INDEX app_sessions_user_active_idx ON app_sessions (user_id, expires_at) WHERE revoked_at IS NULL;
