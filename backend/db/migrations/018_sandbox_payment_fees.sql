CREATE TABLE payment_fee_policies (
    id text PRIMARY KEY,
    provider text NOT NULL,
    environment text NOT NULL CHECK (environment IN ('sandbox','live')),
    currency varchar(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    rate_basis_points integer NOT NULL CHECK (rate_basis_points BETWEEN 0 AND 10000),
    effective_at timestamptz NOT NULL,
    UNIQUE (provider,environment,currency,effective_at)
);

INSERT INTO payment_fee_policies (id,provider,environment,currency,rate_basis_points,effective_at)
VALUES ('moyasar-sandbox-2026-12-03','moyasar','sandbox','SAR',1000,'2026-12-03 00:00:00+03');

CREATE TABLE payment_fee_terms (
    payment_id uuid PRIMARY KEY REFERENCES payment_references,
    policy_id text NOT NULL REFERENCES payment_fee_policies,
    provider text NOT NULL,
    environment text NOT NULL CHECK (environment IN ('sandbox','live')),
    currency varchar(3) NOT NULL CHECK (currency ~ '^[A-Z]{3}$'),
    amount_minor bigint NOT NULL CHECK (amount_minor > 0),
    rate_basis_points integer NOT NULL CHECK (rate_basis_points BETWEEN 0 AND 10000)
);

CREATE TABLE payment_fee_results (
    payment_id uuid PRIMARY KEY REFERENCES payment_fee_terms,
    platform_fee_minor bigint NOT NULL CHECK (platform_fee_minor >= 0),
    recipient_net_minor bigint NOT NULL CHECK (recipient_net_minor >= 0)
);

CREATE FUNCTION snapshot_payment_fee() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.organization_id IS NOT NULL AND NEW.engagement_id IS NOT NULL THEN
        INSERT INTO payment_fee_terms (payment_id,policy_id,provider,environment,currency,amount_minor,rate_basis_points)
        SELECT NEW.id,p.id,p.provider,p.environment,p.currency,NEW.amount_minor,p.rate_basis_points
        FROM payment_fee_policies p
        WHERE p.provider=NEW.provider AND p.environment=NEW.environment AND p.currency=NEW.currency
            AND p.effective_at<=statement_timestamp()
        ORDER BY p.effective_at DESC LIMIT 1;
    END IF;
    RETURN NEW;
END;
$$;
CREATE TRIGGER payment_fee_snapshot AFTER INSERT ON payment_references
    FOR EACH ROW EXECUTE FUNCTION snapshot_payment_fee();

CREATE FUNCTION calculate_confirmed_payment_fee() RETURNS trigger LANGUAGE plpgsql AS $$
DECLARE
    terms payment_fee_terms%ROWTYPE;
    fee bigint;
BEGIN
    SELECT * INTO terms FROM payment_fee_terms WHERE payment_id=NEW.payment_id;
    IF NOT FOUND THEN
        RETURN NEW;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM payment_references p
        WHERE p.id=NEW.payment_id AND p.amount_minor=terms.amount_minor AND p.currency=terms.currency
            AND p.provider=terms.provider AND p.environment=terms.environment
    ) THEN
        RAISE EXCEPTION 'Confirmed payment differs from fee terms' USING ERRCODE='23514';
    END IF;
    fee := round(terms.amount_minor::numeric * terms.rate_basis_points / 10000)::bigint;
    INSERT INTO payment_fee_results (payment_id,platform_fee_minor,recipient_net_minor)
    VALUES (NEW.payment_id,fee,terms.amount_minor-fee);
    RETURN NEW;
END;
$$;
CREATE TRIGGER payment_confirmation_fee AFTER INSERT ON payment_confirmations
    FOR EACH ROW EXECUTE FUNCTION calculate_confirmed_payment_fee();
