-- Keep tracking cleanup bounded. Ending or expiring a session also removes its
-- final point from the live store without deleting session metadata.
CREATE FUNCTION purge_latest_locations(cutoff timestamptz, batch_size integer DEFAULT 500)
RETURNS bigint LANGUAGE plpgsql AS $$
DECLARE
    deleted bigint;
BEGIN
    IF cutoff IS NULL OR batch_size IS NULL OR batch_size NOT BETWEEN 1 AND 10000 THEN
        RAISE EXCEPTION 'Invalid retention parameters' USING ERRCODE = '22023';
    END IF;
    WITH expired AS (
        SELECT s.id FROM tracking_sessions s
        JOIN latest_locations l ON l.session_id = s.id
        WHERE s.expires_at <= cutoff OR s.ended_at <= cutoff
        ORDER BY s.expires_at, s.id
        LIMIT batch_size FOR UPDATE OF s SKIP LOCKED
    )
    DELETE FROM latest_locations l USING expired
    WHERE l.session_id = expired.id;
    GET DIAGNOSTICS deleted = ROW_COUNT;
    RETURN deleted;
END;
$$;
