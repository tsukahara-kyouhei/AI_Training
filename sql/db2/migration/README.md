# STEP4 Migration assets (design/templates only)

## Scope and provenance
- 34 tables / 311 columns: 28 business tables and 6 Spring Batch tables.
- Source: PostgreSQL 18.6 development database `office_order` / `public`, queried read-only on 2026-12-07; exact development count is 299 rows. This is not a production estimate.
- Destination: Db2 Community Edition LUW 12.1.5.0 / `OFFICEOR`. The approved migration schema is still a placeholder.
- Table and column inventory was read from the latest original-workspace `データ移行方式設計書.xlsx` and `テーブル定義書.xlsx`; all 311 documented names matched the live PostgreSQL catalog. Sequence mappings were loaded from the latest revised identity sheet (21 business IDs + 3 Batch sequences).
- Nothing here was executed against Db2; no data was inserted; no existing source SQL, DDL, Java, or workbook was edited.

## PostgreSQL extraction
- `export\tables\<table>.sql` are standalone SELECT-only queries with explicit column lists. The ordered key is the primary key; the Batch parameter table without a PK orders by all columns (duplicate full rows remain indistinguishable).
- `export\01_export_all.psql` is the coherent CSV export wrapper. It uses one `REPEATABLE READ READ ONLY` transaction, pins text output to UTC and ISO YMD, and uses UTF-8 CSV with comma delimiter, quote/escape `"`, header, and the unquoted `\N` null marker. CSV quoting preserves non-NULL empty string as `""`.
- `\copy` is a psql client meta-command that writes local files. It is not a server-side database write. The relative `data` directory must exist from current working directory. If running from `sql\migration\step4\export`, create its `data` subdirectory and use `psql -X -v ON_ERROR_STOP=1 -d office_order -f .\01_export_all.psql`. Resolve connection, output path, access controls and encryption outside this asset; do not put credentials in the command or files.
- The psql script sets export session timezone UTC; TIMESTAMPTZ output is UTC and original offset is not preserved. TIMESTAMP WITHOUT TIME ZONE is not converted. JSONB is emitted as textual JSON; this is not a Db2 JSON feature conversion.
- `export\00_source_counts.sql` and `01_source_catalog.sql` are read-only SQL, separate from psql CSV export.

## Db2 load templates
- `load\jdbc\insert\<table>.sql` contains explicit-column JDBC PreparedStatement with `?` markers. It is not executable by Db2 CLP.
- `<TARGET_SCHEMA>` is unresolved. Target DDL/JCC version and binding rules need approval. The templates include source identity/serial values and rely on candidate Db2 BY DEFAULT behavior, not yet tested by JCC.
- Bind SQL NULL with `setNull(index, targetSqlType)`; keep empty string separate. Do not silently truncate overlength values.
- `load\identity\90_restart_candidates.sql` is non-runnable with placeholders. Non-empty restart candidate is target MAX(id)+1; empty table uses approved START value. Review and test only in isolated Db2 after the load plan.
- The revised source-to-target mapping of 21 business IDs and 3 Spring Batch sequences is listed in `docs\db\データ型変換仕様書.xlsx` / `採番・Sequence`.
- Never query `NEXT VALUE FOR` merely to inspect production sequence state; it advances state. The target checks read catalog attributes and MAX only.

## Transformations / unresolved rules
- Numeric values map without rounding to same precision/scale DECIMAL candidates. Overflow or excess scale is a hard error.
- SQL NULL stays NULL; empty string and trailing spaces stay distinct. CSV parser recognizes only the unquoted `\N` marker as NULL.
- PostgreSQL TEXT and JSONB target DDL choices remain provisional. `product_review.body` and `orders.payment_instruction` have no development rows; do not treat 4000 as confirmed business maximum.
- TIMESTAMPTZ is proposed UTC normalization then Db2 TIMESTAMP(6); source offsets are not retained. Verify Java/JCC and session timezone before production.
- Eight Spring Batch timestamps differ: PostgreSQL 18.6 catalog precision 6 while the documented/Db2 Batch candidate is 9; resolve before finalizing.
- Db2 special CHECK/index candidates, tablespaces and Batch DDL are not presumed integrated or verified. Known CHECK gap is 11 regex checks plus JSON-object check.

## Verification
- PostgreSQL scripts are read-only and wrapped in `BEGIN ... READ ONLY` / `ROLLBACK`.
- Db2 files under `verify\db2` are SELECT-only templates; replace `<TARGET_SCHEMA>` first and verify syntax on Db2 LUW 12.1.5.0.
- `verify\db2\rows\<table>.sql` retrieves target rows by explicit column list, ordered by PK where present. It uses uppercase unquoted Db2 identifiers to match the candidate DDL. Compare typed values against the PostgreSQL extraction query. `batch_job_execution_params` has no PK, so row order is unstable; compare as a multiset including duplicate multiplicity or use an approved staging ordinal.
- Compare counts, NULL counts, PK duplicate groups, FK orphan counts, numeric summaries and row values. Row-level values need a cross-database comparator using canonical key + typed values; direct cross-server SQL connectivity is not assumed.
- The typed comparator must preserve SQL NULL vs empty string vs trailing spaces, compare NUMERIC as exact decimals, TIMESTAMPTZ as UTC instants at approved precision, TIMESTAMP WITHOUT TIME ZONE as local date-time, and JSON structurally (not by raw JSON text alone).
- JSON target validation is retrieved as text for application-side parsing because target JSON SQL capability is unverified.
- Next-value tests consume state. Run only in isolated validation schema, not during read-only production verification.

## Safe execution boundary
These assets are preparation only. This task did not run extraction, Db2 DDL, Db2 INSERT, identity restart, or application ETL. Do not use templates until DDL integration, target schema, data retention rules, and Db2/JCC tests are approved.