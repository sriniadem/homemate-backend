-- Durable async processing: leased jobs, transactional outbox (at-least-once publish),
-- and consumer-side deduplication.

CREATE TABLE processing_jobs (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid REFERENCES properties(id),
    job_type text NOT NULL,
    dedup_key text NOT NULL UNIQUE,
    status text NOT NULL DEFAULT 'QUEUED',
    payload jsonb NOT NULL,
    attempts integer NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    lease_until timestamptz,
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    error_code text,
    CHECK (status IN ('QUEUED','PROCESSING','COMPLETED','FAILED','CANCELLED'))
);

CREATE TABLE outbox_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    event_type text NOT NULL,
    aggregate_id uuid NOT NULL,
    payload jsonb NOT NULL,
    published_at timestamptz,
    next_attempt_at timestamptz NOT NULL DEFAULT now(),
    attempts integer NOT NULL DEFAULT 0
);

CREATE TABLE processed_events (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    consumer text NOT NULL,
    event_id uuid NOT NULL,
    UNIQUE (consumer, event_id)
);

-- Worker polling and stale-lease recovery.
CREATE INDEX ix_processing_jobs_runnable ON processing_jobs (next_attempt_at) WHERE status = 'QUEUED';
CREATE INDEX ix_processing_jobs_leased ON processing_jobs (lease_until) WHERE status = 'PROCESSING';
CREATE INDEX ix_processing_jobs_property ON processing_jobs (property_id) WHERE property_id IS NOT NULL;
-- Outbox publisher polling.
CREATE INDEX ix_outbox_events_unpublished ON outbox_events (next_attempt_at) WHERE published_at IS NULL;
