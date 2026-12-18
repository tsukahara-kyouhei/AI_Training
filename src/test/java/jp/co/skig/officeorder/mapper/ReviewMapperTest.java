package jp.co.skig.officeorder.mapper;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import jp.co.skig.officeorder.model.review.ProductReviewView;
import jp.co.skig.officeorder.model.review.ReviewForm;
import jp.co.skig.officeorder.model.review.ReviewSummaryView;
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
class ReviewMapperTest {

    private static final ZoneOffset JST = ZoneOffset.ofHours(9);

    @Autowired
    private ReviewMapper reviewMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void selectProductReviews_andCount_shouldReturnPublishedReviewsPagedInDescOrder() {
        OffsetDateTime base = OffsetDateTime.of(2026, 12, 7, 12, 0, 0, 0, JST);

        Long targetProductId = insertProduct("レビュー対象チェア", base.minusDays(30));
        Long otherProductId = insertProduct("別商品デスク", base.minusDays(30));

        Long member1 = insertMember("山田", "太郎");
        Long member2 = insertMember("佐藤", "花子");
        Long member3 = insertMember("鈴木", "一郎");
        Long member4 = insertMember("高橋", "美咲");

        // 対象商品・公開3件（新しい順に member3 -> member2 -> member1）
        insertReviewRow(member1, targetProductId, 3, "古いレビュー", "本文1", true, base.minusDays(3));
        insertReviewRow(member2, targetProductId, 4, "中間のレビュー", "本文2", true, base.minusDays(2));
        insertReviewRow(member3, targetProductId, 5, "最新のレビュー", "本文3", true, base.minusDays(1));
        // 対象商品・非公開1件（対象外）
        insertReviewRow(member4, targetProductId, 1, "非公開レビュー", "本文4", false, base);
        // 別商品・公開1件（対象外）
        insertReviewRow(member1, otherProductId, 5, "別商品レビュー", "本文5", true, base);

        Long count = reviewMapper.countProductReviews(targetProductId);
        assertEquals(3L, count);

        // 1ページ目（offset=0, limit=2）
        List<ProductReviewView> firstPage = reviewMapper.selectProductReviews(targetProductId, 2, 0);
        assertEquals(2, firstPage.size());
        assertEquals("最新のレビュー", firstPage.get(0).getTitle());
        assertEquals("鈴木 一郎", firstPage.get(0).getMemberName());
        assertEquals(5, firstPage.get(0).getRating());
        assertTrue(firstPage.get(0).getPublished());
        assertNotNull(firstPage.get(0).getReviewId());
        assertNotNull(firstPage.get(0).getCreatedAt());
        assertNotNull(firstPage.get(0).getUpdatedAt());

        assertEquals("中間のレビュー", firstPage.get(1).getTitle());
        assertEquals("佐藤 花子", firstPage.get(1).getMemberName());

        // 2ページ目（offset=2, limit=2）
        List<ProductReviewView> secondPage = reviewMapper.selectProductReviews(targetProductId, 2, 2);
        assertEquals(1, secondPage.size());
        assertEquals("古いレビュー", secondPage.get(0).getTitle());
        assertEquals("山田 太郎", secondPage.get(0).getMemberName());
    }

    @Test
    void selectProductReviewSummary_shouldCalculateDecimalAverageAndCountForPublishedReviews() {
        OffsetDateTime base = OffsetDateTime.of(2026, 12, 7, 12, 0, 0, 0, JST);

        Long productId = insertProduct("評価集計テスト商品", base.minusDays(10));
        Long member1 = insertMember("田中", "健太");
        Long member2 = insertMember("伊藤", "優子");
        Long member3 = insertMember("渡辺", "直樹");

        // 公開：5 と 4 -> 平均 4.5（DB2で整数切り捨てされないことを検証）
        insertReviewRow(member1, productId, 5, "高評価", "とても良い", true, base.minusHours(3));
        insertReviewRow(member2, productId, 4, "良評価", "概ね満足", true, base.minusHours(2));
        // 非公開：1（集計から除外されるべき）
        insertReviewRow(member3, productId, 1, "非公開", "除外対象", false, base.minusHours(1));

        ReviewSummaryView actual = reviewMapper.selectProductReviewSummary(productId);

        assertNotNull(actual);
        assertEquals(2L, actual.getReviewCount());
        assertNotNull(actual.getAverageRating());
        assertEquals(4.5, actual.getAverageRating(), 0.0001);
    }

    @Test
    void selectProductReviewSummary_shouldReturnNullAverageAndZeroCountWhenNoPublishedReviews() {
        OffsetDateTime base = OffsetDateTime.of(2026, 12, 7, 12, 0, 0, 0, JST);
        Long emptyProductId = insertProduct("レビュー0件商品", base.minusDays(10));

        ReviewSummaryView actual = reviewMapper.selectProductReviewSummary(emptyProductId);

        assertNotNull(actual);
        assertEquals(0L, actual.getReviewCount());
        assertNull(actual.getAverageRating());
    }

    @Test
    void insertReview_selectMemberProductReview_andUpdateReview_shouldPersistAndModifyReview() {
        OffsetDateTime base = OffsetDateTime.of(2026, 12, 7, 12, 0, 0, 0, JST);
        Long productId = insertProduct("登録更新テスト商品", base.minusDays(10));
        Long memberId = insertMember("小林", "誠");

        // 未投稿時は empty
        assertTrue(reviewMapper.selectMemberProductReview(memberId, productId).isEmpty());

        // 新規登録
        ReviewForm createForm = new ReviewForm();
        createForm.setProductId(productId);
        createForm.setRating(4);
        createForm.setTitle("初回投稿タイトル");
        createForm.setBody("組み立てが簡単でした。");

        int inserted = reviewMapper.insertReview(memberId, createForm);
        assertEquals(1, inserted);

        Optional<ProductReviewView> createdOpt = reviewMapper.selectMemberProductReview(memberId, productId);
        assertTrue(createdOpt.isPresent());
        ProductReviewView created = createdOpt.get();
        assertEquals(memberId, created.getMemberId());
        assertEquals(productId, created.getProductId());
        assertEquals(4, created.getRating());
        assertEquals("初回投稿タイトル", created.getTitle());
        assertEquals("組み立てが簡単でした。", created.getBody());
        assertTrue(created.getPublished());
        assertNotNull(created.getCreatedAt());
        assertNotNull(created.getUpdatedAt());

        // 更新
        ReviewForm updateForm = new ReviewForm();
        updateForm.setProductId(productId);
        updateForm.setRating(5);
        updateForm.setTitle("更新後タイトル");
        updateForm.setBody("1週間使ってさらに気に入りました。");

        int updated = reviewMapper.updateReview(memberId, updateForm);
        assertEquals(1, updated);

        Optional<ProductReviewView> updatedOpt = reviewMapper.selectMemberProductReview(memberId, productId);
        assertTrue(updatedOpt.isPresent());
        ProductReviewView modified = updatedOpt.get();
        assertEquals(5, modified.getRating());
        assertEquals("更新後タイトル", modified.getTitle());
        assertEquals("1週間使ってさらに気に入りました。", modified.getBody());
        assertNotNull(modified.getUpdatedAt());

        // 存在しない会員での更新は 0 件
        int notUpdated = reviewMapper.updateReview(memberId + 999999L, updateForm);
        assertEquals(0, notUpdated);
        assertFalse(reviewMapper.selectMemberProductReview(memberId + 999999L, productId).isPresent());
    }

    private Long insertMember(String lastName, String firstName) {
        String email = "review-" + UUID.randomUUID() + "@example.com";
        String sql = """
                SELECT member_id
                FROM FINAL TABLE (
                    INSERT INTO members (
                        personal_or_corporate,
                        last_name,
                        first_name,
                        last_name_kana,
                        first_name_kana,
                        company_name,
                        department_name,
                        email,
                        gender,
                        anniversary_date,
                        password_hash,
                        newsletter_opt_in,
                        postal_code,
                        prefecture,
                        city,
                        address_line,
                        delivery_floor,
                        has_elevator,
                        daytime_phone,
                        fax,
                        member_status,
                        withdrawn_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                )
                """;
        return jdbcTemplate.queryForObject(
                sql,
                Long.class,
                new SqlParameterValue(Types.VARCHAR, "personal"),
                new SqlParameterValue(Types.VARCHAR, lastName),
                new SqlParameterValue(Types.VARCHAR, firstName),
                new SqlParameterValue(Types.VARCHAR, "テスト"),
                new SqlParameterValue(Types.VARCHAR, "タロウ"),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.VARCHAR, email),
                new SqlParameterValue(Types.VARCHAR, "no_answer"),
                new SqlParameterValue(Types.DATE, Date.valueOf(LocalDate.of(1995, 5, 1))),
                new SqlParameterValue(Types.VARCHAR, "{bcrypt}dummy-password-hash"),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.CHAR, "1000001"),
                new SqlParameterValue(Types.VARCHAR, "東京都"),
                new SqlParameterValue(Types.VARCHAR, "千代田区"),
                new SqlParameterValue(Types.VARCHAR, "千代田1-1"),
                new SqlParameterValue(Types.INTEGER, 1),
                new SqlParameterValue(Types.BOOLEAN, true),
                new SqlParameterValue(Types.VARCHAR, "0312345678"),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.VARCHAR, "active"),
                new SqlParameterValue(Types.TIMESTAMP, null));
    }

    private Long insertProduct(String productName, OffsetDateTime saleStartAt) {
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
                new SqlParameterValue(Types.VARCHAR, "chair"),
                new SqlParameterValue(Types.VARCHAR, "レビューテスト用商品"),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.DECIMAL, BigDecimal.ZERO),
                new SqlParameterValue(Types.BOOLEAN, false),
                new SqlParameterValue(Types.BIGINT, null),
                new SqlParameterValue(Types.VARCHAR, null),
                new SqlParameterValue(Types.TIMESTAMP, Db2TestTimestamps.toUtcTimestamp(saleStartAt)),
                new SqlParameterValue(Types.TIMESTAMP, null));
    }

    private void insertReviewRow(
            Long memberId,
            Long productId,
            int rating,
            String title,
            String body,
            boolean published,
            OffsetDateTime createdAt) {
        String sql = """
                INSERT INTO product_review (
                    member_id,
                    product_id,
                    rating,
                    title,
                    body,
                    published,
                    created_at,
                    updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;
        Timestamp ts = Db2TestTimestamps.toUtcTimestamp(createdAt);
        jdbcTemplate.update(
                sql,
                new SqlParameterValue(Types.BIGINT, memberId),
                new SqlParameterValue(Types.BIGINT, productId),
                new SqlParameterValue(Types.INTEGER, rating),
                new SqlParameterValue(Types.VARCHAR, title),
                new SqlParameterValue(Types.VARCHAR, body),
                new SqlParameterValue(Types.BOOLEAN, published),
                new SqlParameterValue(Types.TIMESTAMP, ts),
                new SqlParameterValue(Types.TIMESTAMP, ts));
    }
}