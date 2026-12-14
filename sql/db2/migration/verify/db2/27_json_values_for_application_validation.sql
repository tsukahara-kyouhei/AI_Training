-- Db2 read-only retrieval only; parse returned non-NULL JSON text with the approved Java JSON parser.
-- Do not assume a Db2 JSON predicate until verified on Db2 LUW 12.1.5.0.
SELECT PAYMENT_INSTRUCTION FROM <TARGET_SCHEMA>.ORDERS WHERE PAYMENT_INSTRUCTION IS NOT NULL;
