-- PostgreSQL 18.6 read-only NULL counts for 311 columns.
BEGIN TRANSACTION READ ONLY;
SELECT 'desk_top_shapes' AS table_name, 'top_shape_id' AS column_name, COUNT(*) FILTER (WHERE "top_shape_id" IS NULL)::bigint AS null_count FROM public."desk_top_shapes"
UNION ALL
SELECT 'desk_top_shapes' AS table_name, 'display_name' AS column_name, COUNT(*) FILTER (WHERE "display_name" IS NULL)::bigint AS null_count FROM public."desk_top_shapes"
UNION ALL
SELECT 'desk_top_shapes' AS table_name, 'sort_order' AS column_name, COUNT(*) FILTER (WHERE "sort_order" IS NULL)::bigint AS null_count FROM public."desk_top_shapes"
UNION ALL
SELECT 'desk_top_shapes' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."desk_top_shapes"
UNION ALL
SELECT 'desk_top_shapes' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."desk_top_shapes"
UNION ALL
SELECT 'desk_top_shapes' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."desk_top_shapes"
UNION ALL
SELECT 'desk_tastes' AS table_name, 'taste_id' AS column_name, COUNT(*) FILTER (WHERE "taste_id" IS NULL)::bigint AS null_count FROM public."desk_tastes"
UNION ALL
SELECT 'desk_tastes' AS table_name, 'display_name' AS column_name, COUNT(*) FILTER (WHERE "display_name" IS NULL)::bigint AS null_count FROM public."desk_tastes"
UNION ALL
SELECT 'desk_tastes' AS table_name, 'sort_order' AS column_name, COUNT(*) FILTER (WHERE "sort_order" IS NULL)::bigint AS null_count FROM public."desk_tastes"
UNION ALL
SELECT 'desk_tastes' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."desk_tastes"
UNION ALL
SELECT 'desk_tastes' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."desk_tastes"
UNION ALL
SELECT 'desk_tastes' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."desk_tastes"
UNION ALL
SELECT 'chair_functions' AS table_name, 'function_id' AS column_name, COUNT(*) FILTER (WHERE "function_id" IS NULL)::bigint AS null_count FROM public."chair_functions"
UNION ALL
SELECT 'chair_functions' AS table_name, 'display_name' AS column_name, COUNT(*) FILTER (WHERE "display_name" IS NULL)::bigint AS null_count FROM public."chair_functions"
UNION ALL
SELECT 'chair_functions' AS table_name, 'sort_order' AS column_name, COUNT(*) FILTER (WHERE "sort_order" IS NULL)::bigint AS null_count FROM public."chair_functions"
UNION ALL
SELECT 'chair_functions' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."chair_functions"
UNION ALL
SELECT 'chair_functions' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."chair_functions"
UNION ALL
SELECT 'chair_functions' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."chair_functions"
UNION ALL
SELECT 'chair_materials' AS table_name, 'material_id' AS column_name, COUNT(*) FILTER (WHERE "material_id" IS NULL)::bigint AS null_count FROM public."chair_materials"
UNION ALL
SELECT 'chair_materials' AS table_name, 'display_name' AS column_name, COUNT(*) FILTER (WHERE "display_name" IS NULL)::bigint AS null_count FROM public."chair_materials"
UNION ALL
SELECT 'chair_materials' AS table_name, 'sort_order' AS column_name, COUNT(*) FILTER (WHERE "sort_order" IS NULL)::bigint AS null_count FROM public."chair_materials"
UNION ALL
SELECT 'chair_materials' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."chair_materials"
UNION ALL
SELECT 'chair_materials' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."chair_materials"
UNION ALL
SELECT 'chair_materials' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."chair_materials"
UNION ALL
SELECT 'chair_tastes' AS table_name, 'taste_id' AS column_name, COUNT(*) FILTER (WHERE "taste_id" IS NULL)::bigint AS null_count FROM public."chair_tastes"
UNION ALL
SELECT 'chair_tastes' AS table_name, 'display_name' AS column_name, COUNT(*) FILTER (WHERE "display_name" IS NULL)::bigint AS null_count FROM public."chair_tastes"
UNION ALL
SELECT 'chair_tastes' AS table_name, 'sort_order' AS column_name, COUNT(*) FILTER (WHERE "sort_order" IS NULL)::bigint AS null_count FROM public."chair_tastes"
UNION ALL
SELECT 'chair_tastes' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."chair_tastes"
UNION ALL
SELECT 'chair_tastes' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."chair_tastes"
UNION ALL
SELECT 'chair_tastes' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."chair_tastes"
UNION ALL
SELECT 'storage_usages' AS table_name, 'usage_id' AS column_name, COUNT(*) FILTER (WHERE "usage_id" IS NULL)::bigint AS null_count FROM public."storage_usages"
UNION ALL
SELECT 'storage_usages' AS table_name, 'display_name' AS column_name, COUNT(*) FILTER (WHERE "display_name" IS NULL)::bigint AS null_count FROM public."storage_usages"
UNION ALL
SELECT 'storage_usages' AS table_name, 'sort_order' AS column_name, COUNT(*) FILTER (WHERE "sort_order" IS NULL)::bigint AS null_count FROM public."storage_usages"
UNION ALL
SELECT 'storage_usages' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."storage_usages"
UNION ALL
SELECT 'storage_usages' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."storage_usages"
UNION ALL
SELECT 'storage_usages' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."storage_usages"
UNION ALL
SELECT 'storage_tastes' AS table_name, 'taste_id' AS column_name, COUNT(*) FILTER (WHERE "taste_id" IS NULL)::bigint AS null_count FROM public."storage_tastes"
UNION ALL
SELECT 'storage_tastes' AS table_name, 'display_name' AS column_name, COUNT(*) FILTER (WHERE "display_name" IS NULL)::bigint AS null_count FROM public."storage_tastes"
UNION ALL
SELECT 'storage_tastes' AS table_name, 'sort_order' AS column_name, COUNT(*) FILTER (WHERE "sort_order" IS NULL)::bigint AS null_count FROM public."storage_tastes"
UNION ALL
SELECT 'storage_tastes' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."storage_tastes"
UNION ALL
SELECT 'storage_tastes' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."storage_tastes"
UNION ALL
SELECT 'storage_tastes' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."storage_tastes"
UNION ALL
SELECT 'colors' AS table_name, 'color_id' AS column_name, COUNT(*) FILTER (WHERE "color_id" IS NULL)::bigint AS null_count FROM public."colors"
UNION ALL
SELECT 'colors' AS table_name, 'color_name' AS column_name, COUNT(*) FILTER (WHERE "color_name" IS NULL)::bigint AS null_count FROM public."colors"
UNION ALL
SELECT 'colors' AS table_name, 'color_code' AS column_name, COUNT(*) FILTER (WHERE "color_code" IS NULL)::bigint AS null_count FROM public."colors"
UNION ALL
SELECT 'colors' AS table_name, 'swatch_type' AS column_name, COUNT(*) FILTER (WHERE "swatch_type" IS NULL)::bigint AS null_count FROM public."colors"
UNION ALL
SELECT 'colors' AS table_name, 'sort_order' AS column_name, COUNT(*) FILTER (WHERE "sort_order" IS NULL)::bigint AS null_count FROM public."colors"
UNION ALL
SELECT 'colors' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."colors"
UNION ALL
SELECT 'colors' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."colors"
UNION ALL
SELECT 'colors' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."colors"
UNION ALL
SELECT 'products' AS table_name, 'product_id' AS column_name, COUNT(*) FILTER (WHERE "product_id" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'product_name' AS column_name, COUNT(*) FILTER (WHERE "product_name" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'category_id' AS column_name, COUNT(*) FILTER (WHERE "category_id" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'description' AS column_name, COUNT(*) FILTER (WHERE "description" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'assembly_available' AS column_name, COUNT(*) FILTER (WHERE "assembly_available" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'assembly_fee' AS column_name, COUNT(*) FILTER (WHERE "assembly_fee" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'has_variation' AS column_name, COUNT(*) FILTER (WHERE "has_variation" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'variation_group_id' AS column_name, COUNT(*) FILTER (WHERE "variation_group_id" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'variation_name' AS column_name, COUNT(*) FILTER (WHERE "variation_name" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'sale_start_at' AS column_name, COUNT(*) FILTER (WHERE "sale_start_at" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'sale_end_at' AS column_name, COUNT(*) FILTER (WHERE "sale_end_at" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'products' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."products"
UNION ALL
SELECT 'product_variants' AS table_name, 'product_variant_id' AS column_name, COUNT(*) FILTER (WHERE "product_variant_id" IS NULL)::bigint AS null_count FROM public."product_variants"
UNION ALL
SELECT 'product_variants' AS table_name, 'product_id' AS column_name, COUNT(*) FILTER (WHERE "product_id" IS NULL)::bigint AS null_count FROM public."product_variants"
UNION ALL
SELECT 'product_variants' AS table_name, 'product_code' AS column_name, COUNT(*) FILTER (WHERE "product_code" IS NULL)::bigint AS null_count FROM public."product_variants"
UNION ALL
SELECT 'product_variants' AS table_name, 'color_id' AS column_name, COUNT(*) FILTER (WHERE "color_id" IS NULL)::bigint AS null_count FROM public."product_variants"
UNION ALL
SELECT 'product_variants' AS table_name, 'unit_price' AS column_name, COUNT(*) FILTER (WHERE "unit_price" IS NULL)::bigint AS null_count FROM public."product_variants"
UNION ALL
SELECT 'product_variants' AS table_name, 'stock_quantity' AS column_name, COUNT(*) FILTER (WHERE "stock_quantity" IS NULL)::bigint AS null_count FROM public."product_variants"
UNION ALL
SELECT 'product_variants' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."product_variants"
UNION ALL
SELECT 'product_variants' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."product_variants"
UNION ALL
SELECT 'product_desk_attributes' AS table_name, 'product_id' AS column_name, COUNT(*) FILTER (WHERE "product_id" IS NULL)::bigint AS null_count FROM public."product_desk_attributes"
UNION ALL
SELECT 'product_desk_attributes' AS table_name, 'top_shape_id' AS column_name, COUNT(*) FILTER (WHERE "top_shape_id" IS NULL)::bigint AS null_count FROM public."product_desk_attributes"
UNION ALL
SELECT 'product_desk_attributes' AS table_name, 'width_mm' AS column_name, COUNT(*) FILTER (WHERE "width_mm" IS NULL)::bigint AS null_count FROM public."product_desk_attributes"
UNION ALL
SELECT 'product_desk_attributes' AS table_name, 'depth_mm' AS column_name, COUNT(*) FILTER (WHERE "depth_mm" IS NULL)::bigint AS null_count FROM public."product_desk_attributes"
UNION ALL
SELECT 'product_desk_attributes' AS table_name, 'height_mm' AS column_name, COUNT(*) FILTER (WHERE "height_mm" IS NULL)::bigint AS null_count FROM public."product_desk_attributes"
UNION ALL
SELECT 'product_desk_attributes' AS table_name, 'taste_id' AS column_name, COUNT(*) FILTER (WHERE "taste_id" IS NULL)::bigint AS null_count FROM public."product_desk_attributes"
UNION ALL
SELECT 'product_desk_attributes' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."product_desk_attributes"
UNION ALL
SELECT 'product_desk_attributes' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."product_desk_attributes"
UNION ALL
SELECT 'product_chair_attributes' AS table_name, 'product_id' AS column_name, COUNT(*) FILTER (WHERE "product_id" IS NULL)::bigint AS null_count FROM public."product_chair_attributes"
UNION ALL
SELECT 'product_chair_attributes' AS table_name, 'function_id' AS column_name, COUNT(*) FILTER (WHERE "function_id" IS NULL)::bigint AS null_count FROM public."product_chair_attributes"
UNION ALL
SELECT 'product_chair_attributes' AS table_name, 'material_id' AS column_name, COUNT(*) FILTER (WHERE "material_id" IS NULL)::bigint AS null_count FROM public."product_chair_attributes"
UNION ALL
SELECT 'product_chair_attributes' AS table_name, 'taste_id' AS column_name, COUNT(*) FILTER (WHERE "taste_id" IS NULL)::bigint AS null_count FROM public."product_chair_attributes"
UNION ALL
SELECT 'product_chair_attributes' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."product_chair_attributes"
UNION ALL
SELECT 'product_chair_attributes' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."product_chair_attributes"
UNION ALL
SELECT 'product_storage_attributes' AS table_name, 'product_id' AS column_name, COUNT(*) FILTER (WHERE "product_id" IS NULL)::bigint AS null_count FROM public."product_storage_attributes"
UNION ALL
SELECT 'product_storage_attributes' AS table_name, 'usage_id' AS column_name, COUNT(*) FILTER (WHERE "usage_id" IS NULL)::bigint AS null_count FROM public."product_storage_attributes"
UNION ALL
SELECT 'product_storage_attributes' AS table_name, 'taste_id' AS column_name, COUNT(*) FILTER (WHERE "taste_id" IS NULL)::bigint AS null_count FROM public."product_storage_attributes"
UNION ALL
SELECT 'product_storage_attributes' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."product_storage_attributes"
UNION ALL
SELECT 'product_storage_attributes' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."product_storage_attributes"
UNION ALL
SELECT 'members' AS table_name, 'member_id' AS column_name, COUNT(*) FILTER (WHERE "member_id" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'personal_or_corporate' AS column_name, COUNT(*) FILTER (WHERE "personal_or_corporate" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'last_name' AS column_name, COUNT(*) FILTER (WHERE "last_name" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'first_name' AS column_name, COUNT(*) FILTER (WHERE "first_name" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'last_name_kana' AS column_name, COUNT(*) FILTER (WHERE "last_name_kana" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'first_name_kana' AS column_name, COUNT(*) FILTER (WHERE "first_name_kana" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'company_name' AS column_name, COUNT(*) FILTER (WHERE "company_name" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'department_name' AS column_name, COUNT(*) FILTER (WHERE "department_name" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'email' AS column_name, COUNT(*) FILTER (WHERE "email" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'gender' AS column_name, COUNT(*) FILTER (WHERE "gender" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'anniversary_date' AS column_name, COUNT(*) FILTER (WHERE "anniversary_date" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'password_hash' AS column_name, COUNT(*) FILTER (WHERE "password_hash" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'newsletter_opt_in' AS column_name, COUNT(*) FILTER (WHERE "newsletter_opt_in" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'postal_code' AS column_name, COUNT(*) FILTER (WHERE "postal_code" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'prefecture' AS column_name, COUNT(*) FILTER (WHERE "prefecture" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'city' AS column_name, COUNT(*) FILTER (WHERE "city" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'address_line' AS column_name, COUNT(*) FILTER (WHERE "address_line" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'delivery_floor' AS column_name, COUNT(*) FILTER (WHERE "delivery_floor" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'has_elevator' AS column_name, COUNT(*) FILTER (WHERE "has_elevator" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'daytime_phone' AS column_name, COUNT(*) FILTER (WHERE "daytime_phone" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'fax' AS column_name, COUNT(*) FILTER (WHERE "fax" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'member_status' AS column_name, COUNT(*) FILTER (WHERE "member_status" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'withdrawn_at' AS column_name, COUNT(*) FILTER (WHERE "withdrawn_at" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'members' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."members"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'member_address_id' AS column_name, COUNT(*) FILTER (WHERE "member_address_id" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'member_id' AS column_name, COUNT(*) FILTER (WHERE "member_id" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'last_name' AS column_name, COUNT(*) FILTER (WHERE "last_name" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'first_name' AS column_name, COUNT(*) FILTER (WHERE "first_name" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'last_name_kana' AS column_name, COUNT(*) FILTER (WHERE "last_name_kana" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'first_name_kana' AS column_name, COUNT(*) FILTER (WHERE "first_name_kana" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'company_name' AS column_name, COUNT(*) FILTER (WHERE "company_name" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'department_name' AS column_name, COUNT(*) FILTER (WHERE "department_name" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'postal_code' AS column_name, COUNT(*) FILTER (WHERE "postal_code" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'prefecture' AS column_name, COUNT(*) FILTER (WHERE "prefecture" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'city' AS column_name, COUNT(*) FILTER (WHERE "city" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'address_line' AS column_name, COUNT(*) FILTER (WHERE "address_line" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'delivery_floor' AS column_name, COUNT(*) FILTER (WHERE "delivery_floor" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'has_elevator' AS column_name, COUNT(*) FILTER (WHERE "has_elevator" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'daytime_phone' AS column_name, COUNT(*) FILTER (WHERE "daytime_phone" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'fax' AS column_name, COUNT(*) FILTER (WHERE "fax" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'member_additional_addresses' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."member_additional_addresses"
UNION ALL
SELECT 'product_review' AS table_name, 'review_id' AS column_name, COUNT(*) FILTER (WHERE "review_id" IS NULL)::bigint AS null_count FROM public."product_review"
UNION ALL
SELECT 'product_review' AS table_name, 'member_id' AS column_name, COUNT(*) FILTER (WHERE "member_id" IS NULL)::bigint AS null_count FROM public."product_review"
UNION ALL
SELECT 'product_review' AS table_name, 'product_id' AS column_name, COUNT(*) FILTER (WHERE "product_id" IS NULL)::bigint AS null_count FROM public."product_review"
UNION ALL
SELECT 'product_review' AS table_name, 'rating' AS column_name, COUNT(*) FILTER (WHERE "rating" IS NULL)::bigint AS null_count FROM public."product_review"
UNION ALL
SELECT 'product_review' AS table_name, 'title' AS column_name, COUNT(*) FILTER (WHERE "title" IS NULL)::bigint AS null_count FROM public."product_review"
UNION ALL
SELECT 'product_review' AS table_name, 'body' AS column_name, COUNT(*) FILTER (WHERE "body" IS NULL)::bigint AS null_count FROM public."product_review"
UNION ALL
SELECT 'product_review' AS table_name, 'published' AS column_name, COUNT(*) FILTER (WHERE "published" IS NULL)::bigint AS null_count FROM public."product_review"
UNION ALL
SELECT 'product_review' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."product_review"
UNION ALL
SELECT 'product_review' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."product_review"
UNION ALL
SELECT 'inquiries' AS table_name, 'inquiry_id' AS column_name, COUNT(*) FILTER (WHERE "inquiry_id" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'member_id' AS column_name, COUNT(*) FILTER (WHERE "member_id" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'company_name' AS column_name, COUNT(*) FILTER (WHERE "company_name" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'department_name' AS column_name, COUNT(*) FILTER (WHERE "department_name" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'last_name' AS column_name, COUNT(*) FILTER (WHERE "last_name" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'first_name' AS column_name, COUNT(*) FILTER (WHERE "first_name" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'email' AS column_name, COUNT(*) FILTER (WHERE "email" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'phone' AS column_name, COUNT(*) FILTER (WHERE "phone" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'inquiry_type' AS column_name, COUNT(*) FILTER (WHERE "inquiry_type" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'order_phase' AS column_name, COUNT(*) FILTER (WHERE "order_phase" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'product_name' AS column_name, COUNT(*) FILTER (WHERE "product_name" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'product_code' AS column_name, COUNT(*) FILTER (WHERE "product_code" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'message' AS column_name, COUNT(*) FILTER (WHERE "message" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'inquiries' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."inquiries"
UNION ALL
SELECT 'announcements' AS table_name, 'announcement_id' AS column_name, COUNT(*) FILTER (WHERE "announcement_id" IS NULL)::bigint AS null_count FROM public."announcements"
UNION ALL
SELECT 'announcements' AS table_name, 'title' AS column_name, COUNT(*) FILTER (WHERE "title" IS NULL)::bigint AS null_count FROM public."announcements"
UNION ALL
SELECT 'announcements' AS table_name, 'summary' AS column_name, COUNT(*) FILTER (WHERE "summary" IS NULL)::bigint AS null_count FROM public."announcements"
UNION ALL
SELECT 'announcements' AS table_name, 'body' AS column_name, COUNT(*) FILTER (WHERE "body" IS NULL)::bigint AS null_count FROM public."announcements"
UNION ALL
SELECT 'announcements' AS table_name, 'published_start_at' AS column_name, COUNT(*) FILTER (WHERE "published_start_at" IS NULL)::bigint AS null_count FROM public."announcements"
UNION ALL
SELECT 'announcements' AS table_name, 'published_end_at' AS column_name, COUNT(*) FILTER (WHERE "published_end_at" IS NULL)::bigint AS null_count FROM public."announcements"
UNION ALL
SELECT 'announcements' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."announcements"
UNION ALL
SELECT 'announcements' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."announcements"
UNION ALL
SELECT 'announcements' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."announcements"
UNION ALL
SELECT 'tax_rates' AS table_name, 'tax_rate_id' AS column_name, COUNT(*) FILTER (WHERE "tax_rate_id" IS NULL)::bigint AS null_count FROM public."tax_rates"
UNION ALL
SELECT 'tax_rates' AS table_name, 'tax_rate_percent' AS column_name, COUNT(*) FILTER (WHERE "tax_rate_percent" IS NULL)::bigint AS null_count FROM public."tax_rates"
UNION ALL
SELECT 'tax_rates' AS table_name, 'effective_start_at' AS column_name, COUNT(*) FILTER (WHERE "effective_start_at" IS NULL)::bigint AS null_count FROM public."tax_rates"
UNION ALL
SELECT 'tax_rates' AS table_name, 'effective_end_at' AS column_name, COUNT(*) FILTER (WHERE "effective_end_at" IS NULL)::bigint AS null_count FROM public."tax_rates"
UNION ALL
SELECT 'tax_rates' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."tax_rates"
UNION ALL
SELECT 'tax_rates' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."tax_rates"
UNION ALL
SELECT 'tax_rates' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."tax_rates"
UNION ALL
SELECT 'popular_product_rankings' AS table_name, 'ranking_date' AS column_name, COUNT(*) FILTER (WHERE "ranking_date" IS NULL)::bigint AS null_count FROM public."popular_product_rankings"
UNION ALL
SELECT 'popular_product_rankings' AS table_name, 'rank' AS column_name, COUNT(*) FILTER (WHERE "rank" IS NULL)::bigint AS null_count FROM public."popular_product_rankings"
UNION ALL
SELECT 'popular_product_rankings' AS table_name, 'product_id' AS column_name, COUNT(*) FILTER (WHERE "product_id" IS NULL)::bigint AS null_count FROM public."popular_product_rankings"
UNION ALL
SELECT 'popular_product_rankings' AS table_name, 'sold_quantity_1m' AS column_name, COUNT(*) FILTER (WHERE "sold_quantity_1m" IS NULL)::bigint AS null_count FROM public."popular_product_rankings"
UNION ALL
SELECT 'popular_product_rankings' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."popular_product_rankings"
UNION ALL
SELECT 'popular_product_rankings' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."popular_product_rankings"
UNION ALL
SELECT 'recommended_related_products' AS table_name, 'recommendation_date' AS column_name, COUNT(*) FILTER (WHERE "recommendation_date" IS NULL)::bigint AS null_count FROM public."recommended_related_products"
UNION ALL
SELECT 'recommended_related_products' AS table_name, 'source_product_id' AS column_name, COUNT(*) FILTER (WHERE "source_product_id" IS NULL)::bigint AS null_count FROM public."recommended_related_products"
UNION ALL
SELECT 'recommended_related_products' AS table_name, 'rank' AS column_name, COUNT(*) FILTER (WHERE "rank" IS NULL)::bigint AS null_count FROM public."recommended_related_products"
UNION ALL
SELECT 'recommended_related_products' AS table_name, 'recommended_product_id' AS column_name, COUNT(*) FILTER (WHERE "recommended_product_id" IS NULL)::bigint AS null_count FROM public."recommended_related_products"
UNION ALL
SELECT 'recommended_related_products' AS table_name, 'score' AS column_name, COUNT(*) FILTER (WHERE "score" IS NULL)::bigint AS null_count FROM public."recommended_related_products"
UNION ALL
SELECT 'recommended_related_products' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."recommended_related_products"
UNION ALL
SELECT 'recommended_related_products' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."recommended_related_products"
UNION ALL
SELECT 'coupons' AS table_name, 'coupon_id' AS column_name, COUNT(*) FILTER (WHERE "coupon_id" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'coupon_code' AS column_name, COUNT(*) FILTER (WHERE "coupon_code" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'discount_type' AS column_name, COUNT(*) FILTER (WHERE "discount_type" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'discount_value' AS column_name, COUNT(*) FILTER (WHERE "discount_value" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'valid_from' AS column_name, COUNT(*) FILTER (WHERE "valid_from" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'valid_to' AS column_name, COUNT(*) FILTER (WHERE "valid_to" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'min_purchase_amount' AS column_name, COUNT(*) FILTER (WHERE "min_purchase_amount" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'usage_limit' AS column_name, COUNT(*) FILTER (WHERE "usage_limit" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'is_active' AS column_name, COUNT(*) FILTER (WHERE "is_active" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'coupons' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."coupons"
UNION ALL
SELECT 'member_coupon_usage' AS table_name, 'usage_id' AS column_name, COUNT(*) FILTER (WHERE "usage_id" IS NULL)::bigint AS null_count FROM public."member_coupon_usage"
UNION ALL
SELECT 'member_coupon_usage' AS table_name, 'member_id' AS column_name, COUNT(*) FILTER (WHERE "member_id" IS NULL)::bigint AS null_count FROM public."member_coupon_usage"
UNION ALL
SELECT 'member_coupon_usage' AS table_name, 'coupon_id' AS column_name, COUNT(*) FILTER (WHERE "coupon_id" IS NULL)::bigint AS null_count FROM public."member_coupon_usage"
UNION ALL
SELECT 'member_coupon_usage' AS table_name, 'usage_count' AS column_name, COUNT(*) FILTER (WHERE "usage_count" IS NULL)::bigint AS null_count FROM public."member_coupon_usage"
UNION ALL
SELECT 'member_coupon_usage' AS table_name, 'last_used_at' AS column_name, COUNT(*) FILTER (WHERE "last_used_at" IS NULL)::bigint AS null_count FROM public."member_coupon_usage"
UNION ALL
SELECT 'member_coupon_usage' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."member_coupon_usage"
UNION ALL
SELECT 'member_coupon_usage' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."member_coupon_usage"
UNION ALL
SELECT 'member_favorites' AS table_name, 'member_id' AS column_name, COUNT(*) FILTER (WHERE "member_id" IS NULL)::bigint AS null_count FROM public."member_favorites"
UNION ALL
SELECT 'member_favorites' AS table_name, 'product_id' AS column_name, COUNT(*) FILTER (WHERE "product_id" IS NULL)::bigint AS null_count FROM public."member_favorites"
UNION ALL
SELECT 'member_favorites' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."member_favorites"
UNION ALL
SELECT 'member_favorites' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."member_favorites"
UNION ALL
SELECT 'orders' AS table_name, 'order_id' AS column_name, COUNT(*) FILTER (WHERE "order_id" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'order_number' AS column_name, COUNT(*) FILTER (WHERE "order_number" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'order_datetime' AS column_name, COUNT(*) FILTER (WHERE "order_datetime" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'order_status' AS column_name, COUNT(*) FILTER (WHERE "order_status" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'customer_type' AS column_name, COUNT(*) FILTER (WHERE "customer_type" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'personal_or_corporate' AS column_name, COUNT(*) FILTER (WHERE "personal_or_corporate" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'member_id' AS column_name, COUNT(*) FILTER (WHERE "member_id" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'customer_last_name' AS column_name, COUNT(*) FILTER (WHERE "customer_last_name" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'customer_first_name' AS column_name, COUNT(*) FILTER (WHERE "customer_first_name" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'customer_last_name_kana' AS column_name, COUNT(*) FILTER (WHERE "customer_last_name_kana" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'customer_first_name_kana' AS column_name, COUNT(*) FILTER (WHERE "customer_first_name_kana" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'company_name' AS column_name, COUNT(*) FILTER (WHERE "company_name" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'department_name' AS column_name, COUNT(*) FILTER (WHERE "department_name" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'customer_email' AS column_name, COUNT(*) FILTER (WHERE "customer_email" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'daytime_phone' AS column_name, COUNT(*) FILTER (WHERE "daytime_phone" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'shipping_fax' AS column_name, COUNT(*) FILTER (WHERE "shipping_fax" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'shipping_postal_code' AS column_name, COUNT(*) FILTER (WHERE "shipping_postal_code" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'shipping_prefecture' AS column_name, COUNT(*) FILTER (WHERE "shipping_prefecture" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'shipping_city' AS column_name, COUNT(*) FILTER (WHERE "shipping_city" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'shipping_address_line' AS column_name, COUNT(*) FILTER (WHERE "shipping_address_line" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'shipping_floor' AS column_name, COUNT(*) FILTER (WHERE "shipping_floor" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'shipping_has_elevator' AS column_name, COUNT(*) FILTER (WHERE "shipping_has_elevator" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'payment_method' AS column_name, COUNT(*) FILTER (WHERE "payment_method" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'payment_instruction' AS column_name, COUNT(*) FILTER (WHERE "payment_instruction" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'shipping_method' AS column_name, COUNT(*) FILTER (WHERE "shipping_method" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'shipping_fee' AS column_name, COUNT(*) FILTER (WHERE "shipping_fee" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'assembly_fee_total' AS column_name, COUNT(*) FILTER (WHERE "assembly_fee_total" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'subtotal_amount' AS column_name, COUNT(*) FILTER (WHERE "subtotal_amount" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'tax_amount' AS column_name, COUNT(*) FILTER (WHERE "tax_amount" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'total_amount' AS column_name, COUNT(*) FILTER (WHERE "total_amount" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'receipt_issued' AS column_name, COUNT(*) FILTER (WHERE "receipt_issued" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'note' AS column_name, COUNT(*) FILTER (WHERE "note" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'applied_coupon_code' AS column_name, COUNT(*) FILTER (WHERE "applied_coupon_code" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'orders' AS table_name, 'coupon_discount_amount' AS column_name, COUNT(*) FILTER (WHERE "coupon_discount_amount" IS NULL)::bigint AS null_count FROM public."orders"
UNION ALL
SELECT 'order_number_counters' AS table_name, 'order_date' AS column_name, COUNT(*) FILTER (WHERE "order_date" IS NULL)::bigint AS null_count FROM public."order_number_counters"
UNION ALL
SELECT 'order_number_counters' AS table_name, 'last_sequence' AS column_name, COUNT(*) FILTER (WHERE "last_sequence" IS NULL)::bigint AS null_count FROM public."order_number_counters"
UNION ALL
SELECT 'order_number_counters' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."order_number_counters"
UNION ALL
SELECT 'order_number_counters' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."order_number_counters"
UNION ALL
SELECT 'order_items' AS table_name, 'order_item_id' AS column_name, COUNT(*) FILTER (WHERE "order_item_id" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'order_id' AS column_name, COUNT(*) FILTER (WHERE "order_id" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'product_code' AS column_name, COUNT(*) FILTER (WHERE "product_code" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'product_name' AS column_name, COUNT(*) FILTER (WHERE "product_name" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'color_name' AS column_name, COUNT(*) FILTER (WHERE "color_name" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'unit_price' AS column_name, COUNT(*) FILTER (WHERE "unit_price" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'quantity' AS column_name, COUNT(*) FILTER (WHERE "quantity" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'line_subtotal' AS column_name, COUNT(*) FILTER (WHERE "line_subtotal" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'line_tax_amount' AS column_name, COUNT(*) FILTER (WHERE "line_tax_amount" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'line_total_amount' AS column_name, COUNT(*) FILTER (WHERE "line_total_amount" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'assembly_available' AS column_name, COUNT(*) FILTER (WHERE "assembly_available" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'assembly_fee' AS column_name, COUNT(*) FILTER (WHERE "assembly_fee" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'created_at' AS column_name, COUNT(*) FILTER (WHERE "created_at" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_items' AS table_name, 'updated_at' AS column_name, COUNT(*) FILTER (WHERE "updated_at" IS NULL)::bigint AS null_count FROM public."order_items"
UNION ALL
SELECT 'order_status_histories' AS table_name, 'order_status_history_id' AS column_name, COUNT(*) FILTER (WHERE "order_status_history_id" IS NULL)::bigint AS null_count FROM public."order_status_histories"
UNION ALL
SELECT 'order_status_histories' AS table_name, 'order_id' AS column_name, COUNT(*) FILTER (WHERE "order_id" IS NULL)::bigint AS null_count FROM public."order_status_histories"
UNION ALL
SELECT 'order_status_histories' AS table_name, 'status' AS column_name, COUNT(*) FILTER (WHERE "status" IS NULL)::bigint AS null_count FROM public."order_status_histories"
UNION ALL
SELECT 'order_status_histories' AS table_name, 'changed_by_system' AS column_name, COUNT(*) FILTER (WHERE "changed_by_system" IS NULL)::bigint AS null_count FROM public."order_status_histories"
UNION ALL
SELECT 'order_status_histories' AS table_name, 'changed_at' AS column_name, COUNT(*) FILTER (WHERE "changed_at" IS NULL)::bigint AS null_count FROM public."order_status_histories"
UNION ALL
SELECT 'batch_job_instance' AS table_name, 'job_instance_id' AS column_name, COUNT(*) FILTER (WHERE "job_instance_id" IS NULL)::bigint AS null_count FROM public."batch_job_instance"
UNION ALL
SELECT 'batch_job_instance' AS table_name, 'version' AS column_name, COUNT(*) FILTER (WHERE "version" IS NULL)::bigint AS null_count FROM public."batch_job_instance"
UNION ALL
SELECT 'batch_job_instance' AS table_name, 'job_name' AS column_name, COUNT(*) FILTER (WHERE "job_name" IS NULL)::bigint AS null_count FROM public."batch_job_instance"
UNION ALL
SELECT 'batch_job_instance' AS table_name, 'job_key' AS column_name, COUNT(*) FILTER (WHERE "job_key" IS NULL)::bigint AS null_count FROM public."batch_job_instance"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'job_execution_id' AS column_name, COUNT(*) FILTER (WHERE "job_execution_id" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'version' AS column_name, COUNT(*) FILTER (WHERE "version" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'job_instance_id' AS column_name, COUNT(*) FILTER (WHERE "job_instance_id" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'create_time' AS column_name, COUNT(*) FILTER (WHERE "create_time" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'start_time' AS column_name, COUNT(*) FILTER (WHERE "start_time" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'end_time' AS column_name, COUNT(*) FILTER (WHERE "end_time" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'status' AS column_name, COUNT(*) FILTER (WHERE "status" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'exit_code' AS column_name, COUNT(*) FILTER (WHERE "exit_code" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'exit_message' AS column_name, COUNT(*) FILTER (WHERE "exit_message" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution' AS table_name, 'last_updated' AS column_name, COUNT(*) FILTER (WHERE "last_updated" IS NULL)::bigint AS null_count FROM public."batch_job_execution"
UNION ALL
SELECT 'batch_job_execution_params' AS table_name, 'job_execution_id' AS column_name, COUNT(*) FILTER (WHERE "job_execution_id" IS NULL)::bigint AS null_count FROM public."batch_job_execution_params"
UNION ALL
SELECT 'batch_job_execution_params' AS table_name, 'parameter_name' AS column_name, COUNT(*) FILTER (WHERE "parameter_name" IS NULL)::bigint AS null_count FROM public."batch_job_execution_params"
UNION ALL
SELECT 'batch_job_execution_params' AS table_name, 'parameter_type' AS column_name, COUNT(*) FILTER (WHERE "parameter_type" IS NULL)::bigint AS null_count FROM public."batch_job_execution_params"
UNION ALL
SELECT 'batch_job_execution_params' AS table_name, 'parameter_value' AS column_name, COUNT(*) FILTER (WHERE "parameter_value" IS NULL)::bigint AS null_count FROM public."batch_job_execution_params"
UNION ALL
SELECT 'batch_job_execution_params' AS table_name, 'identifying' AS column_name, COUNT(*) FILTER (WHERE "identifying" IS NULL)::bigint AS null_count FROM public."batch_job_execution_params"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'step_execution_id' AS column_name, COUNT(*) FILTER (WHERE "step_execution_id" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'version' AS column_name, COUNT(*) FILTER (WHERE "version" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'step_name' AS column_name, COUNT(*) FILTER (WHERE "step_name" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'job_execution_id' AS column_name, COUNT(*) FILTER (WHERE "job_execution_id" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'create_time' AS column_name, COUNT(*) FILTER (WHERE "create_time" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'start_time' AS column_name, COUNT(*) FILTER (WHERE "start_time" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'end_time' AS column_name, COUNT(*) FILTER (WHERE "end_time" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'status' AS column_name, COUNT(*) FILTER (WHERE "status" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'commit_count' AS column_name, COUNT(*) FILTER (WHERE "commit_count" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'read_count' AS column_name, COUNT(*) FILTER (WHERE "read_count" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'filter_count' AS column_name, COUNT(*) FILTER (WHERE "filter_count" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'write_count' AS column_name, COUNT(*) FILTER (WHERE "write_count" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'read_skip_count' AS column_name, COUNT(*) FILTER (WHERE "read_skip_count" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'write_skip_count' AS column_name, COUNT(*) FILTER (WHERE "write_skip_count" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'process_skip_count' AS column_name, COUNT(*) FILTER (WHERE "process_skip_count" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'rollback_count' AS column_name, COUNT(*) FILTER (WHERE "rollback_count" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'exit_code' AS column_name, COUNT(*) FILTER (WHERE "exit_code" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'exit_message' AS column_name, COUNT(*) FILTER (WHERE "exit_message" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution' AS table_name, 'last_updated' AS column_name, COUNT(*) FILTER (WHERE "last_updated" IS NULL)::bigint AS null_count FROM public."batch_step_execution"
UNION ALL
SELECT 'batch_step_execution_context' AS table_name, 'step_execution_id' AS column_name, COUNT(*) FILTER (WHERE "step_execution_id" IS NULL)::bigint AS null_count FROM public."batch_step_execution_context"
UNION ALL
SELECT 'batch_step_execution_context' AS table_name, 'short_context' AS column_name, COUNT(*) FILTER (WHERE "short_context" IS NULL)::bigint AS null_count FROM public."batch_step_execution_context"
UNION ALL
SELECT 'batch_step_execution_context' AS table_name, 'serialized_context' AS column_name, COUNT(*) FILTER (WHERE "serialized_context" IS NULL)::bigint AS null_count FROM public."batch_step_execution_context"
UNION ALL
SELECT 'batch_job_execution_context' AS table_name, 'job_execution_id' AS column_name, COUNT(*) FILTER (WHERE "job_execution_id" IS NULL)::bigint AS null_count FROM public."batch_job_execution_context"
UNION ALL
SELECT 'batch_job_execution_context' AS table_name, 'short_context' AS column_name, COUNT(*) FILTER (WHERE "short_context" IS NULL)::bigint AS null_count FROM public."batch_job_execution_context"
UNION ALL
SELECT 'batch_job_execution_context' AS table_name, 'serialized_context' AS column_name, COUNT(*) FILTER (WHERE "serialized_context" IS NULL)::bigint AS null_count FROM public."batch_job_execution_context"
ORDER BY table_name, column_name;
ROLLBACK;
