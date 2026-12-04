-- Db2 LUW 12.1.5.0（OFFICEOR）実機未検証・フェーズ3検証対象
-- ADD-10 / ADD-07: candidate buffer pools and permanent table spaces.
-- Run only after confirming OFFICEOR, storage-group configuration, privileges, and catalog state.
-- This template uses automatic storage and the database default storage group.
-- Environment-specific storage paths, storage-group names, initial size, growth, and maximum size
-- are intentionally not hard-coded; agree them with the Db2 operator before production use.
-- CREATE statements are not idempotent. Check SYSCAT.BUFFERPOOLS and SYSCAT.TABLESPACES first.
--
-- Page-size assignments below are provisional (34 tables: 4K=22, 8K=2, 16K=4, 32K=6).
-- Recalculate after ADD-01 fixes TEXT/JSONB target types and validate row-size limits on Db2.
--
-- Candidate table-space mapping (add `IN <table space>` to each CREATE TABLE in 01-07 and 08):
-- 4K / TS_OFFICE_4K:
--   desk_top_shapes, desk_tastes, chair_functions, chair_materials, chair_tastes,
--   storage_usages, storage_tastes, colors, product_variants,
--   product_desk_attributes, product_chair_attributes, product_storage_attributes,
--   order_number_counters, order_items, order_status_histories,
--   coupons, member_coupon_usage, member_favorites,
--   tax_rates, popular_product_rankings, recommended_related_products,
--   BATCH_JOB_INSTANCE
-- 8K / TS_OFFICE_8K:
--   members, member_additional_addresses
-- 16K / TS_OFFICE_16K:
--   inquiries, BATCH_JOB_EXECUTION_PARAMS, BATCH_JOB_EXECUTION_CONTEXT,
--   BATCH_STEP_EXECUTION_CONTEXT
-- 32K / TS_OFFICE_32K:
--   products, product_review, orders, announcements,
--   BATCH_JOB_EXECUTION, BATCH_STEP_EXECUTION
--
-- The existing 01-07 files do not contain IN clauses. Creating these table spaces alone
-- does not move tables into them. Do not edit those A-owned files as part of this script.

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
