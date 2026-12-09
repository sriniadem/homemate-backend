-- Maintenance templates, tasks (with deterministic recurrence) and completion history.
-- previous_task_id UNIQUE guarantees at most one next occurrence per completed task.

CREATE TABLE maintenance_templates (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    code text NOT NULL UNIQUE,
    title text NOT NULL,
    category text NOT NULL,
    interval_count integer CHECK (interval_count > 0),
    interval_unit text,
    guidance text NOT NULL,
    source_url text,
    active boolean NOT NULL DEFAULT true,
    CHECK (interval_unit IN ('DAY','WEEK','MONTH','YEAR')),
    CHECK ((interval_count IS NULL) = (interval_unit IS NULL))
);

CREATE TABLE maintenance_tasks (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    appliance_id uuid,
    home_system_id uuid,
    finding_id uuid,
    template_id uuid REFERENCES maintenance_templates(id),
    previous_task_id uuid UNIQUE,
    title text NOT NULL,
    description text,
    due_date date NOT NULL,
    priority text NOT NULL DEFAULT 'MEDIUM',
    status text NOT NULL DEFAULT 'OPEN',
    interval_count integer CHECK (interval_count > 0),
    interval_unit text,
    completed_at timestamptz,
    estimated_cost numeric(12,2) CHECK (estimated_cost >= 0),
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id),
    FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    FOREIGN KEY (property_id, finding_id) REFERENCES inspection_findings(property_id, id),
    FOREIGN KEY (property_id, previous_task_id) REFERENCES maintenance_tasks(property_id, id),
    CHECK (status IN ('OPEN','COMPLETED','CANCELLED')),
    CHECK (priority IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CHECK (interval_unit IN ('DAY','WEEK','MONTH','YEAR')),
    CHECK ((interval_count IS NULL) = (interval_unit IS NULL)),
    CHECK ((status = 'COMPLETED') = (completed_at IS NOT NULL))
);

CREATE TABLE maintenance_history (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    task_id uuid NOT NULL,
    actor_id uuid NOT NULL REFERENCES users(id),
    event_type text NOT NULL,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    notes text,
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, task_id) REFERENCES maintenance_tasks(property_id, id)
);

-- Upcoming/overdue lists and dashboard aggregates.
CREATE INDEX ix_maintenance_tasks_property_status_due ON maintenance_tasks (property_id, status, due_date);
-- Reminder scan across properties (EventBridge every 15 min).
CREATE INDEX ix_maintenance_tasks_open_due ON maintenance_tasks (due_date) WHERE status = 'OPEN';
CREATE INDEX ix_maintenance_tasks_appliance ON maintenance_tasks (property_id, appliance_id) WHERE appliance_id IS NOT NULL;
CREATE INDEX ix_maintenance_tasks_finding ON maintenance_tasks (property_id, finding_id) WHERE finding_id IS NOT NULL;
CREATE INDEX ix_maintenance_history_task ON maintenance_history (property_id, task_id, occurred_at DESC);
