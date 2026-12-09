-- Document vault: signed upload requests (quarantine), logical documents, immutable versions.
-- expected_bytes upper bound = 50 MB (proposed PRD maximum).

CREATE TABLE document_uploads (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    requested_by uuid NOT NULL REFERENCES users(id),
    object_key text NOT NULL UNIQUE,
    expected_bytes bigint NOT NULL CHECK (expected_bytes BETWEEN 1 AND 52428800),
    content_type text NOT NULL,
    expires_at timestamptz NOT NULL,
    status text NOT NULL DEFAULT 'PENDING',
    UNIQUE (property_id, id),
    CHECK (status IN ('PENDING','UPLOADED','SCANNING','CLEAN','REJECTED','EXPIRED'))
);

CREATE TABLE documents (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    title text NOT NULL,
    category text NOT NULL,
    created_by uuid NOT NULL REFERENCES users(id),
    deleted_at timestamptz,
    UNIQUE (property_id, id),
    CHECK (category IN ('INSPECTION','WARRANTY','RECEIPT','INSURANCE','CLOSING','PERMIT','REPAIR','MANUAL','OTHER'))
);

CREATE TABLE document_versions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    document_id uuid NOT NULL,
    upload_id uuid NOT NULL UNIQUE,
    revision integer NOT NULL CHECK (revision > 0),
    object_key text NOT NULL UNIQUE,
    sha256 char(64) NOT NULL CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    byte_size bigint NOT NULL CHECK (byte_size > 0),
    content_type text NOT NULL,
    page_count integer CHECK (page_count > 0),
    UNIQUE (property_id, id),
    UNIQUE (document_id, revision),
    FOREIGN KEY (property_id, document_id) REFERENCES documents(property_id, id),
    FOREIGN KEY (property_id, upload_id) REFERENCES document_uploads(property_id, id)
);

CREATE INDEX ix_document_uploads_status_expiry ON document_uploads (status, expires_at);
CREATE INDEX ix_documents_property_category ON documents (property_id, category) WHERE deleted_at IS NULL;
