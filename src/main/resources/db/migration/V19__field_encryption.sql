-- ADR-018 (revised 2026-12-11): field-level encryption of all sensitive data with per-user and
-- per-property data keys (envelope encryption). Ciphertext is produced only by FieldEncryptionService:
--   0x01 (format version) | data_keys.id (16 bytes) | nonce (12 bytes) | AES-256-GCM ciphertext || tag (16 bytes)
-- with AAD binding the value to table, column and row id.
-- No production data exists. Plaintext columns are dropped and ciphertext columns added, so this migration
-- requires empty data tables and refuses to run otherwise (local development databases only).

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM users)
       OR EXISTS (SELECT 1 FROM properties)
       OR EXISTS (SELECT 1 FROM subscription_events) THEN
        RAISE EXCEPTION 'V19 converts personal-data columns to ciphertext and requires empty data tables. '
            'Only local development databases should contain data at this point: reset with "docker compose down -v".';
    END IF;
END $$;

-- Every encrypted column uses this domain: rejects values that are not in the ciphertext format
-- (guards against plaintext written by mistake). NULL is allowed where the column is optional.
CREATE DOMAIN encrypted_value AS bytea
    CHECK (octet_length(VALUE) BETWEEN 45 AND 1048576 AND get_byte(VALUE, 0) = 1);

-- Wrapped data keys. One ACTIVE key per scope; RETIRED keys only decrypt; DESTROYED keys are shredded.
CREATE TABLE data_keys (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    scope_type text NOT NULL,
    user_id uuid REFERENCES users(id),
    property_id uuid REFERENCES properties(id),
    key_version integer NOT NULL CHECK (key_version > 0),
    kek_id text NOT NULL,
    encrypted_key bytea CHECK (octet_length(encrypted_key) BETWEEN 1 AND 4096),
    status text NOT NULL DEFAULT 'ACTIVE',
    destroyed_at timestamptz,
    CHECK (scope_type IN ('USER','PROPERTY')),
    CHECK ((scope_type = 'USER' AND user_id IS NOT NULL AND property_id IS NULL)
        OR (scope_type = 'PROPERTY' AND property_id IS NOT NULL AND user_id IS NULL)),
    CHECK (status IN ('ACTIVE','RETIRED','DESTROYED')),
    CHECK ((status = 'DESTROYED') = (destroyed_at IS NOT NULL)),
    CHECK ((status = 'DESTROYED') = (encrypted_key IS NULL))
);
CREATE UNIQUE INDEX ux_data_keys_user_active ON data_keys (user_id) WHERE status = 'ACTIVE' AND scope_type = 'USER';
CREATE UNIQUE INDEX ux_data_keys_property_active ON data_keys (property_id) WHERE status = 'ACTIVE' AND scope_type = 'PROPERTY';
CREATE UNIQUE INDEX ux_data_keys_user_version ON data_keys (user_id, key_version) WHERE scope_type = 'USER';
CREATE UNIQUE INDEX ux_data_keys_property_version ON data_keys (property_id, key_version) WHERE scope_type = 'PROPERTY';

-- USER-scoped values ---------------------------------------------------------------------------
ALTER TABLE users ALTER COLUMN email_encrypted TYPE encrypted_value USING email_encrypted::encrypted_value;
ALTER TABLE users DROP COLUMN display_name;
ALTER TABLE users ADD COLUMN display_name_encrypted encrypted_value;

ALTER TABLE devices DROP COLUMN push_token;
ALTER TABLE devices ADD COLUMN push_token_encrypted encrypted_value NOT NULL;
-- Blind index: HMAC-SHA-256 of the token with a separate KMS HMAC key; enables uniqueness and lookup.
ALTER TABLE devices ADD COLUMN push_token_hmac bytea NOT NULL UNIQUE CHECK (octet_length(push_token_hmac) = 32);

ALTER TABLE notifications DROP COLUMN body;
ALTER TABLE notifications ADD COLUMN body_encrypted encrypted_value NOT NULL;

ALTER TABLE subscription_events DROP COLUMN payload;
ALTER TABLE subscription_events ADD COLUMN payload_encrypted encrypted_value NOT NULL;

ALTER TABLE idempotency_keys DROP COLUMN response_body;
ALTER TABLE idempotency_keys ADD COLUMN response_body_encrypted encrypted_value;

-- PROPERTY-scoped values -----------------------------------------------------------------------
ALTER TABLE properties DROP COLUMN name;
ALTER TABLE properties DROP COLUMN address_line1;
ALTER TABLE properties DROP COLUMN address_line2;
ALTER TABLE properties DROP COLUMN postal_code;
ALTER TABLE properties DROP COLUMN purchase_price;
ALTER TABLE properties ADD COLUMN name_encrypted encrypted_value NOT NULL;
ALTER TABLE properties ADD COLUMN address_line1_encrypted encrypted_value;
ALTER TABLE properties ADD COLUMN address_line2_encrypted encrypted_value;
ALTER TABLE properties ADD COLUMN postal_code_encrypted encrypted_value;
ALTER TABLE properties ADD COLUMN purchase_price_encrypted encrypted_value;

ALTER TABLE home_systems DROP COLUMN notes;
ALTER TABLE home_systems ADD COLUMN notes_encrypted encrypted_value;

ALTER TABLE appliances DROP COLUMN serial_number;
ALTER TABLE appliances DROP COLUMN notes;
ALTER TABLE appliances ADD COLUMN serial_number_encrypted encrypted_value;
ALTER TABLE appliances ADD COLUMN notes_encrypted encrypted_value;

ALTER TABLE warranties DROP COLUMN policy_number;
ALTER TABLE warranties ADD COLUMN policy_number_encrypted encrypted_value;

ALTER TABLE documents DROP COLUMN title;
ALTER TABLE documents ADD COLUMN title_encrypted encrypted_value NOT NULL;

ALTER TABLE inspection_findings DROP COLUMN title;
ALTER TABLE inspection_findings DROP COLUMN description;
ALTER TABLE inspection_findings DROP COLUMN source_excerpt;
ALTER TABLE inspection_findings DROP COLUMN recommendation;
ALTER TABLE inspection_findings DROP COLUMN confirmed_data;
ALTER TABLE inspection_findings ADD COLUMN title_encrypted encrypted_value NOT NULL;
ALTER TABLE inspection_findings ADD COLUMN description_encrypted encrypted_value NOT NULL;
ALTER TABLE inspection_findings ADD COLUMN source_excerpt_encrypted encrypted_value;
ALTER TABLE inspection_findings ADD COLUMN recommendation_encrypted encrypted_value;
ALTER TABLE inspection_findings ADD COLUMN confirmed_data_encrypted encrypted_value;

ALTER TABLE maintenance_tasks DROP COLUMN description;
ALTER TABLE maintenance_tasks ADD COLUMN description_encrypted encrypted_value;

ALTER TABLE maintenance_history DROP COLUMN notes;
ALTER TABLE maintenance_history ADD COLUMN notes_encrypted encrypted_value;

ALTER TABLE document_chunks DROP COLUMN chunk_text;
ALTER TABLE document_chunks ADD COLUMN chunk_text_encrypted encrypted_value NOT NULL;

ALTER TABLE ai_conversations DROP COLUMN title;
ALTER TABLE ai_conversations ADD COLUMN title_encrypted encrypted_value;

ALTER TABLE ai_messages DROP COLUMN content;
ALTER TABLE ai_messages DROP COLUMN sources;
ALTER TABLE ai_messages ADD COLUMN content_encrypted encrypted_value NOT NULL;
ALTER TABLE ai_messages ADD COLUMN sources_encrypted encrypted_value NOT NULL;

ALTER TABLE ai_actions DROP COLUMN payload;
ALTER TABLE ai_actions ADD COLUMN payload_encrypted encrypted_value NOT NULL;

ALTER TABLE expenses DROP COLUMN vendor;
ALTER TABLE expenses DROP COLUMN description;
ALTER TABLE expenses ADD COLUMN vendor_encrypted encrypted_value;
ALTER TABLE expenses ADD COLUMN description_encrypted encrypted_value;

COMMENT ON DOMAIN encrypted_value IS
    'FieldEncryptionService ciphertext: 0x01 | data_keys.id | nonce | AES-256-GCM ciphertext+tag. Never index, search or log.';
COMMENT ON TABLE data_keys IS
    'Per-user and per-property data keys wrapped by the KMS key encryption key. Destroying a key shreds the data it protects.';
