-- ADR-018: application-level field encryption for personal data.
-- users.email (plaintext) is replaced by users.email_encrypted: an AWS Encryption SDK message produced
-- only by the central FieldEncryptionService, with encryption context {table, column, id}.
-- No production data exists yet, so the plaintext column is dropped rather than migrated.

ALTER TABLE users DROP COLUMN email;
ALTER TABLE users ADD COLUMN email_encrypted bytea
    CHECK (octet_length(email_encrypted) BETWEEN 1 AND 4096);

COMMENT ON COLUMN users.email_encrypted IS
    'Encrypted email (AWS Encryption SDK message). Encrypt/decrypt only via FieldEncryptionService; never log or index.';
