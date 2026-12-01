-- 00_run_all.sql
-- Static execution-control template for Db2 CLP.
-- Target database: OFFICEOR
-- Target schema: <SCHEMA> (not decided in existing references)
-- This template was not used for phase 3; only the 01-07 business DDL was run via CLP.
-- Db2 DDL execution and catalog results are recorded in ../Db2_DDL実機検証結果.xlsx.
-- Execute from sql/db2/schema with: db2 -stvf <file>.sql
-- -s: stop on SQL errors; -t: statement terminator; -v: echo SQL; -f: input file.

CONNECT TO OFFICEOR;

-- 1. Master tables referenced by product/member tables.
-- db2 -stvf 01_masters.sql

-- 2. Product tables and normal indexes.
-- db2 -stvf 02_products.sql

-- 3. Member/review tables.
-- db2 -stvf 03_members.sql

-- 4. Orders and order item/history tables.
-- db2 -stvf 04_orders.sql

-- 5. Coupon/usage/favorites tables.
-- db2 -stvf 05_coupons.sql

-- 6. Announcements/inquiries.
-- db2 -stvf 06_content.sql

-- 7. Tax/ranking/recommendation tables.
-- db2 -stvf 07_other_business.sql

-- NOT INCLUDED: data migration and identity synchronization (90_restart_identity.sql).
-- NOT INCLUDED: person B 00_tablespace.sql (add only after schema/page-size/row-size design is approved).
-- NOT INCLUDED: person B 08_spring_batch_metadata.sql (add after Spring Batch 6.0.2 Db2 schema verification).
-- NOT INCLUDED: person B special CHECKs/indexes (add after Db2 LUW syntax verification).

-- Recommended integration positions after 01-07 basic DDL succeeds:
-- 00_tablespace.sql must be applied before CREATE TABLE DDL; this run_all file therefore does not add an execution hook yet.
-- 08_spring_batch_metadata.sql should run after business tables and before application startup.
-- REGEXP_LIKE 11 and expression/partial indexes should be integrated in their owning business table files or a separate post-DDL script, only after person B adds them.