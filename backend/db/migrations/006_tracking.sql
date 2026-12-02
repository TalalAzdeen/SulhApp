CREATE TABLE tracking_sessions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    organization_id uuid NOT NULL,
    assignment_id uuid NOT NULL,
    started_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL CHECK (expires_at > started_at),
    ended_at timestamptz CHECK (ended_at >= started_at),
    FOREIGN KEY (organization_id, assignment_id) REFERENCES technician_assignments (organization_id, id)
);
CREATE UNIQUE INDEX tracking_one_open_idx ON tracking_sessions (assignment_id) WHERE ended_at IS NULL;
CREATE INDEX tracking_expiry_idx ON tracking_sessions (expires_at);

CREATE TABLE latest_locations (
    session_id uuid PRIMARY KEY REFERENCES tracking_sessions ON DELETE CASCADE,
    sequence bigint NOT NULL CHECK (sequence >= 0),
    captured_at timestamptz NOT NULL,
    latitude double precision NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude double precision NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    accuracy_meters double precision NOT NULL CHECK (accuracy_meters >= 0 AND accuracy_meters < 'Infinity'),
    received_at timestamptz NOT NULL DEFAULT now()
);

CREATE FUNCTION save_latest_location(
    target_session uuid, point_sequence bigint, point_captured_at timestamptz,
    point_latitude double precision, point_longitude double precision, point_accuracy double precision
) RETURNS boolean LANGUAGE plpgsql AS $$
BEGIN
    PERFORM 1
    FROM tracking_sessions s
    JOIN technician_assignments a ON a.id = s.assignment_id
    JOIN visits v ON v.id = a.visit_id
    JOIN provider_engagements e ON e.id = v.engagement_id
    WHERE s.id = target_session AND s.ended_at IS NULL AND s.expires_at > statement_timestamp()
      AND a.ended_at IS NULL AND e.ended_at IS NULL
      AND point_captured_at >= s.started_at AND point_captured_at <= statement_timestamp()
    FOR UPDATE OF e, a, s;
    IF NOT FOUND THEN
        RETURN false;
    END IF;
    INSERT INTO latest_locations (session_id, sequence, captured_at, latitude, longitude, accuracy_meters)
    VALUES (target_session, point_sequence, point_captured_at, point_latitude, point_longitude, point_accuracy)
    ON CONFLICT (session_id) DO UPDATE
    SET sequence = EXCLUDED.sequence, captured_at = EXCLUDED.captured_at,
        latitude = EXCLUDED.latitude, longitude = EXCLUDED.longitude,
        accuracy_meters = EXCLUDED.accuracy_meters, received_at = now()
    WHERE EXCLUDED.sequence > latest_locations.sequence
      AND EXCLUDED.captured_at >= latest_locations.captured_at;
    RETURN FOUND;
END;
$$;
