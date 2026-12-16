-- API slice 10 (FR-03): dashboard projections.
-- Views do NOT enforce authorization: the application filters by property_id after verifying owner access.
-- "Today" is evaluated in each property's time zone.
-- * dashboard_counts: now also covers archived properties (read-only dashboards) and adds
--   active home systems and warranties expiring within 30 days. Existing columns keep their order.
-- * dashboard_maintenance_activity: inputs of the maintenance score over the 365 days before today.

CREATE OR REPLACE VIEW dashboard_counts AS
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
      WHERE f.property_id = p.id AND f.review_status = 'PENDING') AS pending_findings,
    (SELECT count(*) FROM home_systems h
      WHERE h.property_id = p.id AND h.retired_at IS NULL) AS active_home_systems,
    (SELECT count(*) FROM warranties w
      WHERE w.property_id = p.id
        AND w.expires_on BETWEEN (now() AT TIME ZONE p.timezone)::date
                             AND (now() AT TIME ZONE p.timezone)::date + 30) AS expiring_soon_warranties
FROM properties p;

CREATE VIEW dashboard_maintenance_activity AS
WITH d AS (
    SELECT p.id AS property_id, (now() AT TIME ZONE p.timezone)::date AS today
    FROM properties p
)
SELECT
    d.property_id,
    d.today - 365 AS window_from,
    d.today - 1 AS window_to,
    count(t.id) AS due,
    count(t.id) FILTER (WHERE t.status = 'COMPLETED' AND t.completed_on <= t.due_date + 7) AS on_time,
    count(t.id) FILTER (WHERE t.status = 'COMPLETED' AND t.completed_on > t.due_date + 7) AS late,
    count(t.id) FILTER (WHERE t.status = 'OPEN') AS missed
FROM d
LEFT JOIN maintenance_tasks t
       ON t.property_id = d.property_id
      AND t.status <> 'CANCELLED'
      AND t.due_date BETWEEN d.today - 365 AND d.today - 1
GROUP BY d.property_id, d.today;
