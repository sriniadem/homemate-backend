-- Approved schema decisions (2026-12-08):
--  1. Task priority CRITICAL retained (no schema change; PRD aligned).
--  2. Inspection analyses gain a VALIDATING state (schema + citation validation step).
--     Generic job retries stay QUEUED with attempts > 0 and a future next_attempt_at (no RETRY status).
--  3. Home systems are managed (create/edit/archive) under FR-04: add retired_at, mirroring appliances.
--  4. Storage quota reuses usage_counters with usage_type 'STORAGE_BYTES' on a fixed, non-resetting period.

ALTER TABLE inspection_analyses DROP CONSTRAINT inspection_analyses_status_check;
ALTER TABLE inspection_analyses ADD CONSTRAINT inspection_analyses_status_check
    CHECK (status IN ('QUEUED','PROCESSING','VALIDATING','COMPLETED','FAILED','CANCELLED'));

ALTER TABLE home_systems ADD COLUMN retired_at timestamptz;
CREATE INDEX ix_home_systems_property_active ON home_systems (property_id, category) WHERE retired_at IS NULL;

ALTER TABLE usage_counters ADD CONSTRAINT usage_counters_storage_period_check
    CHECK (usage_type <> 'STORAGE_BYTES'
        OR (period_start = DATE '1970-01-01' AND period_end = DATE '9999-12-31'));
