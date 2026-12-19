-- EyeStore Flyway V2 Migration:
-- Vietnam 2-tier Administrative Dataset, Warehouse Shipping Rules,
-- VietQR / NAPAS Bank Transfer Config, Payment Reconciliation, and Approval Metadata.
-- Rollback guide: Drop added columns/tables in reverse order if reverting prior to production data.

ALTER TABLE user_addresses ADD COLUMN IF NOT EXISTS province_code VARCHAR(32);
ALTER TABLE user_addresses ADD COLUMN IF NOT EXISTS ward_code VARCHAR(32);

ALTER TABLE shipping_addresses_snapshot ADD COLUMN IF NOT EXISTS province_code VARCHAR(32);
ALTER TABLE shipping_addresses_snapshot ADD COLUMN IF NOT EXISTS ward_code VARCHAR(32);

ALTER TABLE shipping_fee_rules ADD COLUMN IF NOT EXISTS warehouse_lat NUMERIC(10, 7) NOT NULL DEFAULT 10.7745000;
ALTER TABLE shipping_fee_rules ADD COLUMN IF NOT EXISTS warehouse_lng NUMERIC(10, 7) NOT NULL DEFAULT 106.7036000;
ALTER TABLE shipping_fee_rules ADD COLUMN IF NOT EXISTS warehouse_name VARCHAR(150) NOT NULL DEFAULT 'Kho Trung Tâm EyeStore TP.HCM';
ALTER TABLE shipping_fee_rules ADD COLUMN IF NOT EXISTS shipping_discount_amount NUMERIC(19, 2) NOT NULL DEFAULT 0;
ALTER TABLE shipping_fee_rules ADD COLUMN IF NOT EXISTS shipping_discount_min_subtotal NUMERIC(19, 2) NOT NULL DEFAULT 500000;

ALTER TABLE shipments ADD COLUMN IF NOT EXISTS original_shipping_fee NUMERIC(19, 2) NOT NULL DEFAULT 0;
ALTER TABLE shipments ADD COLUMN IF NOT EXISTS shipping_discount NUMERIC(19, 2) NOT NULL DEFAULT 0;
ALTER TABLE shipments ADD COLUMN IF NOT EXISTS warehouse_lat NUMERIC(10, 7);
ALTER TABLE shipments ADD COLUMN IF NOT EXISTS warehouse_lng NUMERIC(10, 7);

ALTER TABLE orders ADD COLUMN IF NOT EXISTS shipping_discount NUMERIC(19, 2) NOT NULL DEFAULT 0;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS approved_at TIMESTAMPTZ;
ALTER TABLE orders ADD COLUMN IF NOT EXISTS approved_by_name VARCHAR(150);

ALTER TABLE payments ADD COLUMN IF NOT EXISTS provider_mode VARCHAR(40) NOT NULL DEFAULT 'SANDBOX';
ALTER TABLE payments ADD COLUMN IF NOT EXISTS qr_payload TEXT;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS qr_reference VARCHAR(120);
ALTER TABLE payments ADD COLUMN IF NOT EXISTS qr_expires_at TIMESTAMPTZ;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS bank_bin VARCHAR(20);
ALTER TABLE payments ADD COLUMN IF NOT EXISTS bank_name VARCHAR(120);
ALTER TABLE payments ADD COLUMN IF NOT EXISTS bank_account_number VARCHAR(64);
ALTER TABLE payments ADD COLUMN IF NOT EXISTS bank_account_name VARCHAR(150);
ALTER TABLE payments ADD COLUMN IF NOT EXISTS bank_transaction_ref VARCHAR(120);
ALTER TABLE payments ADD COLUMN IF NOT EXISTS confirmed_by VARCHAR(64);
ALTER TABLE payments ADD COLUMN IF NOT EXISTS confirmed_by_name VARCHAR(150);
ALTER TABLE payments ADD COLUMN IF NOT EXISTS confirmed_at TIMESTAMPTZ;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS confirmation_note TEXT;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS review_required BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE payments ADD COLUMN IF NOT EXISTS anomaly_reason TEXT;

CREATE INDEX IF NOT EXISTS idx_payments_order_created ON payments(order_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_payments_qr_ref ON payments(qr_reference);
CREATE INDEX IF NOT EXISTS idx_payment_tx_payment ON payment_transactions(payment_id, created_at DESC);

CREATE TABLE IF NOT EXISTS vn_provinces (
    code VARCHAR(32) PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    normalized_name VARCHAR(120) NOT NULL,
    region_zone VARCHAR(30) NOT NULL,
    center_lat NUMERIC(10, 7) NOT NULL,
    center_lng NUMERIC(10, 7) NOT NULL,
    surcharge NUMERIC(19, 2) NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    dataset_version VARCHAR(40) NOT NULL,
    dataset_source VARCHAR(180) NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_vn_provinces_norm ON vn_provinces(normalized_name);

CREATE TABLE IF NOT EXISTS vn_wards (
    code VARCHAR(32) PRIMARY KEY,
    province_code VARCHAR(32) NOT NULL REFERENCES vn_provinces(code) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    normalized_name VARCHAR(150) NOT NULL,
    unit_type VARCHAR(40) NOT NULL DEFAULT 'Phường/Xã',
    center_lat NUMERIC(10, 7) NOT NULL,
    center_lng NUMERIC(10, 7) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    dataset_version VARCHAR(40) NOT NULL,
    UNIQUE (province_code, name)
);
CREATE INDEX IF NOT EXISTS idx_vn_wards_province ON vn_wards(province_code, is_active);
CREATE INDEX IF NOT EXISTS idx_vn_wards_norm ON vn_wards(normalized_name);

CREATE TABLE IF NOT EXISTS bank_transfer_configs (
    id VARCHAR(64) PRIMARY KEY,
    bank_bin VARCHAR(20) NOT NULL,
    bank_name VARCHAR(120) NOT NULL,
    account_number VARCHAR(64) NOT NULL,
    account_name VARCHAR(150) NOT NULL,
    qr_ttl_minutes INT NOT NULL DEFAULT 15 CHECK (qr_ttl_minutes > 0),
    provider_mode VARCHAR(40) NOT NULL DEFAULT 'MANUAL_VERIFICATION',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_by VARCHAR(64),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
