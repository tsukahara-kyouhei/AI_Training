-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.RECOMMENDED_RELATED_PRODUCTS (
    RECOMMENDATION_DATE,
    SOURCE_PRODUCT_ID,
    RANK,
    RECOMMENDED_PRODUCT_ID,
    SCORE,
    CREATED_AT,
    UPDATED_AT
) VALUES (
    ?,
    ?,
    ?,
    ?,
    ?,
    ?,
    ?
);
