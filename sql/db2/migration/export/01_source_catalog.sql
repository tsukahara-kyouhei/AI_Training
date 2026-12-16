-- Read-only inventory of PostgreSQL source columns and sequence definitions.
BEGIN TRANSACTION READ ONLY;

SELECT
    table_schema,
    table_name,
    ordinal_position,
    column_name,
    data_type,
    udt_schema,
    udt_name,
    domain_schema,
    domain_name,
    character_maximum_length,
    character_octet_length,
    numeric_precision,
    numeric_precision_radix,
    numeric_scale,
    datetime_precision,
    interval_type,
    interval_precision,
    is_nullable,
    column_default,
    is_identity,
    identity_generation,
    identity_start,
    identity_increment,
    identity_maximum,
    identity_minimum,
    identity_cycle,
    is_generated,
    generation_expression,
    collation_schema,
    collation_name
FROM information_schema.columns
WHERE table_schema = 'public'
ORDER BY table_schema, table_name, ordinal_position;

SELECT
    sequence_schema,
    sequence_name,
    owning_table_schema,
    owning_table_name,
    owning_column_name,
    CASE dependency_type
        WHEN 'a' THEN 'serial/owned'
        WHEN 'i' THEN 'identity'
        ELSE 'unowned'
    END AS dependency_type,
    start_value,
    increment_by,
    min_value,
    max_value,
    cache_size,
    cycle,
    last_value
FROM (
    SELECT
        sequence_namespace.nspname AS sequence_schema,
        sequence_relation.relname AS sequence_name,
        table_namespace.nspname AS owning_table_schema,
        table_relation.relname AS owning_table_name,
        owning_column.attname AS owning_column_name,
        sequence_dependency.deptype AS dependency_type,
        sequence_view.start_value,
        sequence_view.increment_by,
        sequence_view.min_value,
        sequence_view.max_value,
        sequence_view.cache_size,
        sequence_view.cycle,
        sequence_view.last_value
    FROM pg_catalog.pg_class AS sequence_relation
    JOIN pg_catalog.pg_namespace AS sequence_namespace
      ON sequence_namespace.oid = sequence_relation.relnamespace
    JOIN pg_catalog.pg_sequence AS sequence_definition
      ON sequence_definition.seqrelid = sequence_relation.oid
    LEFT JOIN pg_catalog.pg_depend AS sequence_dependency
      ON sequence_dependency.classid = 'pg_catalog.pg_class'::regclass
     AND sequence_dependency.objid = sequence_relation.oid
     AND sequence_dependency.refclassid = 'pg_catalog.pg_class'::regclass
     AND sequence_dependency.deptype IN ('a', 'i')
    LEFT JOIN pg_catalog.pg_class AS table_relation
      ON table_relation.oid = sequence_dependency.refobjid
    LEFT JOIN pg_catalog.pg_namespace AS table_namespace
      ON table_namespace.oid = table_relation.relnamespace
    LEFT JOIN pg_catalog.pg_attribute AS owning_column
      ON owning_column.attrelid = table_relation.oid
     AND owning_column.attnum = sequence_dependency.refobjsubid
     AND NOT owning_column.attisdropped
    LEFT JOIN pg_catalog.pg_sequences AS sequence_view
      ON sequence_view.schemaname = sequence_namespace.nspname
     AND sequence_view.sequencename = sequence_relation.relname
    WHERE sequence_namespace.nspname = 'public'
      AND sequence_relation.relkind = 'S'
) AS source_sequences
ORDER BY sequence_schema, sequence_name;

ROLLBACK;
