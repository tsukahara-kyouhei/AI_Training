-- Read-only inventory of source columns and sequence definitions.
BEGIN TRANSACTION READ ONLY;
SELECT table_name, ordinal_position, column_name, data_type, character_maximum_length, numeric_precision, numeric_scale, is_nullable, column_default, is_identity, identity_generation, datetime_precision FROM information_schema.columns WHERE table_schema='public' ORDER BY table_name, ordinal_position;
SELECT schemaname, sequencename, start_value, increment_by, max_value, min_value, cache_size, cycle, last_value FROM pg_sequences WHERE schemaname='public' ORDER BY sequencename;
ROLLBACK;
