-- Property inventory: home systems (HVAC, roof, plumbing...) and appliances.

CREATE TABLE home_systems (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    name text NOT NULL,
    category text NOT NULL,
    installed_on date,
    notes text,
    UNIQUE (property_id, id)
);

CREATE TABLE appliances (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    home_system_id uuid,
    name text NOT NULL,
    category text NOT NULL,
    brand text,
    model text,
    serial_number text,
    purchased_on date,
    installed_on date,
    purchase_price numeric(12,2) CHECK (purchase_price >= 0),
    retired_at timestamptz,
    notes text,
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id)
);

CREATE INDEX ix_appliances_property_active ON appliances (property_id, category) WHERE retired_at IS NULL;
CREATE INDEX ix_appliances_home_system ON appliances (property_id, home_system_id) WHERE home_system_id IS NOT NULL;
