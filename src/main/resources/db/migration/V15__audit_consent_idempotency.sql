-- Audit trail, consent records (policy versions), and API idempotency keys.

CREATE TABLE audit_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    actor_id uuid REFERENCES users(id) ON DELETE SET NULL,
    property_id uuid REFERENCES properties(id) ON DELETE SET NULL,
    action text NOT NULL,
    resource_type text NOT NULL,
    resource_id uuid,
    trace_id text,
    metadata jsonb NOT NULL DEFAULT '{}'
);

CREATE TABLE consent_records (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    user_id uuid NOT NULL REFERENCES users(id),
    purpose text NOT NULL,
    policy_version text NOT NULL,
    granted boolean NOT NULL,
    recorded_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE idempotency_keys (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    user_id uuid NOT NULL REFERENCES users(id),
    operation text NOT NULL,
    request_key text NOT NULL,
    request_hash text NOT NULL,
    response_status integer,
    response_body jsonb,
    expires_at timestamptz NOT NULL,
    UNIQUE (user_id, operation, request_key)
);

CREATE INDEX ix_audit_events_property_time ON audit_events (property_id, created_at DESC);
CREATE INDEX ix_audit_events_actor_time ON audit_events (actor_id, created_at DESC);
CREATE INDEX ix_consent_records_user_purpose ON consent_records (user_id, purpose, recorded_at DESC);
CREATE INDEX ix_idempotency_keys_expiry ON idempotency_keys (expires_at);
