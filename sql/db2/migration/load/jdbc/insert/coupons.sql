-- JDBC PreparedStatement template only; not a Db2 CLP script.
-- Replace <TARGET_SCHEMA> only after schema approval. Bind SQL NULL using target JDBC types.
-- Includes source identity/serial values; target BY DEFAULT behavior is not yet verified by JCC.
INSERT INTO <TARGET_SCHEMA>.COUPONS (
    COUPON_ID,
    COUPON_CODE,
    DISCOUNT_TYPE,
    DISCOUNT_VALUE,
    VALID_FROM,
    VALID_TO,
    MIN_PURCHASE_AMOUNT,
    USAGE_LIMIT,
    IS_ACTIVE,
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
    ?
);
