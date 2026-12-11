-- API slice 3 (FR-06 document vault): an upload always targets an existing document, carries the checksum the
-- server verifies, records why a file was rejected, and can be cancelled while pending.
-- No production data exists; document_id and expected_sha256 are added as NOT NULL.

ALTER TABLE document_uploads ADD COLUMN document_id uuid NOT NULL;
ALTER TABLE document_uploads ADD CONSTRAINT document_uploads_document_fk
    FOREIGN KEY (property_id, document_id) REFERENCES documents(property_id, id);

ALTER TABLE document_uploads ADD COLUMN expected_sha256 char(64) NOT NULL
    CHECK (expected_sha256 ~ '^[0-9a-f]{64}$');

ALTER TABLE document_uploads DROP CONSTRAINT document_uploads_status_check;
ALTER TABLE document_uploads ADD CONSTRAINT document_uploads_status_check
    CHECK (status IN ('PENDING','UPLOADED','SCANNING','CLEAN','REJECTED','EXPIRED','CANCELLED'));

ALTER TABLE document_uploads ADD COLUMN rejection_reason text
    CHECK (rejection_reason IN ('MALWARE_DETECTED','TYPE_MISMATCH','SIZE_MISMATCH','CHECKSUM_MISMATCH','UNREADABLE_FILE','SCAN_FAILED'));
ALTER TABLE document_uploads ADD CONSTRAINT document_uploads_rejection_check
    CHECK ((status = 'REJECTED') = (rejection_reason IS NOT NULL));

CREATE INDEX ix_document_uploads_document ON document_uploads (property_id, document_id, created_at DESC);
