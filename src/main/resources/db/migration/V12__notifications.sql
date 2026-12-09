-- Push devices, notification preferences, and the notification inbox.
-- dedup_key prevents duplicate scheduled reminders.

CREATE TABLE devices (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    user_id uuid NOT NULL REFERENCES users(id),
    push_token text NOT NULL UNIQUE,
    platform text NOT NULL,
    disabled_at timestamptz,
    CHECK (platform IN ('IOS','ANDROID'))
);

CREATE TABLE notification_preferences (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    user_id uuid NOT NULL UNIQUE REFERENCES users(id),
    maintenance_enabled boolean NOT NULL DEFAULT true,
    warranty_enabled boolean NOT NULL DEFAULT true,
    push_enabled boolean NOT NULL DEFAULT true,
    email_enabled boolean NOT NULL DEFAULT false
);

CREATE TABLE notifications (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    user_id uuid NOT NULL REFERENCES users(id),
    property_id uuid REFERENCES properties(id),
    kind text NOT NULL,
    title text NOT NULL,
    body text NOT NULL,
    dedup_key text NOT NULL UNIQUE,
    scheduled_at timestamptz NOT NULL,
    read_at timestamptz,
    status text NOT NULL DEFAULT 'PENDING',
    CHECK (status IN ('PENDING','SENT','FAILED','CANCELLED'))
);

CREATE INDEX ix_devices_user_active ON devices (user_id) WHERE disabled_at IS NULL;
CREATE INDEX ix_notifications_user_inbox ON notifications (user_id, created_at DESC);
CREATE INDEX ix_notifications_user_unread ON notifications (user_id) WHERE read_at IS NULL;
CREATE INDEX ix_notifications_pending_schedule ON notifications (scheduled_at) WHERE status = 'PENDING';
CREATE INDEX ix_notifications_property ON notifications (property_id) WHERE property_id IS NOT NULL;
