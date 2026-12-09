package jp.co.skig.officeorder.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import jp.co.skig.officeorder.mapper.row.ProductColorCodeMapperRow;
import jp.co.skig.officeorder.mapper.row.ProductDetailMapperRow;
import jp.co.skig.officeorder.mapper.row.ProductFilterColorOptionMapperRow;
import jp.co.skig.officeorder.mapper.row.ProductFilterOptionMapperRow;
import jp.co.skig.officeorder.mapper.row.ProductListMapperRow;
import jp.co.skig.officeorder.mapper.row.ProductRankedMapperRow;
import jp.co.skig.officeorder.mapper.row.ProductSeriesLinkMapperRow;
import jp.co.skig.officeorder.mapper.row.ProductVariantMapperRow;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Db2MapperTest
class ProductMapperTest {

    private static final ZoneOffset JST = ZoneOffset.ofHours(9);

    @Autowired
    private ProductMapper productMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void countProducts_andSelectProducts_shouldSupportKeywordVariantFiltersSortingAndPagination() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        String tag = "TAG" + uniqueShortId();

        Long colorWhite = insertColor("検索白", uniqueColorCode(), "solid", 10, true);
        Long colorBlack = insertColor("検索黒", uniqueColorCode(), "solid", 20, true);

        // 販売中3商品（価格・発売日を変えてソート検証）
        Long productCheapOld = insertProduct(
                tag + " 安価デスク", "desk", "説明アルファ", false, BigDecimal.ZERO,
                false, null, null, now.minusDays(30), null);
        Long productMidMid = insertProduct(
                tag + " 中間デスク", "desk", "説明ベータ", true, new BigDecimal("2000"),
                true, 990001L, "ワイド版", now.minusDays(15), now.plusDays(15));
        Long productHighNew = insertProduct(
                tag + " 高額チェア", "chair", "説明ガンマ", false, BigDecimal.ZERO,
                false, null, null, now.minusDays(2), null);

        // 販売期間外2商品（検索から除外されるべき）
        Long futureProduct = insertProduct(
                tag + " 未発売商品", "desk", "説明未来", false, BigDecimal.ZERO,
                false, null, null, now.plusHours(1), null);
        Long endedProduct = insertProduct(
                tag + " 終了商品", "desk", "説明過去", false, BigDecimal.ZERO,
                false, null, null, now.minusDays(40), now);

        String cheapCode = uniqueCode("CHP");
        String midCodeA = "AAA-" + uniqueShortId();
        String midCodeB = "ZZZ-" + uniqueShortId();
        String highCode = uniqueCode("HGH");

        insertVariant(productCheapOld, cheapCode, colorWhite, new BigDecimal("10000"), 0);
        insertVariant(productMidMid, midCodeB, colorWhite, new BigDecimal("25000"), 3);
        insertVariant(productMidMid, midCodeA, colorBlack, new BigDecimal("20000"), 12);
        insertVariant(productHighNew, highCode, colorBlack, new BigDecimal("50000"), 5);
        insertVariant(futureProduct, uniqueCode("FUT"), colorWhite, new BigDecimal("5000"), 10);
        insertVariant(endedProduct, uniqueCode("END"), colorWhite, new BigDecimal("5000"), 10);

        // 1) キーワード（大文字小文字無視）＋ソート4種＋ページング
        Map<String, Object> baseParams = baseSearchParams(now, List.of("%" + tag.toLowerCase(Locale.ROOT) + "%"));
        assertEquals(3L, productMapper.countProducts(baseParams));

        // price_asc + ページング（offset=0, limit=2 -> cheap, mid / offset=2, limit=2 ->
        // high）
        baseParams.put("sort", "price_asc");
        baseParams.put("limit", 2);
        baseParams.put("offset", 0);
        List<ProductListMapperRow> priceAscPage1 = productMapper.selectProducts(baseParams);
        assertEquals(2, priceAscPage1.size());
        assertEquals(productCheapOld, priceAscPage1.get(0).productId());
        assertEquals(productMidMid, priceAscPage1.get(1).productId());
        assertEquals(0, new BigDecimal("20000").compareTo(priceAscPage1.get(1).minPrice()));
        assertEquals(12, priceAscPage1.get(1).maxStock());
        assertEquals(midCodeA, priceAscPage1.get(1).productCode());

        baseParams.put("offset", 2);
        List<ProductListMapperRow> priceAscPage2 = productMapper.selectProducts(baseParams);
        assertEquals(1, priceAscPage2.size());
        assertEquals(productHighNew, priceAscPage2.get(0).productId());

        // price_desc
        baseParams.put("sort", "price_desc");
        baseParams.put("limit", 10);
        baseParams.put("offset", 0);
        List<ProductListMapperRow> priceDesc = productMapper.selectProducts(baseParams);
        assertEquals(List.of(productHighNew, productMidMid, productCheapOld),
                priceDesc.stream().map(ProductListMapperRow::productId).toList());

        // newest
        baseParams.put("sort", "newest");
        List<ProductListMapperRow> newest = productMapper.selectProducts(baseParams);
        assertEquals(List.of(productHighNew, productMidMid, productCheapOld),
                newest.stream().map(ProductListMapperRow::productId).toList());

        // デフォルト（product_id ASC）
        baseParams.put("sort", "default");
        List<ProductListMapperRow> defaultOrder = productMapper.selectProducts(baseParams);
        assertEquals(List.of(productCheapOld, productMidMid, productHighNew),
                defaultOrder.stream().map(ProductListMapperRow::productId).toList());

        // 2) 説明・バリエーション名・商品コードの複数トークン AND 検索 + saleStartFrom + categoryId
        Map<String, Object> tokenParams = baseSearchParams(now,
                List.of("%" + tag + "%", "%ワイド版%", "%" + midCodeA.toLowerCase(Locale.ROOT) + "%"));
        tokenParams.put("categoryId", "desk");
        tokenParams.put("saleStartFrom", now.minusDays(20));
        assertEquals(1L, productMapper.countProducts(tokenParams));
        assertEquals(productMidMid, productMapper.selectProducts(tokenParams).get(0).productId());

        // 3) バリアントフィルタ（inStockOnly + colorIds + priceRanges 全3分岐: 上限のみ/範囲/下限のみ）
        Map<String, Object> variantParams = baseSearchParams(now, List.of("%" + tag + "%"));
        variantParams.put("hasVariantFilter", true);
        variantParams.put("inStockOnly", true);
        variantParams.put("colorIds", List.of(colorBlack));
        variantParams.put("priceRanges", List.of(
                new NumericRange(null, new BigDecimal("12000")),
                new NumericRange(new BigDecimal("18000"), new BigDecimal("22000")),
                new NumericRange(new BigDecimal("45000"), null)));
        assertEquals(2L, productMapper.countProducts(variantParams));
        List<ProductListMapperRow> variantResult = productMapper.selectProducts(variantParams);
        assertEquals(List.of(productMidMid, productHighNew),
                variantResult.stream().map(ProductListMapperRow::productId).toList());
    }

    @Test
    void countProducts_andSelectProducts_shouldSupportCategoryAttributesAndCrossCategoryTastes() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        String tag = "ATTR" + uniqueShortId();
        Long colorId = insertColor("属性色", uniqueColorCode(), "solid", 1, true);

        // マスタ登録
        Long topShapeL = insertMasterOption("desk_top_shapes", "top_shape_id", "L字_" + tag, 1, true);
        Long topShapeRect = insertMasterOption("desk_top_shapes", "top_shape_id", "長方形_" + tag, 2, true);
        Long deskTasteModern = insertMasterOption("desk_tastes", "taste_id", "モダン机_" + tag, 1, true);
        Long deskTasteClassic = insertMasterOption("desk_tastes", "taste_id", "クラシック机_" + tag, 2, true);

        Long chairFuncMesh = insertMasterOption("chair_functions", "function_id", "リクライニング_" + tag, 1, true);
        Long chairMatMesh = insertMasterOption("chair_materials", "material_id", "メッシュ_" + tag, 1, true);
        Long chairTasteModern = insertMasterOption("chair_tastes", "taste_id", "モダン椅子_" + tag, 1, true);

        Long storageUsageFile = insertMasterOption("storage_usages", "usage_id", "書類棚_" + tag, 1, true);
        Long storageTasteModern = insertMasterOption("storage_tastes", "taste_id", "モダン収納_" + tag, 1, true);

        // 商品＋属性登録
        Long deskMatch = insertProduct(tag + " 対象デスク", "desk", "desc", false, BigDecimal.ZERO, false, null, null,
                now.minusDays(5), null);
        Long deskOther = insertProduct(tag + " 対象外デスク", "desk", "desc", false, BigDecimal.ZERO, false, null, null,
                now.minusDays(5), null);
        Long chairMatch = insertProduct(tag + " 対象チェア", "chair", "desc", false, BigDecimal.ZERO, false, null, null,
                now.minusDays(5), null);
        Long storageMatch = insertProduct(tag + " 対象収納", "storage", "desc", false, BigDecimal.ZERO, false, null, null,
                now.minusDays(5), null);

        insertVariant(deskMatch, uniqueCode("DM"), colorId, new BigDecimal("30000"), 5);
        insertVariant(deskOther, uniqueCode("DO"), colorId, new BigDecimal("35000"), 5);
        insertVariant(chairMatch, uniqueCode("CM"), colorId, new BigDecimal("20000"), 5);
        insertVariant(storageMatch, uniqueCode("SM"), colorId, new BigDecimal("15000"), 5);

        insertDeskAttributes(deskMatch, topShapeL, 1200, 700, 720, deskTasteModern);
        insertDeskAttributes(deskOther, topShapeRect, 1800, 900, 800, deskTasteClassic);
        insertChairAttributes(chairMatch, chairFuncMesh, chairMatMesh, chairTasteModern);
        insertStorageAttributes(storageMatch, storageUsageFile, storageTasteModern);

        // 1) デスク属性フィルタ（幅:範囲 / 奥行:上限のみ / 高さ:下限のみ）
        Map<String, Object> deskParams = baseSearchParams(now, List.of("%" + tag + "%"));
        deskParams.put("categoryId", "desk");
        deskParams.put("hasDeskFilter", true);
        deskParams.put("deskTopShapeIds", List.of(topShapeL));
        deskParams.put("deskTasteIds", List.of(deskTasteModern));
        deskParams.put("deskWidthRanges", List.of(new NumericRange(1000, 1400)));
        deskParams.put("deskDepthRanges", List.of(new NumericRange(null, 750)));
        deskParams.put("deskHeightRanges", List.of(new NumericRange(700, null)));
        assertEquals(1L, productMapper.countProducts(deskParams));
        assertEquals(deskMatch, productMapper.selectProducts(deskParams).get(0).productId());

        // 2) チェア属性フィルタ
        Map<String, Object> chairParams = baseSearchParams(now, List.of("%" + tag + "%"));
        chairParams.put("categoryId", "chair");
        chairParams.put("hasChairFilter", true);
        chairParams.put("chairFunctionIds", List.of(chairFuncMesh));
        chairParams.put("chairMaterialIds", List.of(chairMatMesh));
        chairParams.put("chairTasteIds", List.of(chairTasteModern));
        assertEquals(1L, productMapper.countProducts(chairParams));
        assertEquals(chairMatch, productMapper.selectProducts(chairParams).get(0).productId());

        // 3) 収納属性フィルタ
        Map<String, Object> storageParams = baseSearchParams(now, List.of("%" + tag + "%"));
        storageParams.put("categoryId", "storage");
        storageParams.put("hasStorageFilter", true);
        storageParams.put("storageUsageIds", List.of(storageUsageFile));
        storageParams.put("storageTasteIds", List.of(storageTasteModern));
        assertEquals(1L, productMapper.countProducts(storageParams));
        assertEquals(storageMatch, productMapper.selectProducts(storageParams).get(0).productId());

        // 4) カテゴリ横断テイスト検索（desk / chair / storage の OR 条件）
        Map<String, Object> crossTasteParams = baseSearchParams(now, List.of("%" + tag + "%"));
        crossTasteParams.put("searchDeskTasteIds", List.of(deskTasteModern));
        crossTasteParams.put("searchChairTasteIds", List.of(chairTasteModern));
        crossTasteParams.put("searchStorageTasteIds", List.of(storageTasteModern));
        assertEquals(3L, productMapper.countProducts(crossTasteParams));
        List<Long> crossIds = productMapper.selectProducts(crossTasteParams).stream()
                .map(ProductListMapperRow::productId)
                .toList();
        assertEquals(List.of(deskMatch, chairMatch, storageMatch), crossIds);
    }

    @Test
    void selectProductsByIds_andSelectColorCodes_shouldReturnOnSaleProductsAndSortedColors() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);

        String hex1 = uniqueColorCode();
        String hex2 = uniqueColorCode();
        Long colorSort20 = insertColor("ID検索後色", hex2, "solid", 20, true);
        Long colorSort10 = insertColor("ID検索先色", hex1, "solid", 10, true);

        Long onSaleProduct = insertProduct("ID指定販売中商品", "chair", "desc", false, BigDecimal.ZERO, false, null, null,
                now.minusDays(5), null);
        Long endedProduct = insertProduct("ID指定終了商品", "chair", "desc", false, BigDecimal.ZERO, false, null, null,
                now.minusDays(20), now);

        String codeA = "AAA-" + uniqueShortId();
        String codeB = "ZZZ-" + uniqueShortId();
        insertVariant(onSaleProduct, codeB, colorSort20, new BigDecimal("18000"), 2);
        insertVariant(onSaleProduct, codeA, colorSort10, new BigDecimal("14000"), 9);
        insertVariant(endedProduct, uniqueCode("END"), colorSort10, new BigDecimal("9000"), 5);

        List<ProductListMapperRow> byIds = productMapper.selectProductsByIds(List.of(onSaleProduct, endedProduct), now);
        assertEquals(1, byIds.size());
        assertEquals(onSaleProduct, byIds.get(0).productId());
        assertEquals("ID指定販売中商品", byIds.get(0).productName());
        assertEquals(0, new BigDecimal("14000").compareTo(byIds.get(0).minPrice()));
        assertEquals(9, byIds.get(0).maxStock());
        assertEquals(codeA, byIds.get(0).productCode());

        List<ProductColorCodeMapperRow> colorCodes = productMapper.selectColorCodes(List.of(onSaleProduct));
        assertEquals(2, colorCodes.size());
        assertEquals(onSaleProduct, colorCodes.get(0).productId());
        assertEquals(hex1, colorCodes.get(0).colorCode());
        assertEquals(10, colorCodes.get(0).sortOrder());
        assertEquals(hex2, colorCodes.get(1).colorCode());
        assertEquals(20, colorCodes.get(1).sortOrder());
    }

    @Test
    void selectProductDetail_variants_andSeriesLinks_shouldReturnDetailAndSortedChildren() {
        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        long variationGroupId = 8800001L;

        String hexFirst = uniqueColorCode();
        String hexSecond = uniqueColorCode();
        Long colorSecond = insertColor("詳細後色", hexSecond, "solid", 30, true);
        Long colorFirst = insertColor("詳細先色", hexFirst, "solid", 10, true);

        Long mainProduct = insertProduct(
                "シリーズ本体デスク", "desk", "詳細テスト用の商品説明", true, new BigDecimal("3500"),
                true, variationGroupId, "幅120cm", now.minusDays(10), null);
        Long siblingProduct = insertProduct(
                "シリーズ姉妹デスク", "desk", "姉妹商品説明", false, BigDecimal.ZERO,
                true, variationGroupId, "幅140cm", now.minusDays(10), now.plusDays(10));
        Long endedSibling = insertProduct(
                "シリーズ終了デスク", "desk", "販売終了", false, BigDecimal.ZERO,
                true, variationGroupId, "幅100cm", now.minusDays(30), now);

        String codeSecond = uniqueCode("VS");
        String codeFirst = uniqueCode("VF");
        Long variantIdSecond = insertVariant(mainProduct, codeSecond, colorSecond, new BigDecimal("22000"), 4);
        Long variantIdFirst = insertVariant(mainProduct, codeFirst, colorFirst, new BigDecimal("21000"), 8);

        // 商品詳細（販売中のみ取得、販売終了は null）
        ProductDetailMapperRow detail = productMapper.selectProductDetail(mainProduct, now);
        assertNotNull(detail);
        assertEquals(mainProduct, detail.productId());
        assertEquals("シリーズ本体デスク", detail.productName());
        assertEquals("詳細テスト用の商品説明", detail.description());
        assertEquals("desk", detail.categoryId());
        assertTrue(detail.assemblyAvailable());
        assertEquals(0, new BigDecimal("3500").compareTo(detail.assemblyFee()));
        assertTrue(detail.hasVariation());
        assertEquals(variationGroupId, detail.variationGroupId());
        assertEquals("幅120cm", detail.variationName());

        assertNull(productMapper.selectProductDetail(endedSibling, now));

        // バリアント一覧（sort_order ASC, product_variant_id ASC）
        List<ProductVariantMapperRow> variants = productMapper.selectProductVariants(mainProduct);
        assertEquals(2, variants.size());
        assertEquals(variantIdFirst, variants.get(0).productVariantId());
        assertEquals(codeFirst, variants.get(0).productCode());
        assertEquals(colorFirst, variants.get(0).colorId());
        assertEquals(hexFirst, variants.get(0).colorCode());
        assertEquals(0, new BigDecimal("21000").compareTo(variants.get(0).unitPrice()));
        assertEquals(8, variants.get(0).stockQuantity());

        assertEquals(variantIdSecond, variants.get(1).productVariantId());
        assertEquals(codeSecond, variants.get(1).productCode());

        // シリーズリンク（販売中のみ・product_id ASC）
        List<ProductSeriesLinkMapperRow> links = productMapper.selectSeriesLinks(variationGroupId, now);
        assertEquals(2, links.size());
        assertEquals(new ProductSeriesLinkMapperRow(mainProduct, "シリーズ本体デスク"), links.get(0));
        assertEquals(new ProductSeriesLinkMapperRow(siblingProduct, "シリーズ姉妹デスク"), links.get(1));
    }

    @Test
    void selectTopRankedProducts_andSelectRecommendedProducts_shouldUseLatestDateAndLimit() {
        jdbcTemplate.update("DELETE FROM popular_product_rankings");
        jdbcTemplate.update("DELETE FROM recommended_related_products");

        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        Long colorId = insertColor("順位色", uniqueColorCode(), "solid", 1, true);

        Long sourceProduct = insertProduct("関連元商品", "desk", "desc", false, BigDecimal.ZERO, false, null, null,
                now.minusDays(10), null);
        Long p1 = insertProduct("ランク1商品", "chair", "desc", false, BigDecimal.ZERO, false, null, null, now.minusDays(10),
                null);
        Long p2 = insertProduct("ランク2商品", "chair", "desc", false, BigDecimal.ZERO, false, null, null, now.minusDays(10),
                null);
        Long p3 = insertProduct("ランク3商品", "chair", "desc", false, BigDecimal.ZERO, false, null, null, now.minusDays(10),
                null);

        insertVariant(sourceProduct, uniqueCode("SR"), colorId, new BigDecimal("30000"), 10);
        String code1 = uniqueCode("R1");
        String code2 = uniqueCode("R2");
        insertVariant(p1, code1, colorId, new BigDecimal("11000"), 6);
        insertVariant(p2, code2, colorId, new BigDecimal("12000"), 7);
        insertVariant(p3, uniqueCode("R3"), colorId, new BigDecimal("13000"), 8);

        LocalDate oldDate = LocalDate.of(2099, 4, 1);
        LocalDate latestDate = LocalDate.of(2099, 4, 2);

        // 売れ筋ランキング：旧日と最新日を投入 -> 最新日の上位2件のみ返る
        insertPopularRankingRow(oldDate, 1, p3, 99);
        insertPopularRankingRow(latestDate, 1, p1, 30);
        insertPopularRankingRow(latestDate, 2, p2, 20);
        insertPopularRankingRow(latestDate, 3, p3, 10);

        List<ProductRankedMapperRow> ranked = productMapper.selectTopRankedProducts(2);
        assertEquals(2, ranked.size());
        assertEquals(1, ranked.get(0).rank());
        assertEquals(p1, ranked.get(0).productId());
        assertEquals("ランク1商品", ranked.get(0).productName());
        assertEquals(0, new BigDecimal("11000").compareTo(ranked.get(0).minPrice()));
        assertEquals(6, ranked.get(0).maxStock());
        assertEquals(code1, ranked.get(0).productCode());

        assertEquals(2, ranked.get(1).rank());
        assertEquals(p2, ranked.get(1).productId());

        // おすすめ関連商品：旧日・最新日・別sourceを投入 -> 対象sourceの最新日上位2件のみ返る
        insertRecommendedRelatedRow(oldDate, sourceProduct, 1, p3, new BigDecimal("0.990000"));
        insertRecommendedRelatedRow(latestDate, sourceProduct, 1, p2, new BigDecimal("0.850000"));
        insertRecommendedRelatedRow(latestDate, sourceProduct, 2, p1, new BigDecimal("0.700000"));
        insertRecommendedRelatedRow(latestDate, sourceProduct, 3, p3, new BigDecimal("0.500000"));
        insertRecommendedRelatedRow(latestDate, p1, 1, p3, new BigDecimal("0.900000"));

        List<ProductRankedMapperRow> recommended = productMapper.selectRecommendedProducts(sourceProduct, 2);
        assertEquals(2, recommended.size());
        assertEquals(1, recommended.get(0).rank());
        assertEquals(p2, recommended.get(0).productId());
        assertEquals(code2, recommended.get(0).productCode());
        assertEquals(2, recommended.get(1).rank());
        assertEquals(p1, recommended.get(1).productId());
    }

    @Test
    void selectActiveFilterOptions_shouldReturnOnlyActiveRecordsOrderedBySortOrder() {
        String tag = uniqueShortId();

        // 1) カラー選択肢
        String activeHex1 = uniqueColorCode();
        String activeHex2 = uniqueColorCode();
        String inactiveHex = uniqueColorCode();
        Long colorActive2 = insertColor("活性色2_" + tag, activeHex2, "transparent_pattern", 9002, true);
        Long colorActive1 = insertColor("活性色1_" + tag, activeHex1, "solid", 9001, true);
        Long colorInactive = insertColor("非活性色_" + tag, inactiveHex, "solid", 9000, false);

        List<ProductFilterColorOptionMapperRow> colorOptions = productMapper.selectActiveColorFilterOptions();
        List<Long> matchedColorIds = colorOptions.stream()
                .map(ProductFilterColorOptionMapperRow::colorId)
                .filter(id -> id.equals(colorActive1) || id.equals(colorActive2) || id.equals(colorInactive))
                .toList();
        assertEquals(List.of(colorActive1, colorActive2), matchedColorIds);
        assertTrue(colorOptions.stream()
                .anyMatch(c -> c.colorId().equals(colorActive2) && "transparent_pattern".equals(c.swatchType())));

        // 2) デスク天板形状
        assertActiveMasterOptionOrdering("desk_top_shapes", "top_shape_id", tag,
                productMapper::selectActiveDeskTopShapeOptions);
        // 3) デスクテイスト
        assertActiveMasterOptionOrdering("desk_tastes", "taste_id", tag,
                productMapper::selectActiveDeskTasteOptions);
        // 4) チェア機能
        assertActiveMasterOptionOrdering("chair_functions", "function_id", tag,
                productMapper::selectActiveChairFunctionOptions);
        // 5) チェア素材
        assertActiveMasterOptionOrdering("chair_materials", "material_id", tag,
                productMapper::selectActiveChairMaterialOptions);
        // 6) チェアテイスト
        assertActiveMasterOptionOrdering("chair_tastes", "taste_id", tag,
                productMapper::selectActiveChairTasteOptions);
        // 7) 収納用途
        assertActiveMasterOptionOrdering("storage_usages", "usage_id", tag,
                productMapper::selectActiveStorageUsageOptions);
        // 8) 収納テイスト
        assertActiveMasterOptionOrdering("storage_tastes", "taste_id", tag,
                productMapper::selectActiveStorageTasteOptions);
    }

    @Test
    void selectCurrentTaxRatePercent_shouldReturnLatestActiveRateOrNull() {
        jdbcTemplate.update("DELETE FROM tax_rates");

        OffsetDateTime now = OffsetDateTime.of(2026, 12, 8, 12, 0, 0, 0, JST);
        insertTaxRate(new BigDecimal("8.00"), now.minusYears(2), null, true);
        insertTaxRate(new BigDecimal("10.00"), now.minusMonths(1), now.plusMonths(6), true);
        insertTaxRate(new BigDecimal("12.00"), now.minusDays(1), null, false);
        insertTaxRate(new BigDecimal("15.00"), now.plusDays(1), null, true);

        BigDecimal rate = productMapper.selectCurrentTaxRatePercent(now);
        assertNotNull(rate);
        assertEquals(0, new BigDecimal("10.00").compareTo(rate));

        jdbcTemplate.update("DELETE FROM tax_rates");
        assertNull(productMapper.selectCurrentTaxRatePercent(now));
    }

    private void assertActiveMasterOptionOrdering(
            String tableName,
            String idColumn,
            String tag,
            java.util.function.Supplier<List<ProductFilterOptionMapperRow>> loader) {
        Integer activeId2 = insertMasterOption(tableName, idColumn, tableName + "_A2_" + tag, 9002, true).intValue();
        Integer activeId1 = insertMasterOption(tableName, idColumn, tableName + "_A1_" + tag, 9001, true).intValue();
        Integer inactiveId = insertMasterOption(tableName, idColumn, tableName + "_IN_" + tag, 9000, false).intValue();

        List<ProductFilterOptionMapperRow> options = loader.get();
        List<Integer> matchedIds = options.stream()
                .map(ProductFilterOptionMapperRow::optionId)
                .filter(id -> id.equals(activeId1) || id.equals(activeId2) || id.equals(inactiveId))
                .toList();

        assertEquals(List.of(activeId1, activeId2), matchedIds);
        assertFalse(options.stream().anyMatch(o -> o.optionId().equals(inactiveId)));
    }

    private Map<String, Object> baseSearchParams(OffsetDateTime now, List<String> keywordTokens) {
        Map<String, Object> params = new HashMap<>();
        params.put("now", now);
        params.put("keywordTokens", keywordTokens);
        params.put("inStockOnly", false);
        params.put("hasVariantFilter", false);
        params.put("hasDeskFilter", false);
        params.put("hasChairFilter", false);
        params.put("hasStorageFilter", false);
        params.put("sort", "default");
        params.put("limit", 20);
        params.put("offset", 0);
        return params;
    }

    private Long insertColor(String colorName, String colorCode, String swatchType, int sortOrder, boolean isActive) {
        String sql = """
                SELECT color_id
                FROM FINAL TABLE (
                    INSERT INTO colors (
                        color_name,
                        color_code,
                        swatch_type,
                        sort_order,
                        is_active
                    ) VALUES (?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, colorName),
                new SqlParameterValue(Types.CHAR, colorCode),
                new SqlParameterValue(Types.VARCHAR, swatchType),
                new SqlParameterValue(Types.INTEGER, sortOrder),
                new SqlParameterValue(Types.BOOLEAN, isActive));
    }

    private Long insertMasterOption(
            String tableName,
            String idColumn,
            String displayName,
            int sortOrder,
            boolean isActive) {
        String sql = "SELECT " + idColumn + " FROM FINAL TABLE ("
                + "INSERT INTO " + tableName + " (display_name, sort_order, is_active) VALUES (?, ?, ?)"
                + ")";
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, displayName),
                new SqlParameterValue(Types.INTEGER, sortOrder),
                new SqlParameterValue(Types.BOOLEAN, isActive));
    }

    private Long insertProduct(
            String productName,
            String categoryId,
            String description,
            boolean assemblyAvailable,
            BigDecimal assemblyFee,
            boolean hasVariation,
            Long variationGroupId,
            String variationName,
            OffsetDateTime saleStartAt,
            OffsetDateTime saleEndAt) {
        String sql = """
                SELECT product_id
                FROM FINAL TABLE (
                    INSERT INTO products (
                        product_name,
                        category_id,
                        description,
                        assembly_available,
                        assembly_fee,
                        has_variation,
                        variation_group_id,
                        variation_name,
                        sale_start_at,
                        sale_end_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, productName),
                new SqlParameterValue(Types.VARCHAR, categoryId),
                new SqlParameterValue(Types.VARCHAR, description),
                new SqlParameterValue(Types.BOOLEAN, assemblyAvailable),
                new SqlParameterValue(Types.DECIMAL, assemblyFee),
                new SqlParameterValue(Types.BOOLEAN, hasVariation),
                new SqlParameterValue(Types.BIGINT, variationGroupId),
                new SqlParameterValue(Types.VARCHAR, variationName),
                new SqlParameterValue(Types.TIMESTAMP, Timestamp.from(saleStartAt.toInstant())),
                new SqlParameterValue(Types.TIMESTAMP,
                        saleEndAt == null ? null : Timestamp.from(saleEndAt.toInstant())));
    }

    private Long insertVariant(
            Long productId,
            String productCode,
            Long colorId,
            BigDecimal unitPrice,
            int stockQuantity) {
        String sql = """
                SELECT product_variant_id
                FROM FINAL TABLE (
                    INSERT INTO product_variants (
                        product_id,
                        product_code,
                        color_id,
                        unit_price,
                        stock_quantity
                    ) VALUES (?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.BIGINT, productId),
                new SqlParameterValue(Types.VARCHAR, productCode),
                new SqlParameterValue(Types.BIGINT, colorId),
                new SqlParameterValue(Types.DECIMAL, unitPrice),
                new SqlParameterValue(Types.INTEGER, stockQuantity));
    }

    private void insertDeskAttributes(
            Long productId,
            Long topShapeId,
            int widthMm,
            int depthMm,
            int heightMm,
            Long tasteId) {
        String sql = """
                INSERT INTO product_desk_attributes (
                    product_id,
                    top_shape_id,
                    width_mm,
                    depth_mm,
                    height_mm,
                    taste_id
                ) VALUES (?, ?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.BIGINT, productId),
                new SqlParameterValue(Types.BIGINT, topShapeId),
                new SqlParameterValue(Types.INTEGER, widthMm),
                new SqlParameterValue(Types.INTEGER, depthMm),
                new SqlParameterValue(Types.INTEGER, heightMm),
                new SqlParameterValue(Types.BIGINT, tasteId));
    }

    private void insertChairAttributes(Long productId, Long functionId, Long materialId, Long tasteId) {
        String sql = """
                INSERT INTO product_chair_attributes (
                    product_id,
                    function_id,
                    material_id,
                    taste_id
                ) VALUES (?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.BIGINT, productId),
                new SqlParameterValue(Types.BIGINT, functionId),
                new SqlParameterValue(Types.BIGINT, materialId),
                new SqlParameterValue(Types.BIGINT, tasteId));
    }

    private void insertStorageAttributes(Long productId, Long usageId, Long tasteId) {
        String sql = """
                INSERT INTO product_storage_attributes (
                    product_id,
                    usage_id,
                    taste_id
                ) VALUES (?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.BIGINT, productId),
                new SqlParameterValue(Types.BIGINT, usageId),
                new SqlParameterValue(Types.BIGINT, tasteId));
    }

    private void insertPopularRankingRow(LocalDate rankingDate, int rank, Long productId, int soldQuantity1m) {
        String sql = """
                INSERT INTO popular_product_rankings (
                    ranking_date,
                    rank,
                    product_id,
                    sold_quantity_1m
                ) VALUES (?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.DATE, Date.valueOf(rankingDate)),
                new SqlParameterValue(Types.SMALLINT, rank),
                new SqlParameterValue(Types.BIGINT, productId),
                new SqlParameterValue(Types.INTEGER, soldQuantity1m));
    }

    private void insertRecommendedRelatedRow(
            LocalDate recommendationDate,
            Long sourceProductId,
            int rank,
            Long recommendedProductId,
            BigDecimal score) {
        String sql = """
                INSERT INTO recommended_related_products (
                    recommendation_date,
                    source_product_id,
                    rank,
                    recommended_product_id,
                    score
                ) VALUES (?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.DATE, Date.valueOf(recommendationDate)),
                new SqlParameterValue(Types.BIGINT, sourceProductId),
                new SqlParameterValue(Types.SMALLINT, rank),
                new SqlParameterValue(Types.BIGINT, recommendedProductId),
                new SqlParameterValue(Types.DECIMAL, score));
    }

    private void insertTaxRate(
            BigDecimal ratePercent,
            OffsetDateTime effectiveStartAt,
            OffsetDateTime effectiveEndAt,
            boolean isActive) {
        String sql = """
                INSERT INTO tax_rates (
                    tax_rate_percent,
                    effective_start_at,
                    effective_end_at,
                    is_active
                ) VALUES (?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.DECIMAL, ratePercent),
                new SqlParameterValue(Types.TIMESTAMP, Timestamp.from(effectiveStartAt.toInstant())),
                new SqlParameterValue(Types.TIMESTAMP,
                        effectiveEndAt == null ? null : Timestamp.from(effectiveEndAt.toInstant())),
                new SqlParameterValue(Types.BOOLEAN, isActive));
    }

    private static String uniqueCode(String prefix) {
        return prefix + "-" + uniqueShortId();
    }

    private static String uniqueColorCode() {
        return "#" + UUID.randomUUID().toString().replace("-", "").substring(0, 6).toUpperCase(Locale.ROOT);
    }

    private static String uniqueShortId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
    }

    public static class NumericRange {
        private final Object minInclusive;
        private final Object maxInclusive;

        public NumericRange(Object minInclusive, Object maxInclusive) {
            this.minInclusive = minInclusive;
            this.maxInclusive = maxInclusive;
        }

        public Object getMinInclusive() {
            return minInclusive;
        }

        public Object getMaxInclusive() {
            return maxInclusive;
        }
    }
}