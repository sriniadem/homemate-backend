-- HomeMate demo seed. DISPOSABLE DEVELOPMENT DATABASE ONLY. Never run in staging or production.
-- Run once after migrations:
--   docker compose exec -T db psql -U homemate_dev -d homemate -v ON_ERROR_STOP=1 < docs/04-database/sample/demo.sql
-- Covers the core owner workflow (user -> property -> inventory -> inspection -> task -> expense),
-- not every table. Plan limits mirror PRD section 6 working assumptions (not final).

BEGIN;
SET LOCAL search_path = homemate, public;

-- Plans and entitlements (limit_value NULL = unlimited).
INSERT INTO plans (id, code, name) VALUES
  ('a0000000-0000-4000-8000-000000000001', 'FREE',         'Free'),
  ('a0000000-0000-4000-8000-000000000002', 'PREMIUM',      'Premium'),
  ('a0000000-0000-4000-8000-000000000003', 'PROPERTY_PRO', 'Property Pro');

INSERT INTO plan_entitlements (plan_id, feature, enabled, limit_value) VALUES
  ('a0000000-0000-4000-8000-000000000001', 'PROPERTIES',                  true,  1),
  ('a0000000-0000-4000-8000-000000000001', 'APPLIANCES',                  true,  5),
  ('a0000000-0000-4000-8000-000000000001', 'AI_QUESTIONS_MONTHLY',        true,  5),
  ('a0000000-0000-4000-8000-000000000001', 'INSPECTION_ANALYSES_MONTHLY', false, 0),
  ('a0000000-0000-4000-8000-000000000001', 'STORAGE_BYTES',               true,  104857600),
  ('a0000000-0000-4000-8000-000000000002', 'PROPERTIES',                  true,  1),
  ('a0000000-0000-4000-8000-000000000002', 'APPLIANCES',                  true,  NULL),
  ('a0000000-0000-4000-8000-000000000002', 'AI_QUESTIONS_MONTHLY',        true,  100),
  ('a0000000-0000-4000-8000-000000000002', 'INSPECTION_ANALYSES_MONTHLY', true,  3),
  ('a0000000-0000-4000-8000-000000000002', 'STORAGE_BYTES',               true,  2147483648),
  ('a0000000-0000-4000-8000-000000000003', 'PROPERTIES',                  true,  5),
  ('a0000000-0000-4000-8000-000000000003', 'APPLIANCES',                  true,  NULL),
  ('a0000000-0000-4000-8000-000000000003', 'AI_QUESTIONS_MONTHLY',        true,  300),
  ('a0000000-0000-4000-8000-000000000003', 'INSPECTION_ANALYSES_MONTHLY', true,  10),
  ('a0000000-0000-4000-8000-000000000003', 'STORAGE_BYTES',               true,  10737418240);

-- Demo homeowner.
-- email_encrypted stays NULL: valid ciphertext can only be produced by the application's FieldEncryptionService.
INSERT INTO users (id, issuer, subject, display_name) VALUES
  ('b0000000-0000-4000-8000-000000000001', 'https://cognito-idp.local.example/demo', 'demo-subject-0001',
   'Demo Owner');

INSERT INTO user_preferences (user_id) VALUES ('b0000000-0000-4000-8000-000000000001');
INSERT INTO notification_preferences (user_id) VALUES ('b0000000-0000-4000-8000-000000000001');
INSERT INTO subscriptions (user_id, plan_id, status) VALUES
  ('b0000000-0000-4000-8000-000000000001', 'a0000000-0000-4000-8000-000000000001', 'FREE');
INSERT INTO consent_records (user_id, purpose, policy_version, granted) VALUES
  ('b0000000-0000-4000-8000-000000000001', 'TERMS_OF_SERVICE', 'draft-0', true),
  ('b0000000-0000-4000-8000-000000000001', 'AI_DOCUMENT_PROCESSING', 'draft-0', true);

-- Property + owner membership (created together, as in the service-layer invariant).
INSERT INTO properties (id, name, property_type, address_line1, city, region, postal_code,
                        timezone, year_built, square_feet, purchase_date, purchase_price) VALUES
  ('c0000000-0000-4000-8000-000000000001', 'My Home', 'SINGLE_FAMILY', '123 Example Ln', 'St. Charles', 'MO', '63301',
   'America/Chicago', 1998, 2100, DATE '2024-06-15', 325000.00);

INSERT INTO property_members (property_id, user_id, role) VALUES
  ('c0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001', 'OWNER');

-- Inventory.
INSERT INTO home_systems (id, property_id, name, category, installed_on) VALUES
  ('d0000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'Central HVAC', 'HVAC', DATE '2016-04-01');

INSERT INTO appliances (id, property_id, home_system_id, name, category, brand, model, serial_number,
                        purchased_on, installed_on, purchase_price) VALUES
  ('d1000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'd0000000-0000-4000-8000-000000000001',
   'Gas furnace', 'FURNACE', 'ExampleBrand', 'GF-80', 'SN-0001', DATE '2016-04-01', DATE '2016-04-01', 2800.00),
  ('d1000000-0000-4000-8000-000000000002', 'c0000000-0000-4000-8000-000000000001', NULL,
   'Water heater', 'WATER_HEATER', 'ExampleBrand', 'WH-50', NULL, DATE '2021-09-10', DATE '2021-09-10', 1150.00);

-- Inspection report document (clean upload -> version 1).
INSERT INTO document_uploads (id, property_id, requested_by, object_key, expected_bytes, content_type, expires_at, status) VALUES
  ('e0000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001',
   'quarantine/c0000000-0000-4000-8000-000000000001/e0000000-0000-4000-8000-000000000001', 1048576, 'application/pdf',
   now() + interval '15 minutes', 'CLEAN');

INSERT INTO documents (id, property_id, title, category, created_by) VALUES
  ('e1000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'Home inspection report', 'INSPECTION',
   'b0000000-0000-4000-8000-000000000001');

INSERT INTO document_versions (id, property_id, document_id, upload_id, revision, object_key, sha256, byte_size, content_type, page_count) VALUES
  ('e2000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'e1000000-0000-4000-8000-000000000001',
   'e0000000-0000-4000-8000-000000000001', 1,
   'documents/c0000000-0000-4000-8000-000000000001/e1000000-0000-4000-8000-000000000001/1',
   'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 1048576, 'application/pdf', 32);

-- Warranty on the water heater (unknown policy number; known dates).
INSERT INTO warranties (property_id, appliance_id, provider, starts_on, expires_on, coverage) VALUES
  ('c0000000-0000-4000-8000-000000000001', 'd1000000-0000-4000-8000-000000000002', 'ExampleBrand',
   DATE '2021-09-10', DATE '2027-09-10', 'Tank and parts, 6 years');

-- Completed inspection analysis with one accepted and one pending finding.
INSERT INTO inspection_analyses (id, property_id, document_version_id, requested_by, status, model, prompt_version, completed_at) VALUES
  ('f0000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'e2000000-0000-4000-8000-000000000001',
   'b0000000-0000-4000-8000-000000000001', 'COMPLETED', 'demo-model', 'inspection-v0', now() - interval '1 day');

INSERT INTO inspection_findings (id, property_id, analysis_id, title, description, category, severity,
                                 source_page, source_excerpt, recommendation, review_status, reviewed_by, reviewed_at) VALUES
  ('f1000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000001',
   'Furnace filter dirty', 'Return-air filter is heavily loaded.', 'HVAC', 'MEDIUM',
   14, 'The furnace filter was observed to be dirty.', 'Replace filter and service furnace.',
   'ACCEPTED', 'b0000000-0000-4000-8000-000000000001', now() - interval '20 hours'),
  ('f1000000-0000-4000-8000-000000000002', 'c0000000-0000-4000-8000-000000000001', 'f0000000-0000-4000-8000-000000000001',
   'Missing downspout extension', 'Downspout discharges next to foundation.', 'EXTERIOR', 'LOW',
   6, 'Downspout at rear left corner lacks extension.', 'Add extension to divert water from foundation.',
   'PENDING', NULL, NULL);

-- Recurring task from the accepted finding: one completed occurrence and its next open occurrence.
INSERT INTO maintenance_tasks (id, property_id, appliance_id, finding_id, title, due_date, priority, status,
                               interval_count, interval_unit, completed_at) VALUES
  ('a1000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'd1000000-0000-4000-8000-000000000001',
   'f1000000-0000-4000-8000-000000000001', 'Replace furnace filter', current_date - 7, 'MEDIUM', 'COMPLETED',
   3, 'MONTH', now() - interval '6 days');

INSERT INTO maintenance_tasks (id, property_id, appliance_id, finding_id, previous_task_id, title, due_date, priority, status,
                               interval_count, interval_unit) VALUES
  ('a1000000-0000-4000-8000-000000000002', 'c0000000-0000-4000-8000-000000000001', 'd1000000-0000-4000-8000-000000000001',
   'f1000000-0000-4000-8000-000000000001', 'a1000000-0000-4000-8000-000000000001', 'Replace furnace filter',
   (current_date - 7) + interval '3 months', 'MEDIUM', 'OPEN', 3, 'MONTH');

-- One overdue manual task.
INSERT INTO maintenance_tasks (property_id, title, due_date, priority) VALUES
  ('c0000000-0000-4000-8000-000000000001', 'Test smoke detectors', current_date - 2, 'HIGH');

INSERT INTO maintenance_history (property_id, task_id, actor_id, event_type, occurred_at, notes) VALUES
  ('c0000000-0000-4000-8000-000000000001', 'a1000000-0000-4000-8000-000000000001', 'b0000000-0000-4000-8000-000000000001',
   'COMPLETED', now() - interval '6 days', 'Replaced with MERV 11 filter');

-- Expense linked to the completed task.
INSERT INTO expenses (property_id, appliance_id, task_id, amount, currency, expense_date, category, vendor, payment_method) VALUES
  ('c0000000-0000-4000-8000-000000000001', 'd1000000-0000-4000-8000-000000000001', 'a1000000-0000-4000-8000-000000000001',
   24.99, 'USD', current_date - 6, 'MAINTENANCE', 'Hardware store', 'CARD');

-- Upcoming reminder for the open recurring task.
INSERT INTO notifications (user_id, property_id, kind, title, body, dedup_key, scheduled_at) VALUES
  ('b0000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'MAINTENANCE_DUE',
   'Maintenance reminder', 'You have a task coming up.',
   'MAINTENANCE_DUE:a1000000-0000-4000-8000-000000000002', now() + interval '1 day');

INSERT INTO audit_events (actor_id, property_id, action, resource_type, resource_id, metadata) VALUES
  ('b0000000-0000-4000-8000-000000000001', 'c0000000-0000-4000-8000-000000000001', 'PROPERTY_CREATED', 'PROPERTY',
   'c0000000-0000-4000-8000-000000000001', '{"source":"demo-seed"}');

COMMIT;
