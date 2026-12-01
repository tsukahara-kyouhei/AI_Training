-- 90_restart_identity.sql
-- DB/SCHEMA placeholders must be reviewed after the target Db2 schema is decided.
-- Execute only after data migration and after stopping application/batch writers.
-- This file is NOT included by 00_run_all.sql.
-- PostgreSQL 18.6 observations are comments; do NOT substitute values before data migration.
-- The RESTART literal n below is a reviewed migration-time value, not a subquery.

-- desk_top_shapes.top_shape_id: PG18 MAX=5, candidate RESTART WITH 6
ALTER TABLE <SCHEMA>.desk_top_shapes ALTER COLUMN top_shape_id RESTART WITH n;

-- desk_tastes.taste_id: PG18 MAX=5, candidate RESTART WITH 6
ALTER TABLE <SCHEMA>.desk_tastes ALTER COLUMN taste_id RESTART WITH n;

-- chair_functions.function_id: PG18 MAX=4, candidate RESTART WITH 5
ALTER TABLE <SCHEMA>.chair_functions ALTER COLUMN function_id RESTART WITH n;

-- chair_materials.material_id: PG18 MAX=5, candidate RESTART WITH 6
ALTER TABLE <SCHEMA>.chair_materials ALTER COLUMN material_id RESTART WITH n;

-- chair_tastes.taste_id: PG18 MAX=5, candidate RESTART WITH 6
ALTER TABLE <SCHEMA>.chair_tastes ALTER COLUMN taste_id RESTART WITH n;

-- storage_usages.usage_id: PG18 MAX=6, candidate RESTART WITH 7
ALTER TABLE <SCHEMA>.storage_usages ALTER COLUMN usage_id RESTART WITH n;

-- storage_tastes.taste_id: PG18 MAX=5, candidate RESTART WITH 6
ALTER TABLE <SCHEMA>.storage_tastes ALTER COLUMN taste_id RESTART WITH n;

-- colors.color_id: PG18 MAX=14, candidate RESTART WITH 15
ALTER TABLE <SCHEMA>.colors ALTER COLUMN color_id RESTART WITH n;

-- products.product_id: PG18 MAX=50, candidate RESTART WITH 51
ALTER TABLE <SCHEMA>.products ALTER COLUMN product_id RESTART WITH n;

-- product_variants.product_variant_id: PG18 MAX=99, candidate RESTART WITH 100
ALTER TABLE <SCHEMA>.product_variants ALTER COLUMN product_variant_id RESTART WITH n;

-- members.member_id: PG18 MAX=7, candidate RESTART WITH 8
ALTER TABLE <SCHEMA>.members ALTER COLUMN member_id RESTART WITH n;

-- member_additional_addresses.member_address_id: PG18 MAX=5, candidate RESTART WITH 6
ALTER TABLE <SCHEMA>.member_additional_addresses ALTER COLUMN member_address_id RESTART WITH n;

-- product_review.review_id: PG18 row_count=0, candidate RESTART WITH 1
ALTER TABLE <SCHEMA>.product_review ALTER COLUMN review_id RESTART WITH n;

-- orders.order_id: PG18 row_count=0, candidate RESTART WITH 1
ALTER TABLE <SCHEMA>.orders ALTER COLUMN order_id RESTART WITH n;

-- order_items.order_item_id: PG18 row_count=0, candidate RESTART WITH 1
ALTER TABLE <SCHEMA>.order_items ALTER COLUMN order_item_id RESTART WITH n;

-- order_status_histories.order_status_history_id: PG18 row_count=0, candidate RESTART WITH 1
ALTER TABLE <SCHEMA>.order_status_histories ALTER COLUMN order_status_history_id RESTART WITH n;

-- inquiries.inquiry_id: PG18 MAX=20, candidate RESTART WITH 21
ALTER TABLE <SCHEMA>.inquiries ALTER COLUMN inquiry_id RESTART WITH n;

-- announcements.announcement_id: PG18 MAX=4, candidate RESTART WITH 5
ALTER TABLE <SCHEMA>.announcements ALTER COLUMN announcement_id RESTART WITH n;

-- tax_rates.tax_rate_id: PG18 MAX=2, candidate RESTART WITH 3
ALTER TABLE <SCHEMA>.tax_rates ALTER COLUMN tax_rate_id RESTART WITH n;

-- coupons.coupon_id: PG18 MAX=3, candidate RESTART WITH 4
ALTER TABLE <SCHEMA>.coupons ALTER COLUMN coupon_id RESTART WITH n;

-- member_coupon_usage.usage_id: PG18 row_count=0, candidate RESTART WITH 1
ALTER TABLE <SCHEMA>.member_coupon_usage ALTER COLUMN usage_id RESTART WITH n;