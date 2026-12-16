-- API slice 9 (FR-12): plan catalog mapping, verified subscription state and closed feature lists.
-- * plans map to RevenueCat entitlement identifiers (FREE has none) and have a display order.
-- * Entitlement features and usage-counter types are closed lists.
-- * subscriptions record the store, renewal flag and verification state; FREE rows carry no store data.

ALTER TABLE plans
    ADD COLUMN store_entitlement_id text UNIQUE,
    ADD COLUMN sort_order integer NOT NULL DEFAULT 0;

-- Existing reference rows (development seed) get their store mapping before the check is added.
UPDATE plans SET store_entitlement_id = 'premium', sort_order = 1 WHERE code = 'PREMIUM';
UPDATE plans SET store_entitlement_id = 'property_pro', sort_order = 2 WHERE code = 'PROPERTY_PRO';

ALTER TABLE plans
    ADD CONSTRAINT plans_free_store_check
        CHECK ((code = 'FREE') = (store_entitlement_id IS NULL));

ALTER TABLE plan_entitlements
    ADD CONSTRAINT plan_entitlements_feature_check CHECK (feature IN (
        'PROPERTIES', 'APPLIANCES', 'AI_QUESTIONS_MONTHLY', 'INSPECTION_ANALYSES_MONTHLY', 'STORAGE_BYTES'));

ALTER TABLE usage_counters
    ADD CONSTRAINT usage_counters_usage_type_check CHECK (usage_type IN (
        'AI_QUESTIONS_MONTHLY', 'INSPECTION_ANALYSES_MONTHLY', 'STORAGE_BYTES'));

ALTER TABLE subscriptions
    ADD COLUMN store text,
    ADD COLUMN will_renew boolean,
    ADD COLUMN last_verified_at timestamptz,
    ADD COLUMN verification_pending boolean NOT NULL DEFAULT false,
    ADD CONSTRAINT subscriptions_store_check
        CHECK (store IN ('APP_STORE', 'PLAY_STORE', 'PROMOTIONAL')),
    ADD CONSTRAINT subscriptions_free_shape_check
        CHECK (status <> 'FREE' OR (store IS NULL AND expires_at IS NULL AND will_renew IS NULL));
