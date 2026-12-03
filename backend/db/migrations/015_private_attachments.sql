ALTER TABLE attachments ADD COLUMN phase text
    CHECK (phase IS NULL OR (purpose='visit_evidence' AND phase IN ('before','after')));
CREATE INDEX attachments_engagement_idx ON attachments (engagement_id,id)
    WHERE engagement_id IS NOT NULL;
CREATE INDEX attachments_verification_owner_idx ON attachments (owner_id,id)
    WHERE purpose='verification';

CREATE TABLE attachment_payloads (
    attachment_id uuid PRIMARY KEY REFERENCES attachments ON DELETE CASCADE,
    media_type text NOT NULL CHECK (media_type IN ('image/jpeg','image/png')),
    content bytea NOT NULL CHECK (octet_length(content) BETWEEN 1 AND 1048576)
);

CREATE TABLE attachment_download_grants (
    attachment_id uuid NOT NULL REFERENCES attachment_payloads ON DELETE CASCADE,
    session_hash bytea NOT NULL REFERENCES app_sessions ON DELETE CASCADE,
    token_hash bytea NOT NULL UNIQUE CHECK (octet_length(token_hash)=32),
    expires_at timestamptz NOT NULL,
    PRIMARY KEY (attachment_id,session_hash)
);
