-- API slice 5 (FR-08): maintenance recurrence, completion, history and suggestion rules.
-- * recurrence_anchor_date: first due date of the current schedule; next due = anchor + k * interval (no month drift).
-- * completed_on: property-local completion date (may be back-dated); cancelled_at for cancellations.
-- * A task links to at most one item (appliance or home system).
-- * Closed list of history event types.
-- * Templates declare what they apply to; dismissed suggestions are remembered per property and item.

ALTER TABLE maintenance_tasks
    ADD COLUMN recurrence_anchor_date date,
    ADD COLUMN completed_on date,
    ADD COLUMN cancelled_at timestamptz;

-- Backfill any existing rows before the new checks (none expected outside development).
UPDATE maintenance_tasks SET recurrence_anchor_date = due_date WHERE interval_count IS NOT NULL;
UPDATE maintenance_tasks t SET completed_on = (t.completed_at AT TIME ZONE p.timezone)::date
  FROM properties p WHERE p.id = t.property_id AND t.status = 'COMPLETED';
UPDATE maintenance_tasks SET cancelled_at = updated_at WHERE status = 'CANCELLED';

ALTER TABLE maintenance_tasks
    ADD CONSTRAINT maintenance_tasks_anchor_check
        CHECK ((interval_count IS NULL) = (recurrence_anchor_date IS NULL)),
    ADD CONSTRAINT maintenance_tasks_anchor_order_check
        CHECK (recurrence_anchor_date IS NULL OR recurrence_anchor_date <= due_date),
    ADD CONSTRAINT maintenance_tasks_completed_on_check
        CHECK ((status = 'COMPLETED') = (completed_on IS NOT NULL)),
    ADD CONSTRAINT maintenance_tasks_cancelled_at_check
        CHECK ((status = 'CANCELLED') = (cancelled_at IS NOT NULL)),
    ADD CONSTRAINT maintenance_tasks_single_item_check
        CHECK (num_nonnulls(appliance_id, home_system_id) <= 1),
    ADD CONSTRAINT maintenance_tasks_title_check
        CHECK (char_length(title) BETWEEN 1 AND 200);

-- Completion history ordered by completion date.
CREATE INDEX ix_maintenance_tasks_completed
    ON maintenance_tasks (property_id, completed_on DESC) WHERE status = 'COMPLETED';
-- Suggestion filtering: non-cancelled tasks per template.
CREATE INDEX ix_maintenance_tasks_template
    ON maintenance_tasks (property_id, template_id) WHERE template_id IS NOT NULL AND status <> 'CANCELLED';

ALTER TABLE maintenance_history
    ADD CONSTRAINT maintenance_history_event_type_check
        CHECK (event_type IN ('CREATED', 'UPDATED', 'COMPLETED', 'CANCELLED'));

ALTER TABLE maintenance_templates
    ADD COLUMN applies_to text NOT NULL DEFAULT 'PROPERTY',
    ADD COLUMN item_category text,
    ADD COLUMN priority text NOT NULL DEFAULT 'MEDIUM',
    ADD CONSTRAINT maintenance_templates_applies_to_check
        CHECK (applies_to IN ('PROPERTY', 'APPLIANCE', 'HOME_SYSTEM')),
    ADD CONSTRAINT maintenance_templates_item_category_check
        CHECK ((applies_to = 'PROPERTY') = (item_category IS NULL)),
    ADD CONSTRAINT maintenance_templates_priority_check
        CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'));

CREATE TABLE maintenance_suggestion_dismissals (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    template_id uuid NOT NULL REFERENCES maintenance_templates(id),
    appliance_id uuid,
    home_system_id uuid,
    dismissed_by uuid NOT NULL REFERENCES users(id),
    UNIQUE (property_id, id),
    CONSTRAINT ux_maintenance_suggestion_dismissals_target
        UNIQUE NULLS NOT DISTINCT (property_id, template_id, appliance_id, home_system_id),
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    CHECK (num_nonnulls(appliance_id, home_system_id) <= 1)
);
