-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.PRODUCTS (
    PRODUCT_ID,
    PRODUCT_NAME,
    CATEGORY_ID,
    DESCRIPTION,
    ASSEMBLY_AVAILABLE,
    ASSEMBLY_FEE,
    HAS_VARIATION,
    VARIATION_GROUP_ID,
    VARIATION_NAME,
    SALE_START_AT,
    SALE_END_AT,
    CREATED_AT,
    UPDATED_AT
) VALUES (
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?
);
