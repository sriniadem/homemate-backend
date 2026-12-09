-- Plans, entitlements, RevenueCat-backed subscriptions, webhook events, and atomic usage quotas.
-- Quota reservation: lock counter row, check used+reserved+amount <= entitlement,
-- insert unique reservation, increment reserved; commit/release under the same lock.

CREATE TABLE plans (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    code text NOT NULL UNIQUE,
    name text NOT NULL,
    active boolean NOT NULL DEFAULT true
);

CREATE TABLE plan_entitlements (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    plan_id uuid NOT NULL REFERENCES plans(id),
    feature text NOT NULL,
    enabled boolean NOT NULL DEFAULT true,
    limit_value bigint CHECK (limit_value >= 0),
    UNIQUE (plan_id, feature)
);

CREATE TABLE subscriptions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    user_id uuid NOT NULL UNIQUE REFERENCES users(id),
    plan_id uuid NOT NULL REFERENCES plans(id),
    provider_customer_id text UNIQUE,
    status text NOT NULL,
    expires_at timestamptz,
    provider_updated_at timestamptz,
    CHECK (status IN ('FREE','ACTIVE','GRACE','EXPIRED','REVOKED'))
);

CREATE TABLE subscription_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    provider_event_id text NOT NULL UNIQUE,
    user_id uuid REFERENCES users(id),
    event_type text NOT NULL,
    occurred_at timestamptz NOT NULL,
    processed_at timestamptz,
    payload jsonb NOT NULL
);

CREATE TABLE usage_counters (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    user_id uuid NOT NULL REFERENCES users(id),
    usage_type text NOT NULL,
    period_start date NOT NULL,
    period_end date NOT NULL,
    used bigint NOT NULL DEFAULT 0 CHECK (used >= 0),
    reserved bigint NOT NULL DEFAULT 0 CHECK (reserved >= 0),
    UNIQUE (user_id, usage_type, period_start),
    CHECK (period_end > period_start)
);

CREATE TABLE usage_reservations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    counter_id uuid NOT NULL REFERENCES usage_counters(id),
    request_key text NOT NULL,
    amount bigint NOT NULL CHECK (amount > 0),
    status text NOT NULL DEFAULT 'RESERVED',
    expires_at timestamptz NOT NULL,
    UNIQUE (counter_id, request_key),
    CHECK (status IN ('RESERVED','COMMITTED','RELEASED'))
);

CREATE INDEX ix_plan_entitlements_plan ON plan_entitlements (plan_id);
CREATE INDEX ix_subscriptions_plan ON subscriptions (plan_id);
CREATE INDEX ix_subscription_events_unprocessed ON subscription_events (occurred_at) WHERE processed_at IS NULL;
CREATE INDEX ix_subscription_events_user ON subscription_events (user_id) WHERE user_id IS NOT NULL;
CREATE INDEX ix_usage_reservations_open_expiry ON usage_reservations (expires_at) WHERE status = 'RESERVED';
