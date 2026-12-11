-- API slice 6 (FR-09): AI assistant message lifecycle, grounding labels and executed actions.
-- * Assistant messages stream: STREAMING → COMPLETED | FAILED | CANCELLED; at most one STREAMING answer per conversation.
-- * USER messages carry the app's client_message_id (safe resend); each ASSISTANT message answers exactly one USER message.
-- * grounding is set exactly on completed answers; error_code exactly on failed ones.
-- * An executed CREATE_MAINTENANCE_TASK action records the created task (same-property foreign key).

ALTER TABLE ai_messages
    ADD COLUMN status text NOT NULL DEFAULT 'COMPLETED',
    ADD COLUMN error_code text,
    ADD COLUMN grounding text,
    ADD COLUMN safety_notice boolean NOT NULL DEFAULT false,
    ADD COLUMN client_message_id uuid,
    ADD COLUMN reply_to_message_id uuid;

-- Backfill any existing rows before the new checks (none expected outside development).
UPDATE ai_messages SET client_message_id = id WHERE role = 'USER';
UPDATE ai_messages a SET reply_to_message_id = (
    SELECT u.id FROM ai_messages u
    WHERE u.conversation_id = a.conversation_id AND u.role = 'USER' AND u.created_at <= a.created_at
    ORDER BY u.created_at DESC, u.id DESC LIMIT 1)
WHERE a.role = 'ASSISTANT';
UPDATE ai_messages SET grounding = 'GENERAL' WHERE role = 'ASSISTANT' AND status = 'COMPLETED';

ALTER TABLE ai_messages
    ADD CONSTRAINT ai_messages_status_check
        CHECK (status IN ('STREAMING', 'COMPLETED', 'FAILED', 'CANCELLED')),
    ADD CONSTRAINT ai_messages_error_code_check
        CHECK (error_code IN ('AI_PROVIDER_UNAVAILABLE', 'TIMEOUT', 'SPEND_LIMIT_REACHED', 'CONTENT_BLOCKED', 'INTERNAL')),
    ADD CONSTRAINT ai_messages_failed_error_check
        CHECK ((status = 'FAILED') = (error_code IS NOT NULL)),
    ADD CONSTRAINT ai_messages_grounding_check
        CHECK (grounding IN ('GROUNDED', 'GENERAL', 'UNCERTAIN')),
    ADD CONSTRAINT ai_messages_grounding_completed_check
        CHECK ((role = 'ASSISTANT' AND status = 'COMPLETED') = (grounding IS NOT NULL)),
    ADD CONSTRAINT ai_messages_role_shape_check
        CHECK ((role = 'USER' AND status = 'COMPLETED' AND client_message_id IS NOT NULL
                    AND reply_to_message_id IS NULL AND NOT safety_notice)
            OR (role = 'ASSISTANT' AND client_message_id IS NULL AND reply_to_message_id IS NOT NULL)),
    ADD CONSTRAINT ai_messages_reply_to_fkey
        FOREIGN KEY (property_id, reply_to_message_id) REFERENCES ai_messages(property_id, id);

CREATE UNIQUE INDEX ux_ai_messages_client_message
    ON ai_messages (conversation_id, client_message_id) WHERE client_message_id IS NOT NULL;
CREATE UNIQUE INDEX ux_ai_messages_reply_to
    ON ai_messages (reply_to_message_id) WHERE reply_to_message_id IS NOT NULL;
CREATE UNIQUE INDEX ux_ai_messages_one_streaming
    ON ai_messages (conversation_id) WHERE status = 'STREAMING';

ALTER TABLE ai_actions
    ADD COLUMN task_id uuid,
    ADD CONSTRAINT ai_actions_task_fkey
        FOREIGN KEY (property_id, task_id) REFERENCES maintenance_tasks(property_id, id),
    ADD CONSTRAINT ai_actions_executed_task_check
        CHECK ((status = 'EXECUTED') = (task_id IS NOT NULL));

CREATE UNIQUE INDEX ux_ai_actions_task ON ai_actions (task_id) WHERE task_id IS NOT NULL;
