-- API slice 8 (FR-11): notification inbox, deep-link targets and push device lifecycle.
-- * Closed list of notification kinds and target types; target type and id set together.
-- * sent_at marks delivery to the inbox (SENT, or FAILED = in the inbox but the push failed); read only after delivery.
-- * Inbox ordered by (sent_at, id) for cursor pagination.
-- * Disabled devices keep no push token (token and its keyed hash are removed); registered_at orders the 10-device cap.

ALTER TABLE notifications
    ADD COLUMN target_type text,
    ADD COLUMN target_id uuid,
    ADD COLUMN sent_at timestamptz;

-- Backfill any existing rows before the new checks (none expected outside development).
UPDATE notifications SET sent_at = updated_at WHERE status IN ('SENT', 'FAILED');
UPDATE notifications SET read_at = NULL WHERE sent_at IS NULL;

ALTER TABLE notifications
    ADD CONSTRAINT notifications_kind_check CHECK (kind IN (
        'MAINTENANCE_DUE_SOON', 'MAINTENANCE_OVERDUE', 'WARRANTY_EXPIRING',
        'INSPECTION_READY', 'INSPECTION_FAILED', 'DOCUMENT_REJECTED')),
    ADD CONSTRAINT notifications_target_type_check
        CHECK (target_type IN ('MAINTENANCE_TASK', 'WARRANTY', 'INSPECTION_ANALYSIS', 'DOCUMENT')),
    ADD CONSTRAINT notifications_target_pair_check
        CHECK ((target_type IS NULL) = (target_id IS NULL)),
    ADD CONSTRAINT notifications_sent_at_check
        CHECK ((status IN ('SENT', 'FAILED')) = (sent_at IS NOT NULL)),
    ADD CONSTRAINT notifications_read_after_sent_check
        CHECK (read_at IS NULL OR sent_at IS NOT NULL),
    ADD CONSTRAINT notifications_title_check
        CHECK (char_length(title) BETWEEN 1 AND 120),
    ADD CONSTRAINT notifications_dedup_key_check
        CHECK (char_length(dedup_key) BETWEEN 1 AND 200);

DROP INDEX ix_notifications_user_inbox;
DROP INDEX ix_notifications_user_unread;
CREATE INDEX ix_notifications_user_inbox
    ON notifications (user_id, sent_at DESC, id DESC) WHERE sent_at IS NOT NULL;
CREATE INDEX ix_notifications_user_unread
    ON notifications (user_id) WHERE sent_at IS NOT NULL AND read_at IS NULL;
-- Cancel scheduled reminders when a task, warranty or preference changes.
CREATE INDEX ix_notifications_pending_target
    ON notifications (target_type, target_id) WHERE status = 'PENDING';

ALTER TABLE devices
    ADD COLUMN registered_at timestamptz NOT NULL DEFAULT now(),
    ALTER COLUMN push_token_encrypted DROP NOT NULL,
    ALTER COLUMN push_token_hmac DROP NOT NULL;

UPDATE devices SET push_token_encrypted = NULL, push_token_hmac = NULL WHERE disabled_at IS NOT NULL;

ALTER TABLE devices
    ADD CONSTRAINT devices_token_when_active_check
        CHECK ((disabled_at IS NULL) = (push_token_encrypted IS NOT NULL)
           AND (disabled_at IS NULL) = (push_token_hmac IS NOT NULL));

DROP INDEX ix_devices_user_active;
CREATE INDEX ix_devices_user_active ON devices (user_id, registered_at) WHERE disabled_at IS NULL;
