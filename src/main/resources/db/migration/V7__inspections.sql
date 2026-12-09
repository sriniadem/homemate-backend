-- AI inspection analyses and homeowner-reviewed findings. Findings keep provenance
-- (source page/excerpt) and must be reviewed before tasks are created from them.

CREATE TABLE inspection_analyses (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    document_version_id uuid NOT NULL,
    requested_by uuid NOT NULL REFERENCES users(id),
    status text NOT NULL DEFAULT 'QUEUED',
    model text,
    prompt_version text,
    error_code text,
    completed_at timestamptz,
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, document_version_id) REFERENCES document_versions(property_id, id),
    CHECK (status IN ('QUEUED','PROCESSING','COMPLETED','FAILED','CANCELLED'))
);

CREATE TABLE inspection_findings (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    analysis_id uuid NOT NULL,
    title text NOT NULL,
    description text NOT NULL,
    category text NOT NULL,
    severity text NOT NULL,
    source_page integer CHECK (source_page > 0),
    source_excerpt text,
    recommendation text,
    review_status text NOT NULL DEFAULT 'PENDING',
    reviewed_by uuid REFERENCES users(id),
    reviewed_at timestamptz,
    confirmed_data jsonb,
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, analysis_id) REFERENCES inspection_analyses(property_id, id),
    CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL','UNKNOWN')),
    CHECK (review_status IN ('PENDING','ACCEPTED','REJECTED')),
    CHECK ((review_status = 'PENDING' AND reviewed_at IS NULL AND reviewed_by IS NULL)
        OR (review_status <> 'PENDING' AND reviewed_at IS NOT NULL AND reviewed_by IS NOT NULL))
);

CREATE INDEX ix_inspection_analyses_property ON inspection_analyses (property_id, created_at DESC);
CREATE INDEX ix_inspection_analyses_version ON inspection_analyses (property_id, document_version_id);
CREATE INDEX ix_inspection_findings_analysis ON inspection_findings (property_id, analysis_id, severity);
