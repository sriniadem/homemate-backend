-- API slice 2 decision 1 (approved 2026-12-11): documents (manuals, receipts, invoices) can be attached to
-- at most one appliance or home system of the same property. Composite foreign keys prevent cross-property links.

ALTER TABLE documents ADD COLUMN appliance_id uuid;
ALTER TABLE documents ADD COLUMN home_system_id uuid;

ALTER TABLE documents ADD CONSTRAINT documents_appliance_fk
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id);
ALTER TABLE documents ADD CONSTRAINT documents_home_system_fk
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id);
ALTER TABLE documents ADD CONSTRAINT documents_single_item_check
    CHECK (num_nonnulls(appliance_id, home_system_id) <= 1);

CREATE INDEX ix_documents_appliance ON documents (property_id, appliance_id)
    WHERE appliance_id IS NOT NULL AND deleted_at IS NULL;
CREATE INDEX ix_documents_home_system ON documents (property_id, home_system_id)
    WHERE home_system_id IS NOT NULL AND deleted_at IS NULL;
