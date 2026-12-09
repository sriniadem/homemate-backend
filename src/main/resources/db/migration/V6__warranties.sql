-- Warranties cover exactly one appliance or home system; expires_on may be unknown (NULL).

CREATE TABLE warranties (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    appliance_id uuid,
    home_system_id uuid,
    document_id uuid,
    provider text NOT NULL,
    policy_number text,
    starts_on date,
    expires_on date,
    coverage text,
    UNIQUE (property_id, id),
    CHECK (num_nonnulls(appliance_id, home_system_id) = 1),
    CHECK (expires_on >= starts_on),
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    FOREIGN KEY (property_id, document_id) REFERENCES documents(property_id, id)
);

CREATE INDEX ix_warranties_property_expiry ON warranties (property_id, expires_on);
CREATE INDEX ix_warranties_expiry ON warranties (expires_on) WHERE expires_on IS NOT NULL;
