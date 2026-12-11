-- API slice 4 (FR-07): rules for AI inspection analyses and findings.
-- * At most one active or completed analysis per document version (FAILED/CANCELLED may be repeated).
-- * Bounded retry attempts and a count of findings dropped by citation validation.
-- * Closed error-code and finding-category lists; error_code present exactly when FAILED.
-- * A finding seeds at most one task chain (recurrences reference the first task via previous_task_id).

ALTER TABLE inspection_analyses
    ADD COLUMN attempt integer NOT NULL DEFAULT 1,
    ADD COLUMN findings_discarded integer NOT NULL DEFAULT 0,
    ADD CONSTRAINT inspection_analyses_attempt_check CHECK (attempt BETWEEN 1 AND 3),
    ADD CONSTRAINT inspection_analyses_findings_discarded_check CHECK (findings_discarded >= 0),
    ADD CONSTRAINT inspection_analyses_error_code_check CHECK (error_code IN (
        'DOCUMENT_UNREADABLE', 'NOT_AN_INSPECTION_REPORT', 'TOO_MANY_PAGES',
        'AI_PROVIDER_UNAVAILABLE', 'TIMEOUT', 'INTERNAL')),
    ADD CONSTRAINT inspection_analyses_failed_error_check CHECK ((status = 'FAILED') = (error_code IS NOT NULL)),
    ADD CONSTRAINT inspection_analyses_completed_at_check CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL));

CREATE UNIQUE INDEX ux_inspection_analyses_live_version
    ON inspection_analyses (document_version_id)
    WHERE status NOT IN ('FAILED', 'CANCELLED');

ALTER TABLE inspection_findings
    ADD CONSTRAINT inspection_findings_category_check CHECK (category IN (
        'STRUCTURAL', 'ROOF', 'EXTERIOR', 'PLUMBING', 'ELECTRICAL', 'HVAC', 'APPLIANCES', 'INTERIOR',
        'INSULATION_VENTILATION', 'FIRE_SAFETY', 'GAS', 'WATER_INTRUSION_MOLD', 'PESTS',
        'GROUNDS_DRAINAGE', 'OTHER'));

CREATE UNIQUE INDEX ux_maintenance_tasks_finding_seed
    ON maintenance_tasks (finding_id)
    WHERE finding_id IS NOT NULL AND previous_task_id IS NULL;
