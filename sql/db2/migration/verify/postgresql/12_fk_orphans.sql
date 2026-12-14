-- PostgreSQL 18.6 read-only FK orphan counts; MATCH SIMPLE null semantics.
BEGIN TRANSACTION READ ONLY;
SELECT 'batch_job_execution' AS child_table, 'fk_batch_job_execution_instance' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."batch_job_execution" c WHERE c."job_instance_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."batch_job_instance" p WHERE c."job_instance_id" = p."job_instance_id")
UNION ALL
SELECT 'batch_job_execution_context' AS child_table, 'fk_batch_job_execution_context_execution' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."batch_job_execution_context" c WHERE c."job_execution_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."batch_job_execution" p WHERE c."job_execution_id" = p."job_execution_id")
UNION ALL
SELECT 'batch_job_execution_params' AS child_table, 'fk_batch_job_execution_params_execution' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."batch_job_execution_params" c WHERE c."job_execution_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."batch_job_execution" p WHERE c."job_execution_id" = p."job_execution_id")
UNION ALL
SELECT 'batch_step_execution' AS child_table, 'fk_batch_step_execution_job' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."batch_step_execution" c WHERE c."job_execution_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."batch_job_execution" p WHERE c."job_execution_id" = p."job_execution_id")
UNION ALL
SELECT 'batch_step_execution_context' AS child_table, 'fk_batch_step_execution_context_step' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."batch_step_execution_context" c WHERE c."step_execution_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."batch_step_execution" p WHERE c."step_execution_id" = p."step_execution_id")
UNION ALL
SELECT 'inquiries' AS child_table, 'fk_inquiries_member' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."inquiries" c WHERE c."member_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."members" p WHERE c."member_id" = p."member_id")
UNION ALL
SELECT 'member_additional_addresses' AS child_table, 'fk_member_additional_addresses_member' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."member_additional_addresses" c WHERE c."member_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."members" p WHERE c."member_id" = p."member_id")
UNION ALL
SELECT 'member_coupon_usage' AS child_table, 'member_coupon_usage_coupon_id_fkey' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."member_coupon_usage" c WHERE c."coupon_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."coupons" p WHERE c."coupon_id" = p."coupon_id")
UNION ALL
SELECT 'member_favorites' AS child_table, 'fk_member_favorites_member' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."member_favorites" c WHERE c."member_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."members" p WHERE c."member_id" = p."member_id")
UNION ALL
SELECT 'member_favorites' AS child_table, 'fk_member_favorites_product' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."member_favorites" c WHERE c."product_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."products" p WHERE c."product_id" = p."product_id")
UNION ALL
SELECT 'order_items' AS child_table, 'fk_order_items_order' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."order_items" c WHERE c."order_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."orders" p WHERE c."order_id" = p."order_id")
UNION ALL
SELECT 'order_status_histories' AS child_table, 'fk_order_status_histories_order' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."order_status_histories" c WHERE c."order_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."orders" p WHERE c."order_id" = p."order_id")
UNION ALL
SELECT 'orders' AS child_table, 'fk_orders_member' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."orders" c WHERE c."member_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."members" p WHERE c."member_id" = p."member_id")
UNION ALL
SELECT 'popular_product_rankings' AS child_table, 'fk_popular_product_rankings_product' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."popular_product_rankings" c WHERE c."product_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."products" p WHERE c."product_id" = p."product_id")
UNION ALL
SELECT 'product_chair_attributes' AS child_table, 'fk_product_chair_attributes_function' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_chair_attributes" c WHERE c."function_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."chair_functions" p WHERE c."function_id" = p."function_id")
UNION ALL
SELECT 'product_chair_attributes' AS child_table, 'fk_product_chair_attributes_material' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_chair_attributes" c WHERE c."material_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."chair_materials" p WHERE c."material_id" = p."material_id")
UNION ALL
SELECT 'product_chair_attributes' AS child_table, 'fk_product_chair_attributes_product' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_chair_attributes" c WHERE c."product_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."products" p WHERE c."product_id" = p."product_id")
UNION ALL
SELECT 'product_chair_attributes' AS child_table, 'fk_product_chair_attributes_taste' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_chair_attributes" c WHERE c."taste_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."chair_tastes" p WHERE c."taste_id" = p."taste_id")
UNION ALL
SELECT 'product_desk_attributes' AS child_table, 'fk_product_desk_attributes_product' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_desk_attributes" c WHERE c."product_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."products" p WHERE c."product_id" = p."product_id")
UNION ALL
SELECT 'product_desk_attributes' AS child_table, 'fk_product_desk_attributes_taste' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_desk_attributes" c WHERE c."taste_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."desk_tastes" p WHERE c."taste_id" = p."taste_id")
UNION ALL
SELECT 'product_desk_attributes' AS child_table, 'fk_product_desk_attributes_top_shape' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_desk_attributes" c WHERE c."top_shape_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."desk_top_shapes" p WHERE c."top_shape_id" = p."top_shape_id")
UNION ALL
SELECT 'product_review' AS child_table, 'fk_product_review_member' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_review" c WHERE c."member_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."members" p WHERE c."member_id" = p."member_id")
UNION ALL
SELECT 'product_review' AS child_table, 'fk_product_review_product' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_review" c WHERE c."product_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."products" p WHERE c."product_id" = p."product_id")
UNION ALL
SELECT 'product_storage_attributes' AS child_table, 'fk_product_storage_attributes_product' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_storage_attributes" c WHERE c."product_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."products" p WHERE c."product_id" = p."product_id")
UNION ALL
SELECT 'product_storage_attributes' AS child_table, 'fk_product_storage_attributes_taste' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_storage_attributes" c WHERE c."taste_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."storage_tastes" p WHERE c."taste_id" = p."taste_id")
UNION ALL
SELECT 'product_storage_attributes' AS child_table, 'fk_product_storage_attributes_usage' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_storage_attributes" c WHERE c."usage_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."storage_usages" p WHERE c."usage_id" = p."usage_id")
UNION ALL
SELECT 'product_variants' AS child_table, 'fk_product_variants_color' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_variants" c WHERE c."color_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."colors" p WHERE c."color_id" = p."color_id")
UNION ALL
SELECT 'product_variants' AS child_table, 'fk_product_variants_product' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."product_variants" c WHERE c."product_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."products" p WHERE c."product_id" = p."product_id")
UNION ALL
SELECT 'recommended_related_products' AS child_table, 'fk_recommended_related_products_source' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."recommended_related_products" c WHERE c."source_product_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."products" p WHERE c."source_product_id" = p."product_id")
UNION ALL
SELECT 'recommended_related_products' AS child_table, 'fk_recommended_related_products_target' AS constraint_name, COUNT(*)::bigint AS orphan_rows FROM public."recommended_related_products" c WHERE c."recommended_product_id" IS NOT NULL AND NOT EXISTS (SELECT 1 FROM public."products" p WHERE c."recommended_product_id" = p."product_id")
ORDER BY child_table, constraint_name;
ROLLBACK;
