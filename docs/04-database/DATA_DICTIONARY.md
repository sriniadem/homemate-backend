# HomeMate physical data dictionary
Generated from the live schema (Flyway). Migrations in `src/main/resources/db/migration/` are authoritative; regenerate this file after each migration.

Columns ending in `_encrypted` use domain `encrypted_value` and hold FieldEncryptionService ciphertext (ADR-018, architecture section 7.1).

## Domain encrypted_value
```sql
CREATE DOMAIN encrypted_value AS bytea CHECK ((((octet_length(VALUE) >= 45) AND (octet_length(VALUE) <= 1048576)) AND (get_byte(VALUE, 0) = 1)));
```

## users
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    issuer text NOT NULL,
    subject text NOT NULL,
    status text NOT NULL DEFAULT 'ACTIVE'::text,
    email_encrypted encrypted_value,
    display_name_encrypted encrypted_value,
    PRIMARY KEY (id),
    UNIQUE (issuer, subject),
    CHECK (((octet_length((email_encrypted)::bytea) >= 1) AND (octet_length((email_encrypted)::bytea) <= 4096))),
    CHECK ((status = ANY (ARRAY['ACTIVE'::text, 'DELETING'::text, 'DISABLED'::text]))),
    CHECK ((version >= 0))
```

## user_preferences
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    user_id uuid NOT NULL,
    locale text NOT NULL DEFAULT 'en-US'::text,
    timezone text NOT NULL DEFAULT 'America/Chicago'::text,
    theme text NOT NULL DEFAULT 'SYSTEM'::text,
    PRIMARY KEY (id),
    UNIQUE (user_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((theme = ANY (ARRAY['SYSTEM'::text, 'LIGHT'::text, 'DARK'::text]))),
    CHECK ((version >= 0))
```

## properties
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_type text NOT NULL,
    city text,
    region text,
    country character(2) NOT NULL DEFAULT 'US'::bpchar,
    timezone text NOT NULL DEFAULT 'America/Chicago'::text,
    year_built smallint,
    square_feet integer,
    purchase_date date,
    currency character(3) NOT NULL DEFAULT 'USD'::bpchar,
    archived_at timestamp with time zone,
    name_encrypted encrypted_value NOT NULL,
    address_line1_encrypted encrypted_value,
    address_line2_encrypted encrypted_value,
    postal_code_encrypted encrypted_value,
    purchase_price_encrypted encrypted_value,
    PRIMARY KEY (id),
    CHECK ((property_type = ANY (ARRAY['SINGLE_FAMILY'::text, 'CONDO'::text, 'TOWNHOUSE'::text, 'MULTIFAMILY'::text, 'OTHER'::text]))),
    CHECK ((square_feet > 0)),
    CHECK ((version >= 0)),
    CHECK (((year_built >= 1600) AND (year_built <= 2200)))
```

## property_members
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    user_id uuid NOT NULL,
    role text NOT NULL DEFAULT 'OWNER'::text,
    revoked_at timestamp with time zone,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    UNIQUE (property_id, user_id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((role = 'OWNER'::text)),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_property_members_user_active ON homemate.property_members USING btree (user_id) WHERE (revoked_at IS NULL);
```

## home_systems
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    name text NOT NULL,
    category text NOT NULL,
    installed_on date,
    retired_at timestamp with time zone,
    notes_encrypted encrypted_value,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_home_systems_property_active ON homemate.home_systems USING btree (property_id, category) WHERE (retired_at IS NULL);
```

## appliances
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    home_system_id uuid,
    name text NOT NULL,
    category text NOT NULL,
    brand text,
    model text,
    purchased_on date,
    installed_on date,
    purchase_price numeric(12,2),
    retired_at timestamp with time zone,
    serial_number_encrypted encrypted_value,
    notes_encrypted encrypted_value,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    CHECK ((purchase_price >= (0)::numeric)),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_appliances_home_system ON homemate.appliances USING btree (property_id, home_system_id) WHERE (home_system_id IS NOT NULL);
CREATE INDEX ix_appliances_property_active ON homemate.appliances USING btree (property_id, category) WHERE (retired_at IS NULL);
```

## document_uploads
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    requested_by uuid NOT NULL,
    object_key text NOT NULL,
    expected_bytes bigint NOT NULL,
    content_type text NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    status text NOT NULL DEFAULT 'PENDING'::text,
    document_id uuid NOT NULL,
    expected_sha256 character(64) NOT NULL,
    rejection_reason text,
    PRIMARY KEY (id),
    UNIQUE (object_key),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, document_id) REFERENCES documents(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (requested_by) REFERENCES users(id),
    CHECK (((expected_bytes >= 1) AND (expected_bytes <= 52428800))),
    CHECK ((expected_sha256 ~ '^[0-9a-f]{64}$'::text)),
    CHECK (((status = 'REJECTED'::text) = (rejection_reason IS NOT NULL))),
    CHECK ((rejection_reason = ANY (ARRAY['MALWARE_DETECTED'::text, 'TYPE_MISMATCH'::text, 'SIZE_MISMATCH'::text, 'CHECKSUM_MISMATCH'::text, 'UNREADABLE_FILE'::text, 'SCAN_FAILED'::text]))),
    CHECK ((status = ANY (ARRAY['PENDING'::text, 'UPLOADED'::text, 'SCANNING'::text, 'CLEAN'::text, 'REJECTED'::text, 'EXPIRED'::text, 'CANCELLED'::text]))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_document_uploads_document ON homemate.document_uploads USING btree (property_id, document_id, created_at DESC);
CREATE INDEX ix_document_uploads_status_expiry ON homemate.document_uploads USING btree (status, expires_at);
```

## documents
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    category text NOT NULL,
    created_by uuid NOT NULL,
    deleted_at timestamp with time zone,
    title_encrypted encrypted_value NOT NULL,
    appliance_id uuid,
    home_system_id uuid,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id),
    FOREIGN KEY (created_by) REFERENCES users(id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    CHECK ((category = ANY (ARRAY['INSPECTION'::text, 'WARRANTY'::text, 'RECEIPT'::text, 'INSURANCE'::text, 'CLOSING'::text, 'PERMIT'::text, 'REPAIR'::text, 'MANUAL'::text, 'OTHER'::text]))),
    CHECK ((num_nonnulls(appliance_id, home_system_id) <= 1)),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_documents_appliance ON homemate.documents USING btree (property_id, appliance_id) WHERE ((appliance_id IS NOT NULL) AND (deleted_at IS NULL));
CREATE INDEX ix_documents_home_system ON homemate.documents USING btree (property_id, home_system_id) WHERE ((home_system_id IS NOT NULL) AND (deleted_at IS NULL));
CREATE INDEX ix_documents_property_category ON homemate.documents USING btree (property_id, category) WHERE (deleted_at IS NULL);
```

## document_versions
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    document_id uuid NOT NULL,
    upload_id uuid NOT NULL,
    revision integer NOT NULL,
    object_key text NOT NULL,
    sha256 character(64) NOT NULL,
    byte_size bigint NOT NULL,
    content_type text NOT NULL,
    page_count integer,
    PRIMARY KEY (id),
    UNIQUE (document_id, revision),
    UNIQUE (object_key),
    UNIQUE (property_id, id),
    UNIQUE (upload_id),
    FOREIGN KEY (property_id, document_id) REFERENCES documents(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (property_id, upload_id) REFERENCES document_uploads(property_id, id),
    CHECK ((byte_size > 0)),
    CHECK ((page_count > 0)),
    CHECK ((revision > 0)),
    CHECK ((sha256 ~ '^[0-9a-f]{64}$'::text)),
    CHECK ((version >= 0))
```

## warranties
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    appliance_id uuid,
    home_system_id uuid,
    document_id uuid,
    provider text NOT NULL,
    starts_on date,
    expires_on date,
    coverage text,
    policy_number_encrypted encrypted_value,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id),
    FOREIGN KEY (property_id, document_id) REFERENCES documents(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    CHECK ((num_nonnulls(appliance_id, home_system_id) = 1)),
    CHECK ((expires_on >= starts_on)),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_warranties_expiry ON homemate.warranties USING btree (expires_on) WHERE (expires_on IS NOT NULL);
CREATE INDEX ix_warranties_property_expiry ON homemate.warranties USING btree (property_id, expires_on);
```

## inspection_analyses
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    document_version_id uuid NOT NULL,
    requested_by uuid NOT NULL,
    status text NOT NULL DEFAULT 'QUEUED'::text,
    model text,
    prompt_version text,
    error_code text,
    completed_at timestamp with time zone,
    attempt integer NOT NULL DEFAULT 1,
    findings_discarded integer NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, document_version_id) REFERENCES document_versions(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (requested_by) REFERENCES users(id),
    CHECK (((attempt >= 1) AND (attempt <= 3))),
    CHECK (((status = 'COMPLETED'::text) = (completed_at IS NOT NULL))),
    CHECK ((error_code = ANY (ARRAY['DOCUMENT_UNREADABLE'::text, 'NOT_AN_INSPECTION_REPORT'::text, 'TOO_MANY_PAGES'::text, 'AI_PROVIDER_UNAVAILABLE'::text, 'TIMEOUT'::text, 'INTERNAL'::text]))),
    CHECK (((status = 'FAILED'::text) = (error_code IS NOT NULL))),
    CHECK ((findings_discarded >= 0)),
    CHECK ((status = ANY (ARRAY['QUEUED'::text, 'PROCESSING'::text, 'VALIDATING'::text, 'COMPLETED'::text, 'FAILED'::text, 'CANCELLED'::text]))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_inspection_analyses_property ON homemate.inspection_analyses USING btree (property_id, created_at DESC);
CREATE INDEX ix_inspection_analyses_version ON homemate.inspection_analyses USING btree (property_id, document_version_id);
CREATE UNIQUE INDEX ux_inspection_analyses_live_version ON homemate.inspection_analyses USING btree (document_version_id) WHERE (status <> ALL (ARRAY['FAILED'::text, 'CANCELLED'::text]));
```

## inspection_findings
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    analysis_id uuid NOT NULL,
    category text NOT NULL,
    severity text NOT NULL,
    source_page integer,
    review_status text NOT NULL DEFAULT 'PENDING'::text,
    reviewed_by uuid,
    reviewed_at timestamp with time zone,
    title_encrypted encrypted_value NOT NULL,
    description_encrypted encrypted_value NOT NULL,
    source_excerpt_encrypted encrypted_value,
    recommendation_encrypted encrypted_value,
    confirmed_data_encrypted encrypted_value,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, analysis_id) REFERENCES inspection_analyses(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (reviewed_by) REFERENCES users(id),
    CHECK ((category = ANY (ARRAY['STRUCTURAL'::text, 'ROOF'::text, 'EXTERIOR'::text, 'PLUMBING'::text, 'ELECTRICAL'::text, 'HVAC'::text, 'APPLIANCES'::text, 'INTERIOR'::text, 'INSULATION_VENTILATION'::text, 'FIRE_SAFETY'::text, 'GAS'::text, 'WATER_INTRUSION_MOLD'::text, 'PESTS'::text, 'GROUNDS_DRAINAGE'::text, 'OTHER'::text]))),
    CHECK ((((review_status = 'PENDING'::text) AND (reviewed_at IS NULL) AND (reviewed_by IS NULL)) OR ((review_status <> 'PENDING'::text) AND (reviewed_at IS NOT NULL) AND (reviewed_by IS NOT NULL)))),
    CHECK ((review_status = ANY (ARRAY['PENDING'::text, 'ACCEPTED'::text, 'REJECTED'::text]))),
    CHECK ((severity = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text, 'CRITICAL'::text, 'UNKNOWN'::text]))),
    CHECK ((source_page > 0)),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_inspection_findings_analysis ON homemate.inspection_findings USING btree (property_id, analysis_id, severity);
```

## maintenance_templates
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    code text NOT NULL,
    title text NOT NULL,
    category text NOT NULL,
    interval_count integer,
    interval_unit text,
    guidance text NOT NULL,
    source_url text,
    active boolean NOT NULL DEFAULT true,
    applies_to text NOT NULL DEFAULT 'PROPERTY'::text,
    item_category text,
    priority text NOT NULL DEFAULT 'MEDIUM'::text,
    PRIMARY KEY (id),
    UNIQUE (code),
    CHECK ((applies_to = ANY (ARRAY['PROPERTY'::text, 'APPLIANCE'::text, 'HOME_SYSTEM'::text]))),
    CHECK (((interval_count IS NULL) = (interval_unit IS NULL))),
    CHECK ((interval_count > 0)),
    CHECK ((interval_unit = ANY (ARRAY['DAY'::text, 'WEEK'::text, 'MONTH'::text, 'YEAR'::text]))),
    CHECK (((applies_to = 'PROPERTY'::text) = (item_category IS NULL))),
    CHECK ((priority = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text, 'CRITICAL'::text]))),
    CHECK ((version >= 0))
```

## maintenance_tasks
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    appliance_id uuid,
    home_system_id uuid,
    finding_id uuid,
    template_id uuid,
    previous_task_id uuid,
    title text NOT NULL,
    due_date date NOT NULL,
    priority text NOT NULL DEFAULT 'MEDIUM'::text,
    status text NOT NULL DEFAULT 'OPEN'::text,
    interval_count integer,
    interval_unit text,
    completed_at timestamp with time zone,
    estimated_cost numeric(12,2),
    description_encrypted encrypted_value,
    recurrence_anchor_date date,
    completed_on date,
    cancelled_at timestamp with time zone,
    PRIMARY KEY (id),
    UNIQUE (previous_task_id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id),
    FOREIGN KEY (property_id, finding_id) REFERENCES inspection_findings(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    FOREIGN KEY (property_id, previous_task_id) REFERENCES maintenance_tasks(property_id, id),
    FOREIGN KEY (template_id) REFERENCES maintenance_templates(id),
    CHECK (((interval_count IS NULL) = (recurrence_anchor_date IS NULL))),
    CHECK (((recurrence_anchor_date IS NULL) OR (recurrence_anchor_date <= due_date))),
    CHECK (((status = 'CANCELLED'::text) = (cancelled_at IS NOT NULL))),
    CHECK (((interval_count IS NULL) = (interval_unit IS NULL))),
    CHECK (((status = 'COMPLETED'::text) = (completed_at IS NOT NULL))),
    CHECK (((status = 'COMPLETED'::text) = (completed_on IS NOT NULL))),
    CHECK ((estimated_cost >= (0)::numeric)),
    CHECK ((interval_count > 0)),
    CHECK ((interval_unit = ANY (ARRAY['DAY'::text, 'WEEK'::text, 'MONTH'::text, 'YEAR'::text]))),
    CHECK ((priority = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text, 'CRITICAL'::text]))),
    CHECK ((num_nonnulls(appliance_id, home_system_id) <= 1)),
    CHECK ((status = ANY (ARRAY['OPEN'::text, 'COMPLETED'::text, 'CANCELLED'::text]))),
    CHECK (((char_length(title) >= 1) AND (char_length(title) <= 200))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_maintenance_tasks_appliance ON homemate.maintenance_tasks USING btree (property_id, appliance_id) WHERE (appliance_id IS NOT NULL);
CREATE INDEX ix_maintenance_tasks_completed ON homemate.maintenance_tasks USING btree (property_id, completed_on DESC) WHERE (status = 'COMPLETED'::text);
CREATE INDEX ix_maintenance_tasks_finding ON homemate.maintenance_tasks USING btree (property_id, finding_id) WHERE (finding_id IS NOT NULL);
CREATE INDEX ix_maintenance_tasks_open_due ON homemate.maintenance_tasks USING btree (due_date) WHERE (status = 'OPEN'::text);
CREATE INDEX ix_maintenance_tasks_property_status_due ON homemate.maintenance_tasks USING btree (property_id, status, due_date);
CREATE INDEX ix_maintenance_tasks_template ON homemate.maintenance_tasks USING btree (property_id, template_id) WHERE ((template_id IS NOT NULL) AND (status <> 'CANCELLED'::text));
CREATE UNIQUE INDEX ux_maintenance_tasks_finding_seed ON homemate.maintenance_tasks USING btree (finding_id) WHERE ((finding_id IS NOT NULL) AND (previous_task_id IS NULL));
```

## maintenance_history
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    task_id uuid NOT NULL,
    actor_id uuid NOT NULL,
    event_type text NOT NULL,
    occurred_at timestamp with time zone NOT NULL DEFAULT now(),
    notes_encrypted encrypted_value,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (actor_id) REFERENCES users(id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (property_id, task_id) REFERENCES maintenance_tasks(property_id, id),
    CHECK ((event_type = ANY (ARRAY['CREATED'::text, 'UPDATED'::text, 'COMPLETED'::text, 'CANCELLED'::text]))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_maintenance_history_task ON homemate.maintenance_history USING btree (property_id, task_id, occurred_at DESC);
```

## document_chunks
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    document_version_id uuid NOT NULL,
    chunk_index integer NOT NULL,
    page_number integer NOT NULL,
    embedding vector(1536) NOT NULL,
    embedding_model text NOT NULL,
    chunk_text_encrypted encrypted_value NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (document_version_id, embedding_model, chunk_index),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, document_version_id) REFERENCES document_versions(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    CHECK ((chunk_index >= 0)),
    CHECK ((page_number > 0)),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_document_chunks_property_model ON homemate.document_chunks USING btree (property_id, embedding_model);
```

## ai_conversations
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    user_id uuid NOT NULL,
    archived_at timestamp with time zone,
    title_encrypted encrypted_value,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_ai_conversations_property_user ON homemate.ai_conversations USING btree (property_id, user_id, updated_at DESC) WHERE (archived_at IS NULL);
```

## ai_messages
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    role text NOT NULL,
    model text,
    input_tokens integer,
    output_tokens integer,
    content_encrypted encrypted_value NOT NULL,
    sources_encrypted encrypted_value NOT NULL,
    status text NOT NULL DEFAULT 'COMPLETED'::text,
    error_code text,
    grounding text,
    safety_notice boolean NOT NULL DEFAULT false,
    client_message_id uuid,
    reply_to_message_id uuid,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, conversation_id) REFERENCES ai_conversations(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (property_id, reply_to_message_id) REFERENCES ai_messages(property_id, id),
    CHECK ((error_code = ANY (ARRAY['AI_PROVIDER_UNAVAILABLE'::text, 'TIMEOUT'::text, 'SPEND_LIMIT_REACHED'::text, 'CONTENT_BLOCKED'::text, 'INTERNAL'::text]))),
    CHECK (((status = 'FAILED'::text) = (error_code IS NOT NULL))),
    CHECK ((grounding = ANY (ARRAY['GROUNDED'::text, 'GENERAL'::text, 'UNCERTAIN'::text]))),
    CHECK ((((role = 'ASSISTANT'::text) AND (status = 'COMPLETED'::text)) = (grounding IS NOT NULL))),
    CHECK ((input_tokens >= 0)),
    CHECK ((output_tokens >= 0)),
    CHECK ((role = ANY (ARRAY['USER'::text, 'ASSISTANT'::text]))),
    CHECK ((((role = 'USER'::text) AND (status = 'COMPLETED'::text) AND (client_message_id IS NOT NULL) AND (reply_to_message_id IS NULL) AND (NOT safety_notice)) OR ((role = 'ASSISTANT'::text) AND (client_message_id IS NULL) AND (reply_to_message_id IS NOT NULL)))),
    CHECK ((status = ANY (ARRAY['STREAMING'::text, 'COMPLETED'::text, 'FAILED'::text, 'CANCELLED'::text]))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_ai_messages_conversation ON homemate.ai_messages USING btree (property_id, conversation_id, created_at);
CREATE UNIQUE INDEX ux_ai_messages_client_message ON homemate.ai_messages USING btree (conversation_id, client_message_id) WHERE (client_message_id IS NOT NULL);
CREATE UNIQUE INDEX ux_ai_messages_one_streaming ON homemate.ai_messages USING btree (conversation_id) WHERE (status = 'STREAMING'::text);
CREATE UNIQUE INDEX ux_ai_messages_reply_to ON homemate.ai_messages USING btree (reply_to_message_id) WHERE (reply_to_message_id IS NOT NULL);
```

## ai_actions
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    message_id uuid NOT NULL,
    requested_by uuid NOT NULL,
    action_type text NOT NULL,
    status text NOT NULL DEFAULT 'PENDING'::text,
    expires_at timestamp with time zone NOT NULL,
    executed_at timestamp with time zone,
    payload_encrypted encrypted_value NOT NULL,
    task_id uuid,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (property_id, message_id) REFERENCES ai_messages(property_id, id),
    FOREIGN KEY (requested_by) REFERENCES users(id),
    FOREIGN KEY (property_id, task_id) REFERENCES maintenance_tasks(property_id, id),
    CHECK ((action_type = 'CREATE_MAINTENANCE_TASK'::text)),
    CHECK (((status = 'EXECUTED'::text) = (executed_at IS NOT NULL))),
    CHECK (((status = 'EXECUTED'::text) = (task_id IS NOT NULL))),
    CHECK ((status = ANY (ARRAY['PENDING'::text, 'EXECUTED'::text, 'REJECTED'::text, 'EXPIRED'::text]))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_ai_actions_message ON homemate.ai_actions USING btree (property_id, message_id);
CREATE INDEX ix_ai_actions_pending_expiry ON homemate.ai_actions USING btree (expires_at) WHERE (status = 'PENDING'::text);
CREATE UNIQUE INDEX ux_ai_actions_task ON homemate.ai_actions USING btree (task_id) WHERE (task_id IS NOT NULL);
```

## expenses
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    appliance_id uuid,
    task_id uuid,
    document_id uuid,
    amount numeric(12,2) NOT NULL,
    currency character(3) NOT NULL DEFAULT 'USD'::bpchar,
    expense_date date NOT NULL,
    category text NOT NULL,
    payment_method text,
    vendor_encrypted encrypted_value,
    description_encrypted encrypted_value,
    home_system_id uuid,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id),
    FOREIGN KEY (property_id, document_id) REFERENCES documents(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (property_id, task_id) REFERENCES maintenance_tasks(property_id, id),
    CHECK ((amount > (0)::numeric)),
    CHECK ((category = ANY (ARRAY['MAINTENANCE'::text, 'REPAIR'::text, 'UTILITY'::text, 'MORTGAGE'::text, 'INSURANCE'::text, 'TAX'::text, 'IMPROVEMENT'::text, 'OTHER'::text]))),
    CHECK ((currency ~ '^[A-Z]{3}$'::text)),
    CHECK ((expense_date >= '1900-01-01'::date)),
    CHECK ((payment_method = ANY (ARRAY['CASH'::text, 'CHECK'::text, 'CREDIT_CARD'::text, 'DEBIT_CARD'::text, 'BANK_TRANSFER'::text, 'OTHER'::text]))),
    CHECK ((num_nonnulls(appliance_id, home_system_id) <= 1)),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_expenses_appliance ON homemate.expenses USING btree (property_id, appliance_id) WHERE (appliance_id IS NOT NULL);
CREATE INDEX ix_expenses_document ON homemate.expenses USING btree (property_id, document_id) WHERE (document_id IS NOT NULL);
CREATE INDEX ix_expenses_home_system ON homemate.expenses USING btree (property_id, home_system_id) WHERE (home_system_id IS NOT NULL);
CREATE INDEX ix_expenses_property_category_date ON homemate.expenses USING btree (property_id, category, expense_date DESC);
CREATE INDEX ix_expenses_property_date ON homemate.expenses USING btree (property_id, expense_date DESC);
CREATE INDEX ix_expenses_task ON homemate.expenses USING btree (property_id, task_id) WHERE (task_id IS NOT NULL);
```

## devices
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    user_id uuid NOT NULL,
    platform text NOT NULL,
    disabled_at timestamp with time zone,
    push_token_encrypted encrypted_value,
    push_token_hmac bytea,
    registered_at timestamp with time zone NOT NULL DEFAULT now(),
    PRIMARY KEY (id),
    UNIQUE (push_token_hmac),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((platform = ANY (ARRAY['IOS'::text, 'ANDROID'::text]))),
    CHECK ((octet_length(push_token_hmac) = 32)),
    CHECK ((((disabled_at IS NULL) = (push_token_encrypted IS NOT NULL)) AND ((disabled_at IS NULL) = (push_token_hmac IS NOT NULL)))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_devices_user_active ON homemate.devices USING btree (user_id, registered_at) WHERE (disabled_at IS NULL);
```

## notification_preferences
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    user_id uuid NOT NULL,
    maintenance_enabled boolean NOT NULL DEFAULT true,
    warranty_enabled boolean NOT NULL DEFAULT true,
    push_enabled boolean NOT NULL DEFAULT true,
    email_enabled boolean NOT NULL DEFAULT false,
    PRIMARY KEY (id),
    UNIQUE (user_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((version >= 0))
```

## notifications
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    user_id uuid NOT NULL,
    property_id uuid,
    kind text NOT NULL,
    title text NOT NULL,
    dedup_key text NOT NULL,
    scheduled_at timestamp with time zone NOT NULL,
    read_at timestamp with time zone,
    status text NOT NULL DEFAULT 'PENDING'::text,
    body_encrypted encrypted_value NOT NULL,
    target_type text,
    target_id uuid,
    sent_at timestamp with time zone,
    PRIMARY KEY (id),
    UNIQUE (dedup_key),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK (((char_length(dedup_key) >= 1) AND (char_length(dedup_key) <= 200))),
    CHECK ((kind = ANY (ARRAY['MAINTENANCE_DUE_SOON'::text, 'MAINTENANCE_OVERDUE'::text, 'WARRANTY_EXPIRING'::text, 'INSPECTION_READY'::text, 'INSPECTION_FAILED'::text, 'DOCUMENT_REJECTED'::text]))),
    CHECK (((read_at IS NULL) OR (sent_at IS NOT NULL))),
    CHECK (((status = ANY (ARRAY['SENT'::text, 'FAILED'::text])) = (sent_at IS NOT NULL))),
    CHECK ((status = ANY (ARRAY['PENDING'::text, 'SENT'::text, 'FAILED'::text, 'CANCELLED'::text]))),
    CHECK (((target_type IS NULL) = (target_id IS NULL))),
    CHECK ((target_type = ANY (ARRAY['MAINTENANCE_TASK'::text, 'WARRANTY'::text, 'INSPECTION_ANALYSIS'::text, 'DOCUMENT'::text]))),
    CHECK (((char_length(title) >= 1) AND (char_length(title) <= 120))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_notifications_pending_schedule ON homemate.notifications USING btree (scheduled_at) WHERE (status = 'PENDING'::text);
CREATE INDEX ix_notifications_pending_target ON homemate.notifications USING btree (target_type, target_id) WHERE (status = 'PENDING'::text);
CREATE INDEX ix_notifications_property ON homemate.notifications USING btree (property_id) WHERE (property_id IS NOT NULL);
CREATE INDEX ix_notifications_user_inbox ON homemate.notifications USING btree (user_id, sent_at DESC, id DESC) WHERE (sent_at IS NOT NULL);
CREATE INDEX ix_notifications_user_unread ON homemate.notifications USING btree (user_id) WHERE ((sent_at IS NOT NULL) AND (read_at IS NULL));
```

## plans
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    code text NOT NULL,
    name text NOT NULL,
    active boolean NOT NULL DEFAULT true,
    store_entitlement_id text,
    sort_order integer NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE (code),
    UNIQUE (store_entitlement_id),
    CHECK (((code = 'FREE'::text) = (store_entitlement_id IS NULL))),
    CHECK ((version >= 0))
```

## plan_entitlements
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    plan_id uuid NOT NULL,
    feature text NOT NULL,
    enabled boolean NOT NULL DEFAULT true,
    limit_value bigint,
    PRIMARY KEY (id),
    UNIQUE (plan_id, feature),
    FOREIGN KEY (plan_id) REFERENCES plans(id),
    CHECK ((feature = ANY (ARRAY['PROPERTIES'::text, 'APPLIANCES'::text, 'AI_QUESTIONS_MONTHLY'::text, 'INSPECTION_ANALYSES_MONTHLY'::text, 'STORAGE_BYTES'::text]))),
    CHECK ((limit_value >= 0)),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_plan_entitlements_plan ON homemate.plan_entitlements USING btree (plan_id);
```

## subscriptions
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    user_id uuid NOT NULL,
    plan_id uuid NOT NULL,
    provider_customer_id text,
    status text NOT NULL,
    expires_at timestamp with time zone,
    provider_updated_at timestamp with time zone,
    store text,
    will_renew boolean,
    last_verified_at timestamp with time zone,
    verification_pending boolean NOT NULL DEFAULT false,
    PRIMARY KEY (id),
    UNIQUE (provider_customer_id),
    UNIQUE (user_id),
    FOREIGN KEY (plan_id) REFERENCES plans(id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK (((status <> 'FREE'::text) OR ((store IS NULL) AND (expires_at IS NULL) AND (will_renew IS NULL)))),
    CHECK ((status = ANY (ARRAY['FREE'::text, 'ACTIVE'::text, 'GRACE'::text, 'EXPIRED'::text, 'REVOKED'::text]))),
    CHECK ((store = ANY (ARRAY['APP_STORE'::text, 'PLAY_STORE'::text, 'PROMOTIONAL'::text]))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_subscriptions_plan ON homemate.subscriptions USING btree (plan_id);
```

## subscription_events
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    provider_event_id text NOT NULL,
    user_id uuid,
    event_type text NOT NULL,
    occurred_at timestamp with time zone NOT NULL,
    processed_at timestamp with time zone,
    payload_encrypted encrypted_value NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (provider_event_id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_subscription_events_unprocessed ON homemate.subscription_events USING btree (occurred_at) WHERE (processed_at IS NULL);
CREATE INDEX ix_subscription_events_user ON homemate.subscription_events USING btree (user_id) WHERE (user_id IS NOT NULL);
```

## usage_counters
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    user_id uuid NOT NULL,
    usage_type text NOT NULL,
    period_start date NOT NULL,
    period_end date NOT NULL,
    used bigint NOT NULL DEFAULT 0,
    reserved bigint NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    UNIQUE (user_id, usage_type, period_start),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((period_end > period_start)),
    CHECK ((reserved >= 0)),
    CHECK (((usage_type <> 'STORAGE_BYTES'::text) OR ((period_start = '1970-01-01'::date) AND (period_end = '9999-12-31'::date)))),
    CHECK ((usage_type = ANY (ARRAY['AI_QUESTIONS_MONTHLY'::text, 'INSPECTION_ANALYSES_MONTHLY'::text, 'STORAGE_BYTES'::text]))),
    CHECK ((used >= 0)),
    CHECK ((version >= 0))
```

## usage_reservations
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    counter_id uuid NOT NULL,
    request_key text NOT NULL,
    amount bigint NOT NULL,
    status text NOT NULL DEFAULT 'RESERVED'::text,
    expires_at timestamp with time zone NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (counter_id, request_key),
    FOREIGN KEY (counter_id) REFERENCES usage_counters(id),
    CHECK ((amount > 0)),
    CHECK ((status = ANY (ARRAY['RESERVED'::text, 'COMMITTED'::text, 'RELEASED'::text]))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_usage_reservations_open_expiry ON homemate.usage_reservations USING btree (expires_at) WHERE (status = 'RESERVED'::text);
```

## processing_jobs
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid,
    job_type text NOT NULL,
    dedup_key text NOT NULL,
    status text NOT NULL DEFAULT 'QUEUED'::text,
    payload jsonb NOT NULL,
    attempts integer NOT NULL DEFAULT 0,
    lease_until timestamp with time zone,
    next_attempt_at timestamp with time zone NOT NULL DEFAULT now(),
    error_code text,
    PRIMARY KEY (id),
    UNIQUE (dedup_key),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    CHECK ((attempts >= 0)),
    CHECK ((status = ANY (ARRAY['QUEUED'::text, 'PROCESSING'::text, 'COMPLETED'::text, 'FAILED'::text, 'CANCELLED'::text]))),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_processing_jobs_leased ON homemate.processing_jobs USING btree (lease_until) WHERE (status = 'PROCESSING'::text);
CREATE INDEX ix_processing_jobs_property ON homemate.processing_jobs USING btree (property_id) WHERE (property_id IS NOT NULL);
CREATE INDEX ix_processing_jobs_runnable ON homemate.processing_jobs USING btree (next_attempt_at) WHERE (status = 'QUEUED'::text);
```

## outbox_events
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    event_type text NOT NULL,
    aggregate_id uuid NOT NULL,
    payload jsonb NOT NULL,
    published_at timestamp with time zone,
    next_attempt_at timestamp with time zone NOT NULL DEFAULT now(),
    attempts integer NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_outbox_events_unpublished ON homemate.outbox_events USING btree (next_attempt_at) WHERE (published_at IS NULL);
```

## processed_events
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    consumer text NOT NULL,
    event_id uuid NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (consumer, event_id),
    CHECK ((version >= 0))
```

## audit_events
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    actor_id uuid,
    property_id uuid,
    action text NOT NULL,
    resource_type text NOT NULL,
    resource_id uuid,
    trace_id text,
    metadata jsonb NOT NULL DEFAULT '{}'::jsonb,
    PRIMARY KEY (id),
    FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE SET NULL,
    FOREIGN KEY (property_id) REFERENCES properties(id) ON DELETE SET NULL,
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_audit_events_actor_time ON homemate.audit_events USING btree (actor_id, created_at DESC);
CREATE INDEX ix_audit_events_property_time ON homemate.audit_events USING btree (property_id, created_at DESC);
```

## consent_records
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    user_id uuid NOT NULL,
    purpose text NOT NULL,
    policy_version text NOT NULL,
    granted boolean NOT NULL,
    recorded_at timestamp with time zone NOT NULL DEFAULT now(),
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_consent_records_user_purpose ON homemate.consent_records USING btree (user_id, purpose, recorded_at DESC);
```

## idempotency_keys
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    user_id uuid NOT NULL,
    operation text NOT NULL,
    request_key text NOT NULL,
    request_hash text NOT NULL,
    response_status integer,
    expires_at timestamp with time zone NOT NULL,
    response_body_encrypted encrypted_value,
    PRIMARY KEY (id),
    UNIQUE (user_id, operation, request_key),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((version >= 0))
-- indexes
CREATE INDEX ix_idempotency_keys_expiry ON homemate.idempotency_keys USING btree (expires_at);
```

## data_keys
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    scope_type text NOT NULL,
    user_id uuid,
    property_id uuid,
    key_version integer NOT NULL,
    kek_id text NOT NULL,
    encrypted_key bytea,
    status text NOT NULL DEFAULT 'ACTIVE'::text,
    destroyed_at timestamp with time zone,
    PRIMARY KEY (id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (user_id) REFERENCES users(id),
    CHECK ((((scope_type = 'USER'::text) AND (user_id IS NOT NULL) AND (property_id IS NULL)) OR ((scope_type = 'PROPERTY'::text) AND (property_id IS NOT NULL) AND (user_id IS NULL)))),
    CHECK (((status = 'DESTROYED'::text) = (destroyed_at IS NOT NULL))),
    CHECK (((status = 'DESTROYED'::text) = (encrypted_key IS NULL))),
    CHECK (((octet_length(encrypted_key) >= 1) AND (octet_length(encrypted_key) <= 4096))),
    CHECK ((key_version > 0)),
    CHECK ((scope_type = ANY (ARRAY['USER'::text, 'PROPERTY'::text]))),
    CHECK ((status = ANY (ARRAY['ACTIVE'::text, 'RETIRED'::text, 'DESTROYED'::text]))),
    CHECK ((version >= 0))
-- indexes
CREATE UNIQUE INDEX ux_data_keys_property_active ON homemate.data_keys USING btree (property_id) WHERE ((status = 'ACTIVE'::text) AND (scope_type = 'PROPERTY'::text));
CREATE UNIQUE INDEX ux_data_keys_property_version ON homemate.data_keys USING btree (property_id, key_version) WHERE (scope_type = 'PROPERTY'::text);
CREATE UNIQUE INDEX ux_data_keys_user_active ON homemate.data_keys USING btree (user_id) WHERE ((status = 'ACTIVE'::text) AND (scope_type = 'USER'::text));
CREATE UNIQUE INDEX ux_data_keys_user_version ON homemate.data_keys USING btree (user_id, key_version) WHERE (scope_type = 'USER'::text);
```

## maintenance_suggestion_dismissals
```sql
    id uuid NOT NULL DEFAULT gen_random_uuid(),
    created_at timestamp with time zone NOT NULL DEFAULT now(),
    updated_at timestamp with time zone NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0,
    property_id uuid NOT NULL,
    template_id uuid NOT NULL,
    appliance_id uuid,
    home_system_id uuid,
    dismissed_by uuid NOT NULL,
    PRIMARY KEY (id),
    UNIQUE (property_id, id),
    UNIQUE NULLS NOT DISTINCT (property_id, template_id, appliance_id, home_system_id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    FOREIGN KEY (dismissed_by) REFERENCES users(id),
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id),
    FOREIGN KEY (property_id) REFERENCES properties(id),
    FOREIGN KEY (template_id) REFERENCES maintenance_templates(id),
    CHECK ((num_nonnulls(appliance_id, home_system_id) <= 1)),
    CHECK ((version >= 0))
```
