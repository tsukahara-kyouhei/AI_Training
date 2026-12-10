-- 00_run_all.sql
-- Static integration-control template for Db2 CLP LUW 12.1.5.0 / OFFICEOR.
-- This file is not an executable SQL include mechanism. Review the catalog and approved
-- schema, storage group, privileges, and migration scope before running each file below.
-- Recommended invocation: db2 -stvf <file> -? (run one file at a time with this template)
-- Db2 CLP: db2 -tvf <file>.sql is intended as the final execution form.
-- -s: stop on SQL errors; -t: statement terminator; -v: echo SQL; -f: input file.

CONNECT TO OFFICEOR;

-- 事前承認・事前確認必須:
-- 00_tablespace.sql を実行する前に、OFFICEOR、対象スキーマ、ストレージグループ、
-- BUFFERPOOL/TABLESPACEカタログ、権限、容量を確認し、変更承認を得てください。
-- db2 -stvf 00_tablespace.sql

-- 1. 業務DDL（01から07の順番を厳守）
-- db2 -stvf 01_masters.sql
-- db2 -stvf 02_products.sql
-- db2 -stvf 03_members.sql
-- db2 -stvf 04_orders.sql
-- db2 -stvf 05_coupons.sql
-- db2 -stvf 06_content.sql
-- db2 -stvf 07_other_business.sql

-- 2. Spring Batchメタデータ（既存履歴の移行方針を確認してから実行）
-- db2 -stvf 08_spring_batch_metadata.sql

-- 3. 特殊CHECK/式・通常インデックス候補（既存データ事前確認と採否承認後に実行）
-- 既存行が各CHECKを満たし、LOWER(email)重複がないことを確認してください。
-- db2 -stvf 09_special_checks_indexes.sql

-- 4. 隔離検証スキーマ限定のseed投入（本番データ厳禁）
-- 実行前に検証スキーマ限定・MERGE照合キーの重複・空テーブル状態を確認してください。
-- db2 -stvf ../seed/00_reference_data.sql
-- db2 -stvf ../seed/01_validation_data.sql

-- 90_restart_identity.sql は一括初期投入フローには含めません。
-- 実データロード後かつアプリケーション・バッチ再接続前に、対象スキーマと
-- migration-timeのMAX(id)+1をレビューして別途実行してください。
-- db2 -stvf 90_restart_identity.sql