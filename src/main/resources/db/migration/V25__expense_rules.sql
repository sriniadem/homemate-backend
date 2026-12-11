-- API slice 7 (FR-10): expense links and value rules.
-- * Expenses can link to a home system (same-property foreign key) as well as an appliance, at most one of the two.
-- * Closed payment-method list; ISO-style currency code; dates from 1900-01-01.
-- * Indexes for the item and category filters.

ALTER TABLE expenses
    ADD COLUMN home_system_id uuid,
    ADD CONSTRAINT expenses_home_system_fkey
        FOREIGN KEY (property_id, home_system_id) REFERENCES home_systems(property_id, id),
    ADD CONSTRAINT expenses_single_item_check
        CHECK (num_nonnulls(appliance_id, home_system_id) <= 1),
    ADD CONSTRAINT expenses_payment_method_check
        CHECK (payment_method IN ('CASH', 'CHECK', 'CREDIT_CARD', 'DEBIT_CARD', 'BANK_TRANSFER', 'OTHER')),
    ADD CONSTRAINT expenses_currency_format_check
        CHECK (currency ~ '^[A-Z]{3}$'),
    ADD CONSTRAINT expenses_date_check
        CHECK (expense_date >= DATE '1900-01-01');

CREATE INDEX ix_expenses_appliance ON expenses (property_id, appliance_id) WHERE appliance_id IS NOT NULL;
CREATE INDEX ix_expenses_home_system ON expenses (property_id, home_system_id) WHERE home_system_id IS NOT NULL;
CREATE INDEX ix_expenses_property_category_date ON expenses (property_id, category, expense_date DESC);
