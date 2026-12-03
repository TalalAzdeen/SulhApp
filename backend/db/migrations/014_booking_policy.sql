CREATE TABLE organization_booking_settings (
    organization_id uuid PRIMARY KEY REFERENCES organizations,
    timezone text NOT NULL,
    capacity integer NOT NULL CHECK (capacity BETWEEN 1 AND 1000)
);

CREATE TABLE organization_working_hours (
    organization_id uuid NOT NULL REFERENCES organization_booking_settings,
    weekday integer NOT NULL CHECK (weekday BETWEEN 1 AND 7),
    opens_minute integer NOT NULL CHECK (opens_minute BETWEEN 0 AND 1439),
    closes_minute integer NOT NULL CHECK (closes_minute BETWEEN 1 AND 1440 AND closes_minute > opens_minute),
    PRIMARY KEY (organization_id, weekday, opens_minute)
);

ALTER TABLE visits ADD COLUMN scheduled_until timestamptz;
ALTER TABLE visits ADD COLUMN booking_timezone text;
ALTER TABLE visits ADD CHECK (
    scheduled_until IS NULL OR (scheduled_at IS NOT NULL AND scheduled_until > scheduled_at)
);

UPDATE visits v
SET scheduled_until=v.scheduled_at + s.duration_minutes * interval '1 minute'
FROM provider_engagements e JOIN organization_services s ON (s.organization_id,s.id)=(e.organization_id,e.service_id)
WHERE v.engagement_id=e.id AND v.scheduled_at IS NOT NULL;

CREATE INDEX visits_organization_schedule_idx ON visits (organization_id, scheduled_at)
    WHERE scheduled_until IS NOT NULL;

CREATE FUNCTION booking_time_available(target uuid, requested_start timestamptz, requested_end timestamptz)
RETURNS boolean LANGUAGE sql STABLE AS $$
    WITH policy AS (
        SELECT timezone,capacity,(requested_start AT TIME ZONE timezone)::date AS local_day
        FROM organization_booking_settings WHERE organization_id=target
    )
    SELECT coalesce((
        SELECT EXISTS (
            SELECT 1 FROM organization_working_hours hours
            WHERE hours.organization_id=target
              AND hours.weekday=extract(isodow FROM policy.local_day)
              AND requested_start >=
                  ((policy.local_day + make_interval(mins=>hours.opens_minute)) AT TIME ZONE policy.timezone)
              AND requested_end <=
                  ((policy.local_day + make_interval(mins=>hours.closes_minute)) AT TIME ZONE policy.timezone)
        ) AND policy.capacity > (
            WITH occupied AS (
                SELECT greatest(requested_start,v.scheduled_at) AS starts_at,
                       least(requested_end,v.scheduled_until) AS ends_at
                FROM visits v
                JOIN provider_engagements e ON e.id=v.engagement_id
                JOIN service_orders o ON o.id=v.order_id
                WHERE v.organization_id=target AND e.ended_at IS NULL
                    AND o.state NOT IN ('cancelled','completed')
                    AND v.scheduled_at<requested_end AND v.scheduled_until>requested_start
            ), changes AS (
                SELECT starts_at AS moment,1 AS change FROM occupied
                UNION ALL
                SELECT ends_at AS moment,-1 AS change FROM occupied
            ), concurrent AS (
                SELECT sum(sum(change)) OVER (ORDER BY moment) AS count FROM changes GROUP BY moment
            )
            SELECT coalesce(max(count),0) FROM concurrent
        ) FROM policy
    ), true);
$$;
