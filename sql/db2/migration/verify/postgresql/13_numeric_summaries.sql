-- PostgreSQL read-only numeric summaries; compare as exact decimals.
BEGIN TRANSACTION READ ONLY;
-- coupons.discount_value precision=10, scale=2
SELECT COUNT(*) AS row_count, MIN("discount_value") AS min_value, MAX("discount_value") AS max_value, SUM("discount_value") AS sum_value FROM public."coupons";
-- coupons.min_purchase_amount precision=10, scale=2
SELECT COUNT(*) AS row_count, MIN("min_purchase_amount") AS min_value, MAX("min_purchase_amount") AS max_value, SUM("min_purchase_amount") AS sum_value FROM public."coupons";
-- order_items.unit_price precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("unit_price") AS min_value, MAX("unit_price") AS max_value, SUM("unit_price") AS sum_value FROM public."order_items";
-- order_items.line_subtotal precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("line_subtotal") AS min_value, MAX("line_subtotal") AS max_value, SUM("line_subtotal") AS sum_value FROM public."order_items";
-- order_items.line_tax_amount precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("line_tax_amount") AS min_value, MAX("line_tax_amount") AS max_value, SUM("line_tax_amount") AS sum_value FROM public."order_items";
-- order_items.line_total_amount precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("line_total_amount") AS min_value, MAX("line_total_amount") AS max_value, SUM("line_total_amount") AS sum_value FROM public."order_items";
-- order_items.assembly_fee precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("assembly_fee") AS min_value, MAX("assembly_fee") AS max_value, SUM("assembly_fee") AS sum_value FROM public."order_items";
-- orders.shipping_fee precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("shipping_fee") AS min_value, MAX("shipping_fee") AS max_value, SUM("shipping_fee") AS sum_value FROM public."orders";
-- orders.assembly_fee_total precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("assembly_fee_total") AS min_value, MAX("assembly_fee_total") AS max_value, SUM("assembly_fee_total") AS sum_value FROM public."orders";
-- orders.subtotal_amount precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("subtotal_amount") AS min_value, MAX("subtotal_amount") AS max_value, SUM("subtotal_amount") AS sum_value FROM public."orders";
-- orders.tax_amount precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("tax_amount") AS min_value, MAX("tax_amount") AS max_value, SUM("tax_amount") AS sum_value FROM public."orders";
-- orders.total_amount precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("total_amount") AS min_value, MAX("total_amount") AS max_value, SUM("total_amount") AS sum_value FROM public."orders";
-- orders.coupon_discount_amount precision=10, scale=2
SELECT COUNT(*) AS row_count, MIN("coupon_discount_amount") AS min_value, MAX("coupon_discount_amount") AS max_value, SUM("coupon_discount_amount") AS sum_value FROM public."orders";
-- product_variants.unit_price precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("unit_price") AS min_value, MAX("unit_price") AS max_value, SUM("unit_price") AS sum_value FROM public."product_variants";
-- products.assembly_fee precision=12, scale=0
SELECT COUNT(*) AS row_count, MIN("assembly_fee") AS min_value, MAX("assembly_fee") AS max_value, SUM("assembly_fee") AS sum_value FROM public."products";
-- recommended_related_products.score precision=10, scale=6
SELECT COUNT(*) AS row_count, MIN("score") AS min_value, MAX("score") AS max_value, SUM("score") AS sum_value FROM public."recommended_related_products";
-- tax_rates.tax_rate_percent precision=5, scale=2
SELECT COUNT(*) AS row_count, MIN("tax_rate_percent") AS min_value, MAX("tax_rate_percent") AS max_value, SUM("tax_rate_percent") AS sum_value FROM public."tax_rates";
ROLLBACK;
