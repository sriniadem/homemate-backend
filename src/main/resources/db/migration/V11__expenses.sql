-- Manual expenses. Decimal money; totals must be separated by currency. No payment processing.

CREATE TABLE expenses (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    property_id uuid NOT NULL REFERENCES properties(id),
    appliance_id uuid,
    task_id uuid,
    document_id uuid,
    amount numeric(12,2) NOT NULL CHECK (amount > 0),
    currency char(3) NOT NULL DEFAULT 'USD',
    expense_date date NOT NULL,
    category text NOT NULL,
    description text,
    vendor text,
    payment_method text,
    UNIQUE (property_id, id),
    FOREIGN KEY (property_id, appliance_id) REFERENCES appliances(property_id, id),
    FOREIGN KEY (property_id, task_id) REFERENCES maintenance_tasks(property_id, id),
    FOREIGN KEY (property_id, document_id) REFERENCES documents(property_id, id),
    CHECK (category IN ('MAINTENANCE','REPAIR','UTILITY','MORTGAGE','INSURANCE','TAX','IMPROVEMENT','OTHER'))
);

CREATE INDEX ix_expenses_property_date ON expenses (property_id, expense_date DESC);
CREATE INDEX ix_expenses_task ON expenses (property_id, task_id) WHERE task_id IS NOT NULL;
CREATE INDEX ix_expenses_document ON expenses (property_id, document_id) WHERE document_id IS NOT NULL;
