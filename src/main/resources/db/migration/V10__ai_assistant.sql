-- AI assistant conversations, messages with validated sources, and user-confirmed actions.
-- Only allowlisted action types; nothing executes without explicit confirmation.

CREATE TABLE ai_conversations (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    user_id uuid NOT NULL REFERENCES users(id),
    title text,
    archived_at timestamptz,
    UNIQUE (property_id, id)
);

CREATE TABLE ai_messages (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    conversation_id uuid NOT NULL,
    role text NOT NULL,
    content text NOT NULL,
    sources jsonb NOT NULL DEFAULT '[]',
    model text,
    input_tokens integer CHECK (input_tokens >= 0),
    output_tokens integer CHECK (output_tokens >= 0),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, conversation_id) REFERENCES ai_conversations(property_id, id),
    CHECK (role IN ('USER','ASSISTANT'))
);

CREATE TABLE ai_actions (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    message_id uuid NOT NULL,
    requested_by uuid NOT NULL REFERENCES users(id),
    action_type text NOT NULL CHECK (action_type = 'CREATE_MAINTENANCE_TASK'),
    payload jsonb NOT NULL,
    status text NOT NULL DEFAULT 'PENDING',
    expires_at timestamptz NOT NULL,
    executed_at timestamptz,
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, message_id) REFERENCES ai_messages(property_id, id),
    CHECK (status IN ('PENDING','EXECUTED','REJECTED','EXPIRED')),
    CHECK ((status = 'EXECUTED') = (executed_at IS NOT NULL))
);

CREATE INDEX ix_ai_conversations_property_user ON ai_conversations (property_id, user_id, updated_at DESC) WHERE archived_at IS NULL;
CREATE INDEX ix_ai_messages_conversation ON ai_messages (property_id, conversation_id, created_at);
CREATE INDEX ix_ai_actions_message ON ai_actions (property_id, message_id);
CREATE INDEX ix_ai_actions_pending_expiry ON ai_actions (expires_at) WHERE status = 'PENDING';
