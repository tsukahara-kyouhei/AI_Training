-- Read-only SELECT for order_items.
BEGIN TRANSACTION READ ONLY;
SELECT "order_item_id", "order_id", "product_code", "product_name", "color_name", "unit_price", "quantity", "line_subtotal", "line_tax_amount", "line_total_amount", "assembly_available", "assembly_fee", "created_at", "updated_at"
FROM public."order_items"
ORDER BY "order_item_id";
ROLLBACK;
