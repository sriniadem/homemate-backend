-- HomeMate demo seed. DISPOSABLE DEVELOPMENT DATABASE ONLY. Never run in staging or production.
-- Run once after migrations:
--   docker compose exec -T db psql -U homemate_dev -d homemate -v ON_ERROR_STOP=1 < docs/04-database/sample/demo.sql
--
-- Since V19 (ADR-018) all sensitive columns hold ciphertext that only the application's FieldEncryptionService
-- can produce, so this SQL seed contains reference data only (plans and entitlements).
-- Demo users, properties and the owner workflow are created by the backend's development seeder (Step 6),
-- which encrypts through FieldEncryptionService with the local-only key.
-- Plan limits mirror PRD section 6 working assumptions (not final). limit_value NULL = unlimited.

BEGIN;
SET LOCAL search_path = homemate, public;

INSERT INTO plans (id, code, name, store_entitlement_id, sort_order) VALUES
  ('a0000000-0000-4000-8000-000000000001', 'FREE',         'Free',         NULL,           0),
  ('a0000000-0000-4000-8000-000000000002', 'PREMIUM',      'Premium',      'premium',      1),
  ('a0000000-0000-4000-8000-000000000003', 'PROPERTY_PRO', 'Property Pro', 'property_pro', 2);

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

COMMIT;
