-- Db2 LUW 12.1.5.0（OFFICEOR）フェーズ3確定候補・実行承認前
-- ADD-10 / ADD-07: candidate buffer pools and permanent table spaces.
-- Run only after confirming OFFICEOR, storage-group configuration, privileges, and catalog state.
-- This template uses automatic storage and the database default storage group.
-- Environment-specific storage paths, storage-group names, initial size, growth, and maximum size
-- are intentionally not hard-coded; agree them with the Db2 operator before production use.
-- CREATE statements are not idempotent. Check SYSCAT.BUFFERPOOLS and SYSCAT.TABLESPACES first.
--
-- ADD-01（TEXT/JSONB対象）確定済み：orders.payment_instruction
--   VARCHAR(4000 CODEUNITS32) をUTF-8最大4バイト換算で確認済み。
-- Final page-size mapping: 34 tables (4K=23, 8K=2, 16K=3, 32K=6).
--
-- Candidate table-space mapping (each CREATE TABLE in 01-08 uses the matching IN clause):
-- 4K / TS_OFFICE_4K (23 tables):
--   desk_top_shapes, desk_tastes, chair_functions, chair_materials, chair_tastes,
--   storage_usages, storage_tastes, colors, product_variants,
--   product_desk_attributes, product_chair_attributes, product_storage_attributes,
--   member_additional_addresses, order_number_counters, order_items, order_status_histories,
--   coupons, member_coupon_usage, member_favorites,
--   tax_rates, popular_product_rankings, recommended_related_products,
--   BATCH_JOB_INSTANCE
-- 8K / TS_OFFICE_8K (2 tables):
--   members, inquiries
-- 16K / TS_OFFICE_16K (3 tables):
--   BATCH_JOB_EXECUTION_PARAMS, BATCH_JOB_EXECUTION_CONTEXT,
--   BATCH_STEP_EXECUTION_CONTEXT
-- 32K / TS_OFFICE_32K (6 tables):
--   products, product_review, orders, announcements,
--   BATCH_JOB_EXECUTION, BATCH_STEP_EXECUTION
--
-- The existing 01-08 files contain matching IN clauses. Do not change table definitions here.
--
-- Page sizes effective: 4K=about 4005B, 8K=about 8101B, 16K=about 16293B,
-- 32K=about 32677B. The 32K and 16K boundaries were considered in the phase-3 estimate.

CREATE BUFFERPOOL BP_OFFICE_4K SIZE AUTOMATIC PAGESIZE 4K;
CREATE BUFFERPOOL BP_OFFICE_8K SIZE AUTOMATIC PAGESIZE 8K;
CREATE BUFFERPOOL BP_OFFICE_16K SIZE AUTOMATIC PAGESIZE 16K;
CREATE BUFFERPOOL BP_OFFICE_32K SIZE AUTOMATIC PAGESIZE 32K;

CREATE TABLESPACE TS_OFFICE_4K
    PAGESIZE 4K
    MANAGED BY AUTOMATIC STORAGE
    BUFFERPOOL BP_OFFICE_4K;

CREATE TABLESPACE TS_OFFICE_8K
    PAGESIZE 8K
    MANAGED BY AUTOMATIC STORAGE
    BUFFERPOOL BP_OFFICE_8K;

CREATE TABLESPACE TS_OFFICE_16K
    PAGESIZE 16K
    MANAGED BY AUTOMATIC STORAGE
    BUFFERPOOL BP_OFFICE_16K;

CREATE TABLESPACE TS_OFFICE_32K
    PAGESIZE 32K
    MANAGED BY AUTOMATIC STORAGE
    BUFFERPOOL BP_OFFICE_32K;
