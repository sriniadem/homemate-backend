-- Properties and owner membership. UNIQUE(property_id, id) on child tables enables
-- composite foreign keys that prevent cross-property links.

CREATE TABLE properties (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    name text NOT NULL CHECK (length(trim(name)) > 0),
    property_type text NOT NULL,
    address_line1 text,
    address_line2 text,
    city text,
    region text,
    postal_code text,
    country char(2) NOT NULL DEFAULT 'US',
    timezone text NOT NULL DEFAULT 'America/Chicago',
    year_built smallint CHECK (year_built BETWEEN 1600 AND 2200),
    square_feet integer CHECK (square_feet > 0),
    purchase_date date,
    purchase_price numeric(12,2) CHECK (purchase_price >= 0),
    currency char(3) NOT NULL DEFAULT 'USD',
    archived_at timestamptz,
    CHECK (property_type IN ('SINGLE_FAMILY','CONDO','TOWNHOUSE','MULTIFAMILY','OTHER'))
);

CREATE TABLE property_members (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    user_id uuid NOT NULL REFERENCES users(id),
    role text NOT NULL DEFAULT 'OWNER' CHECK (role = 'OWNER'),
    revoked_at timestamptz,
    UNIQUE (property_id, id),
    UNIQUE (property_id, user_id)
);

-- Membership lookup by user (property list, authorization checks, plan property counts).
CREATE INDEX ix_property_members_user_active ON property_members (user_id) WHERE revoked_at IS NULL;
