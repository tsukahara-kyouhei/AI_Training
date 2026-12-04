-- Db2 LUW 12.1.5.0（OFFICEOR）実機未検証・フェーズ3検証対象
-- ADD-10 / ADD-04: PostgreSQL regex CHECKs and special-index alternatives.
-- Run after schema/01-07 business DDL, with the intended schema as CURRENT SCHEMA.
-- ALTER TABLE and CREATE INDEX below are not idempotent. Check SYSCAT.CHECKS and
-- SYSCAT.INDEXES before retrying. Existing rows must satisfy each new CHECK.
-- These statements are candidates only; validate REGEXP_LIKE, uniqueness, catalog
-- definitions, and access plans on Db2 LUW 12.1.5.0 before production use.
--
-- Nullable fax/phone columns deliberately preserve NULL using `IS NULL OR ...`.
-- Patterns retain the PostgreSQL source anchors and ASCII character classes.

ALTER TABLE colors
    ADD CONSTRAINT chk_colors_color_code_format
    CHECK (REGEXP_LIKE(color_code, '^#[0-9A-Fa-f]{6}$'));

ALTER TABLE members
    ADD CONSTRAINT chk_members_postal_code_format
    CHECK (REGEXP_LIKE(postal_code, '^[0-9]{7}$'));

ALTER TABLE members
    ADD CONSTRAINT chk_members_daytime_phone_format
    CHECK (REGEXP_LIKE(daytime_phone, '^[0-9]{10,12}$'));

ALTER TABLE members
    ADD CONSTRAINT chk_members_fax_format
    CHECK (fax IS NULL OR REGEXP_LIKE(fax, '^[0-9]{10,12}$'));

ALTER TABLE member_additional_addresses
    ADD CONSTRAINT chk_member_addresses_postal_format
    CHECK (REGEXP_LIKE(postal_code, '^[0-9]{7}$'));

ALTER TABLE member_additional_addresses
    ADD CONSTRAINT chk_member_addresses_phone_format
    CHECK (REGEXP_LIKE(daytime_phone, '^[0-9]{10,12}$'));

ALTER TABLE member_additional_addresses
    ADD CONSTRAINT chk_member_addresses_fax_format
    CHECK (fax IS NULL OR REGEXP_LIKE(fax, '^[0-9]{10,12}$'));

ALTER TABLE orders
    ADD CONSTRAINT chk_orders_daytime_phone_format
    CHECK (REGEXP_LIKE(daytime_phone, '^[0-9]{10,12}$'));

ALTER TABLE orders
    ADD CONSTRAINT chk_orders_shipping_fax_format
    CHECK (shipping_fax IS NULL OR REGEXP_LIKE(shipping_fax, '^[0-9]{10,12}$'));

ALTER TABLE orders
    ADD CONSTRAINT chk_orders_shipping_postal_format
    CHECK (REGEXP_LIKE(shipping_postal_code, '^[0-9]{7}$'));

ALTER TABLE inquiries
    ADD CONSTRAINT chk_inquiries_phone_format
    CHECK (phone IS NULL OR REGEXP_LIKE(phone, '^[0-9]{10,12}$'));

-- Expression-based unique index candidate; verify duplicates differing only by case first.
CREATE UNIQUE INDEX uq_members_email_lower
    ON members (LOWER(email));

-- Replacements for PostgreSQL partial indexes. These are ordinary indexes and are
-- not physically equivalent to their source predicates; compare EXPLAIN/access paths.
CREATE INDEX idx_announcements_active_period
    ON announcements (is_active, published_start_at, published_end_at);

-- product_variants already has idx_product_variants_product(product_id).
-- This composite may be redundant; retain it only if workload testing justifies it.
CREATE INDEX idx_product_variants_in_stock
    ON product_variants (product_id, stock_quantity);
