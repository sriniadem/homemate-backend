# HomeMate physical data dictionary
All definitions below are authoritative SQL fragments; see migrations for execution order.

## users
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), issuer text NOT NULL, subject text NOT NULL, email_encrypted bytea CHECK (octet_length(email_encrypted) BETWEEN 1 AND 4096), display_name text,  -- email_encrypted replaces plaintext email in V18 (ADR-018) status text NOT NULL DEFAULT 'ACTIVE', UNIQUE(issuer,subject), CHECK (status IN ('ACTIVE','DELETING','DISABLED'))
```

## user_preferences
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), user_id uuid NOT NULL UNIQUE REFERENCES users(id), locale text NOT NULL DEFAULT 'en-US', timezone text NOT NULL DEFAULT 'America/Chicago', theme text NOT NULL DEFAULT 'SYSTEM', CHECK (theme IN ('SYSTEM','LIGHT','DARK'))
```

## properties
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), name text NOT NULL CHECK(length(trim(name))>0), property_type text NOT NULL, address_line1 text, address_line2 text, city text, region text, postal_code text, country char(2) NOT NULL DEFAULT 'US', timezone text NOT NULL DEFAULT 'America/Chicago', year_built smallint CHECK(year_built BETWEEN 1600 AND 2200), square_feet integer CHECK(square_feet>0), purchase_date date, purchase_price numeric(12,2) CHECK(purchase_price>=0), currency char(3) NOT NULL DEFAULT 'USD', archived_at timestamptz, CHECK (property_type IN ('SINGLE_FAMILY','CONDO','TOWNHOUSE','MULTIFAMILY','OTHER'))
```

## property_members
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), user_id uuid NOT NULL REFERENCES users(id), role text NOT NULL DEFAULT 'OWNER' CHECK(role='OWNER'), revoked_at timestamptz, UNIQUE(property_id,user_id)
```

## home_systems
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), name text NOT NULL, category text NOT NULL, installed_on date, notes text, retired_at timestamptz  -- retired_at added in V17
```

## appliances
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), home_system_id uuid, name text NOT NULL, category text NOT NULL, brand text, model text, serial_number text, purchased_on date, installed_on date, purchase_price numeric(12,2) CHECK(purchase_price>=0), retired_at timestamptz, notes text, FOREIGN KEY(property_id,home_system_id) REFERENCES home_systems(property_id,id)
```

## document_uploads
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), requested_by uuid NOT NULL REFERENCES users(id), object_key text NOT NULL UNIQUE, expected_bytes bigint NOT NULL CHECK(expected_bytes BETWEEN 1 AND 52428800), content_type text NOT NULL, expires_at timestamptz NOT NULL, status text NOT NULL DEFAULT 'PENDING', CHECK (status IN ('PENDING','UPLOADED','SCANNING','CLEAN','REJECTED','EXPIRED'))
```

## documents
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), title text NOT NULL, category text NOT NULL, created_by uuid NOT NULL REFERENCES users(id), deleted_at timestamptz, CHECK (category IN ('INSPECTION','WARRANTY','RECEIPT','INSURANCE','CLOSING','PERMIT','REPAIR','MANUAL','OTHER'))
```

## document_versions
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), document_id uuid NOT NULL, upload_id uuid NOT NULL UNIQUE, revision integer NOT NULL CHECK(revision>0), object_key text NOT NULL UNIQUE, sha256 char(64) NOT NULL CHECK(sha256 ~ '^[0-9a-f]{64}$'), byte_size bigint NOT NULL CHECK(byte_size>0), content_type text NOT NULL, page_count integer CHECK(page_count>0), UNIQUE(document_id,revision), FOREIGN KEY(property_id,document_id) REFERENCES documents(property_id,id), FOREIGN KEY(property_id,upload_id) REFERENCES document_uploads(property_id,id)
```

## warranties
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), appliance_id uuid, home_system_id uuid, document_id uuid, provider text NOT NULL, policy_number text, starts_on date, expires_on date, coverage text, CHECK(num_nonnulls(appliance_id,home_system_id)=1), CHECK(expires_on>=starts_on), FOREIGN KEY(property_id,appliance_id) REFERENCES appliances(property_id,id), FOREIGN KEY(property_id,home_system_id) REFERENCES home_systems(property_id,id), FOREIGN KEY(property_id,document_id) REFERENCES documents(property_id,id)
```

## inspection_analyses
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), document_version_id uuid NOT NULL, requested_by uuid NOT NULL REFERENCES users(id), status text NOT NULL DEFAULT 'QUEUED', model text, prompt_version text, error_code text, completed_at timestamptz, FOREIGN KEY(property_id,document_version_id) REFERENCES document_versions(property_id,id), CHECK (status IN ('QUEUED','PROCESSING','VALIDATING','COMPLETED','FAILED','CANCELLED'))  -- VALIDATING added in V17
```

## inspection_findings
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), analysis_id uuid NOT NULL, title text NOT NULL, description text NOT NULL, category text NOT NULL, severity text NOT NULL, source_page integer CHECK(source_page>0), source_excerpt text, recommendation text, review_status text NOT NULL DEFAULT 'PENDING', reviewed_by uuid REFERENCES users(id), reviewed_at timestamptz, confirmed_data jsonb, FOREIGN KEY(property_id,analysis_id) REFERENCES inspection_analyses(property_id,id), CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL','UNKNOWN')), CHECK (review_status IN ('PENDING','ACCEPTED','REJECTED')), CHECK((review_status='PENDING' AND reviewed_at IS NULL AND reviewed_by IS NULL) OR (review_status<>'PENDING' AND reviewed_at IS NOT NULL AND reviewed_by IS NOT NULL))
```

## maintenance_templates
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), code text NOT NULL UNIQUE, title text NOT NULL, category text NOT NULL, interval_count integer CHECK(interval_count>0), interval_unit text, guidance text NOT NULL, source_url text, active boolean NOT NULL DEFAULT true, CHECK (interval_unit IN ('DAY','WEEK','MONTH','YEAR')), CHECK((interval_count IS NULL)=(interval_unit IS NULL))
```

## maintenance_tasks
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), appliance_id uuid, home_system_id uuid, finding_id uuid, template_id uuid REFERENCES maintenance_templates(id), previous_task_id uuid UNIQUE, title text NOT NULL, description text, due_date date NOT NULL, priority text NOT NULL DEFAULT 'MEDIUM', status text NOT NULL DEFAULT 'OPEN', interval_count integer CHECK(interval_count>0), interval_unit text, completed_at timestamptz, estimated_cost numeric(12,2) CHECK(estimated_cost>=0), FOREIGN KEY(property_id,appliance_id) REFERENCES appliances(property_id,id), FOREIGN KEY(property_id,home_system_id) REFERENCES home_systems(property_id,id), FOREIGN KEY(property_id,finding_id) REFERENCES inspection_findings(property_id,id), FOREIGN KEY(property_id,previous_task_id) REFERENCES maintenance_tasks(property_id,id), CHECK (status IN ('OPEN','COMPLETED','CANCELLED')), CHECK (priority IN ('LOW','MEDIUM','HIGH','CRITICAL')), CHECK (interval_unit IN ('DAY','WEEK','MONTH','YEAR')), CHECK((interval_count IS NULL)=(interval_unit IS NULL)), CHECK((status='COMPLETED')=(completed_at IS NOT NULL))
```

## maintenance_history
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), task_id uuid NOT NULL, actor_id uuid NOT NULL REFERENCES users(id), event_type text NOT NULL, occurred_at timestamptz NOT NULL DEFAULT now(), notes text, FOREIGN KEY(property_id,task_id) REFERENCES maintenance_tasks(property_id,id)
```

## document_chunks
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), document_version_id uuid NOT NULL, chunk_index integer NOT NULL CHECK(chunk_index>=0), page_number integer NOT NULL CHECK(page_number>0), chunk_text text NOT NULL, embedding public.vector(1536) NOT NULL, embedding_model text NOT NULL, UNIQUE(document_version_id,embedding_model,chunk_index), FOREIGN KEY(property_id,document_version_id) REFERENCES document_versions(property_id,id)
```

## ai_conversations
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), user_id uuid NOT NULL REFERENCES users(id), title text, archived_at timestamptz
```

## ai_messages
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), conversation_id uuid NOT NULL, role text NOT NULL, content text NOT NULL, sources jsonb NOT NULL DEFAULT '[]', model text, input_tokens integer CHECK(input_tokens>=0), output_tokens integer CHECK(output_tokens>=0), FOREIGN KEY(property_id,conversation_id) REFERENCES ai_conversations(property_id,id), CHECK (role IN ('USER','ASSISTANT'))
```

## ai_actions
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), message_id uuid NOT NULL, requested_by uuid NOT NULL REFERENCES users(id), action_type text NOT NULL CHECK(action_type='CREATE_MAINTENANCE_TASK'), payload jsonb NOT NULL, status text NOT NULL DEFAULT 'PENDING', expires_at timestamptz NOT NULL, executed_at timestamptz, FOREIGN KEY(property_id,message_id) REFERENCES ai_messages(property_id,id), CHECK (status IN ('PENDING','EXECUTED','REJECTED','EXPIRED')), CHECK((status='EXECUTED')=(executed_at IS NOT NULL))
```

## expenses
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid NOT NULL REFERENCES properties(id), UNIQUE(property_id,id), appliance_id uuid, task_id uuid, document_id uuid, amount numeric(12,2) NOT NULL CHECK(amount>0), currency char(3) NOT NULL DEFAULT 'USD', expense_date date NOT NULL, category text NOT NULL, description text, vendor text, payment_method text, FOREIGN KEY(property_id,appliance_id) REFERENCES appliances(property_id,id), FOREIGN KEY(property_id,task_id) REFERENCES maintenance_tasks(property_id,id), FOREIGN KEY(property_id,document_id) REFERENCES documents(property_id,id), CHECK (category IN ('MAINTENANCE','REPAIR','UTILITY','MORTGAGE','INSURANCE','TAX','IMPROVEMENT','OTHER'))
```

## devices
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), user_id uuid NOT NULL REFERENCES users(id), push_token text NOT NULL UNIQUE, platform text NOT NULL, disabled_at timestamptz, CHECK (platform IN ('IOS','ANDROID'))
```

## notification_preferences
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), user_id uuid NOT NULL UNIQUE REFERENCES users(id), maintenance_enabled boolean NOT NULL DEFAULT true, warranty_enabled boolean NOT NULL DEFAULT true, push_enabled boolean NOT NULL DEFAULT true, email_enabled boolean NOT NULL DEFAULT false
```

## notifications
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), user_id uuid NOT NULL REFERENCES users(id), property_id uuid REFERENCES properties(id), kind text NOT NULL, title text NOT NULL, body text NOT NULL, dedup_key text NOT NULL UNIQUE, scheduled_at timestamptz NOT NULL, read_at timestamptz, status text NOT NULL DEFAULT 'PENDING', CHECK (status IN ('PENDING','SENT','FAILED','CANCELLED'))
```

## plans
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), code text NOT NULL UNIQUE, name text NOT NULL, active boolean NOT NULL DEFAULT true
```

## plan_entitlements
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), plan_id uuid NOT NULL REFERENCES plans(id), feature text NOT NULL, enabled boolean NOT NULL DEFAULT true, limit_value bigint CHECK(limit_value>=0), UNIQUE(plan_id,feature)
```

## subscriptions
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), user_id uuid NOT NULL UNIQUE REFERENCES users(id), plan_id uuid NOT NULL REFERENCES plans(id), provider_customer_id text UNIQUE, status text NOT NULL, expires_at timestamptz, provider_updated_at timestamptz, CHECK (status IN ('FREE','ACTIVE','GRACE','EXPIRED','REVOKED'))
```

## subscription_events
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), provider_event_id text NOT NULL UNIQUE, user_id uuid REFERENCES users(id), event_type text NOT NULL, occurred_at timestamptz NOT NULL, processed_at timestamptz, payload jsonb NOT NULL
```

## usage_counters
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), user_id uuid NOT NULL REFERENCES users(id), usage_type text NOT NULL, period_start date NOT NULL, period_end date NOT NULL, used bigint NOT NULL DEFAULT 0 CHECK(used>=0), reserved bigint NOT NULL DEFAULT 0 CHECK(reserved>=0), UNIQUE(user_id,usage_type,period_start), CHECK(period_end>period_start), CONSTRAINT usage_counters_storage_period_check CHECK (usage_type <> 'STORAGE_BYTES' OR (period_start = DATE '1970-01-01' AND period_end = DATE '9999-12-31'))  -- added in V17
```

## usage_reservations
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), counter_id uuid NOT NULL REFERENCES usage_counters(id), request_key text NOT NULL, amount bigint NOT NULL CHECK(amount>0), status text NOT NULL DEFAULT 'RESERVED', expires_at timestamptz NOT NULL, UNIQUE(counter_id,request_key), CHECK (status IN ('RESERVED','COMMITTED','RELEASED'))
```

## processing_jobs
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), property_id uuid REFERENCES properties(id), job_type text NOT NULL, dedup_key text NOT NULL UNIQUE, status text NOT NULL DEFAULT 'QUEUED', payload jsonb NOT NULL, attempts integer NOT NULL DEFAULT 0 CHECK(attempts>=0), lease_until timestamptz, next_attempt_at timestamptz NOT NULL DEFAULT now(), error_code text, CHECK (status IN ('QUEUED','PROCESSING','COMPLETED','FAILED','CANCELLED'))
```

## outbox_events
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), event_type text NOT NULL, aggregate_id uuid NOT NULL, payload jsonb NOT NULL, published_at timestamptz, next_attempt_at timestamptz NOT NULL DEFAULT now(), attempts integer NOT NULL DEFAULT 0
```

## processed_events
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), consumer text NOT NULL, event_id uuid NOT NULL, UNIQUE(consumer,event_id)
```

## audit_events
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), actor_id uuid REFERENCES users(id) ON DELETE SET NULL, property_id uuid REFERENCES properties(id) ON DELETE SET NULL, action text NOT NULL, resource_type text NOT NULL, resource_id uuid, trace_id text, metadata jsonb NOT NULL DEFAULT '{}'
```

## consent_records
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), user_id uuid NOT NULL REFERENCES users(id), purpose text NOT NULL, policy_version text NOT NULL, granted boolean NOT NULL, recorded_at timestamptz NOT NULL DEFAULT now()
```

## idempotency_keys
```sql
id uuid PRIMARY KEY DEFAULT gen_random_uuid(), created_at timestamptz NOT NULL DEFAULT now(), updated_at timestamptz NOT NULL DEFAULT now(), version bigint NOT NULL DEFAULT 0 CHECK (version >= 0), user_id uuid NOT NULL REFERENCES users(id), operation text NOT NULL, request_key text NOT NULL, request_hash text NOT NULL, response_status integer, response_body jsonb, expires_at timestamptz NOT NULL, UNIQUE(user_id,operation,request_key)
```