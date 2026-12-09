-- Identity: users map to the managed identity provider via (issuer, subject).

CREATE TABLE users (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    issuer text NOT NULL,
    subject text NOT NULL,
    email text,
    display_name text,
    status text NOT NULL DEFAULT 'ACTIVE',
    UNIQUE (issuer, subject),
    CHECK (status IN ('ACTIVE','DELETING','DISABLED'))
);

CREATE TABLE user_preferences (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    user_id uuid NOT NULL UNIQUE REFERENCES users(id),
    locale text NOT NULL DEFAULT 'en-US',
    timezone text NOT NULL DEFAULT 'America/Chicago',
    theme text NOT NULL DEFAULT 'SYSTEM',
    CHECK (theme IN ('SYSTEM','LIGHT','DARK'))
);
