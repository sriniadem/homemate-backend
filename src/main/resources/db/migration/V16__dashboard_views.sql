-- Read-only dashboard projections. Views do NOT enforce authorization: the application
-- must filter by property_id after verifying active owner membership.
-- "Today" is evaluated in each property's timezone (timezone values validated in the service layer).

CREATE VIEW dashboard_counts AS
SELECT
    p.id AS property_id,
    (SELECT count(*) FROM maintenance_tasks t
      WHERE t.property_id = p.id AND t.status = 'OPEN') AS open_tasks,
    (SELECT count(*) FROM maintenance_tasks t
      WHERE t.property_id = p.id AND t.status = 'OPEN'
        AND t.due_date < (now() AT TIME ZONE p.timezone)::date) AS overdue_tasks,
    (SELECT count(*) FROM appliances a
      WHERE a.property_id = p.id AND a.retired_at IS NULL) AS active_appliances,
    (SELECT count(*) FROM warranties w
      WHERE w.property_id = p.id
        AND w.expires_on >= (now() AT TIME ZONE p.timezone)::date) AS active_warranties,
    (SELECT count(*) FROM warranties w
      WHERE w.property_id = p.id AND w.expires_on IS NULL) AS unknown_expiry_warranties,
    (SELECT count(*) FROM documents d
      WHERE d.property_id = p.id AND d.deleted_at IS NULL) AS documents,
    (SELECT count(*) FROM inspection_findings f
      WHERE f.property_id = p.id AND f.review_status = 'PENDING') AS pending_findings
FROM properties p
WHERE p.archived_at IS NULL;

-- Monthly totals, kept separate per currency (never summed across currencies).
CREATE VIEW dashboard_expense_totals AS
SELECT
    e.property_id,
    e.currency,
    date_trunc('month', e.expense_date)::date AS month_start,
    count(*) AS expense_count,
    sum(e.amount) AS total_amount
FROM expenses e
GROUP BY e.property_id, e.currency, date_trunc('month', e.expense_date);
