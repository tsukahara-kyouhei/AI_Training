package jp.co.skig.officeorder.integration.postgres;

import java.util.List;
import java.util.Optional;

import jp.co.skig.officeorder.mapper.ReviewMapper;
import jp.co.skig.officeorder.model.review.ProductReviewView;
import jp.co.skig.officeorder.model.review.ReviewForm;
import jp.co.skig.officeorder.model.review.ReviewSummaryView;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
class ReviewMapperIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ReviewMapper reviewMapper;

    @DynamicPropertySource
    static void configurePostgreSql(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_URL"));
        registry.add("spring.datasource.username", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_USERNAME"));
        registry.add("spring.datasource.password", () -> requiredEnvironmentVariable("OFFICE_ORDER_PG_TEST_PASSWORD"));
        registry.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
    }

    @Test
    @Transactional
    void selectProductReviewsFiltersPublishedRowsAndAppliesOrderingAndPagination() {
        long productId = insertProduct("Review mapper integration product");
        long productWithoutReviewsId = insertProduct("Review mapper integration product without reviews");

        long newestMemberId = insertMember("newest", "Sato", "New");
        long middleMemberId = insertMember("middle", "Tanaka", "Middle");
        long oldestMemberId = insertMember("oldest", "Suzuki", "Old");
        long unpublishedMemberId = insertMember("unpublished", "Kato", "Hidden");

        insertReview(newestMemberId, productId, 5, "newest", true, "2025-01-03 12:00:00+00");
        insertReview(middleMemberId, productId, 4, "middle", true, "2025-01-02 12:00:00+00");
        insertReview(oldestMemberId, productId, 3, "oldest", true, "2025-01-01 12:00:00+00");
        insertReview(unpublishedMemberId, productId, 2, "unpublished", false, "2025-01-04 12:00:00+00");

        List<ProductReviewView> firstPage = reviewMapper.selectProductReviews(productId, 2, 0);
        List<ProductReviewView> secondPage = reviewMapper.selectProductReviews(productId, 2, 2);
        List<ProductReviewView> noReviews = reviewMapper.selectProductReviews(productWithoutReviewsId, 2, 0);

        assertEquals(List.of("newest", "middle"), firstPage.stream().map(ProductReviewView::getTitle).toList());
        assertEquals("Sato New", firstPage.get(0).getMemberName());
        assertEquals(5, firstPage.get(0).getRating());
        assertTrue(firstPage.stream().allMatch(review -> Boolean.TRUE.equals(review.getPublished())));

        assertEquals(List.of("oldest"), secondPage.stream().map(ProductReviewView::getTitle).toList());
        assertNotNull(noReviews);
        assertTrue(noReviews.isEmpty());
    }

    @Test
    @Transactional
    void countProductReviewsCountsOnlyPublishedReviewsForRequestedProduct() {
        long productId = insertProduct("Review count integration product");
        long anotherProductId = insertProduct("Another review count integration product");
        long productWithOnlyUnpublishedReviewsId = insertProduct("Unpublished review count integration product");

        long firstMemberId = insertMember("count-first", "Sato", "First");
        long secondMemberId = insertMember("count-second", "Tanaka", "Second");
        long anotherProductMemberId = insertMember("count-other", "Suzuki", "Other");
        long unpublishedMemberId = insertMember("count-hidden", "Kato", "Hidden");

        insertReview(firstMemberId, productId, 5, "published one", true, "2025-02-03 12:00:00+00");
        insertReview(secondMemberId, productId, 4, "published two", true, "2025-02-02 12:00:00+00");
        insertReview(anotherProductMemberId, productId, 3, "unpublished", false, "2025-02-01 12:00:00+00");
        insertReview(anotherProductMemberId, anotherProductId, 4, "different product", true,
                "2025-02-04 12:00:00+00");
        insertReview(unpublishedMemberId, productWithOnlyUnpublishedReviewsId, 2, "hidden only", false,
                "2025-02-05 12:00:00+00");

        assertEquals(Long.valueOf(2), reviewMapper.countProductReviews(productId));
        assertEquals(Long.valueOf(1), reviewMapper.countProductReviews(anotherProductId));
        assertEquals(Long.valueOf(0), reviewMapper.countProductReviews(productWithOnlyUnpublishedReviewsId));
    }

    @Test
    @Transactional
    void selectProductReviewSummaryAggregatesPublishedReviewsAndHandlesNoReviews() {
        long productId = insertProduct("Review summary integration product");
        long productWithoutReviewsId = insertProduct("Empty review summary integration product");

        long firstMemberId = insertMember("summary-first", "Sato", "First");
        long secondMemberId = insertMember("summary-second", "Tanaka", "Second");
        long unpublishedMemberId = insertMember("summary-hidden", "Kato", "Hidden");

        insertReview(firstMemberId, productId, 5, "published one", true, "2025-03-03 12:00:00+00");
        insertReview(secondMemberId, productId, 4, "published two", true, "2025-03-02 12:00:00+00");
        insertReview(unpublishedMemberId, productId, 1, "unpublished", false, "2025-03-01 12:00:00+00");

        ReviewSummaryView summary = reviewMapper.selectProductReviewSummary(productId);
        ReviewSummaryView emptySummary = reviewMapper.selectProductReviewSummary(productWithoutReviewsId);

        assertEquals(4.5, summary.getAverageRating(), 0.0001);
        assertEquals(Long.valueOf(2), summary.getReviewCount());
        assertNull(emptySummary.getAverageRating());
        assertEquals(Long.valueOf(0), emptySummary.getReviewCount());
    }

    @Test
    @Transactional
    void selectMemberProductReviewFindsTheMatchingReviewAndReturnsEmptyWhenMissing() {
        long productId = insertProduct("Member review integration product");
        long memberId = insertMember("member-review", "Sato", "Review");
        long memberWithoutReviewId = insertMember("member-without-review", "Tanaka", "None");
        insertReview(memberId, productId, 3, "unpublished member review", false, "2025-04-01 12:00:00+00");

        Optional<ProductReviewView> found = reviewMapper.selectMemberProductReview(memberId, productId);
        Optional<ProductReviewView> missing = reviewMapper.selectMemberProductReview(memberWithoutReviewId, productId);

        assertTrue(found.isPresent());
        assertEquals("unpublished member review", found.get().getTitle());
        assertEquals(Boolean.FALSE, found.get().getPublished());
        assertFalse(missing.isPresent());
    }

    @Test
    @Transactional
    void insertReviewCreatesPublishedReviewAndReturnsAffectedRowCount() {
        long productId = insertProduct("Review insert integration product");
        long memberId = insertMember("insert-review", "Sato", "Insert");
        ReviewForm form = new ReviewForm();
        form.setProductId(productId);
        form.setRating(5);
        form.setTitle("Inserted review");
        form.setBody("Inserted review body");

        int affectedRows = reviewMapper.insertReview(memberId, form);
        Optional<ProductReviewView> inserted = reviewMapper.selectMemberProductReview(memberId, productId);

        assertEquals(1, affectedRows);
        assertTrue(inserted.isPresent());
        assertEquals(Integer.valueOf(5), inserted.get().getRating());
        assertEquals("Inserted review", inserted.get().getTitle());
        assertEquals("Inserted review body", inserted.get().getBody());
        assertEquals(Boolean.TRUE, inserted.get().getPublished());
        assertNotNull(inserted.get().getCreatedAt());
        assertNotNull(inserted.get().getUpdatedAt());
    }

    @Test
    @Transactional
    void updateReviewUpdatesMatchingReviewAndReturnsZeroWhenNoRowMatches() {
        long productId = insertProduct("Review update integration product");
        long anotherProductId = insertProduct("Review update unmatched product");
        long memberId = insertMember("update-review", "Sato", "Update");
        insertReview(memberId, productId, 2, "Original review", true, "2025-05-01 12:00:00+00");

        ReviewForm form = new ReviewForm();
        form.setProductId(productId);
        form.setRating(4);
        form.setTitle("Updated review");
        form.setBody("Updated review body");

        int affectedRows = reviewMapper.updateReview(memberId, form);
        Optional<ProductReviewView> updated = reviewMapper.selectMemberProductReview(memberId, productId);

        ReviewForm unmatchedForm = new ReviewForm();
        unmatchedForm.setProductId(anotherProductId);
        unmatchedForm.setRating(5);
        unmatchedForm.setTitle("No matching review");
        unmatchedForm.setBody("No matching review body");
        int unmatchedRows = reviewMapper.updateReview(memberId, unmatchedForm);

        assertEquals(1, affectedRows);
        assertTrue(updated.isPresent());
        assertEquals(Integer.valueOf(4), updated.get().getRating());
        assertEquals("Updated review", updated.get().getTitle());
        assertEquals("Updated review body", updated.get().getBody());
        assertEquals(0, unmatchedRows);
    }

    private long insertProduct(String productName) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO products (product_name, category_id, sale_start_at)
                VALUES (?, 'desk', TIMESTAMPTZ '2020-01-01 00:00:00+00')
                RETURNING product_id
                """, Long.class, productName);
    }

    private long insertMember(String key, String lastName, String firstName) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO members (
                    personal_or_corporate, last_name, first_name, last_name_kana, first_name_kana,
                    email, gender, anniversary_date, password_hash, postal_code, prefecture,
                    city, address_line, delivery_floor, has_elevator, daytime_phone
                ) VALUES (
                    'personal', ?, ?, 'Test', 'User', ?, 'no_answer', DATE '2000-01-01',
                    'integration-test-hash', '1000001', 'Tokyo', 'Chiyoda', '1-1', 0, FALSE, '0312345678'
                )
                RETURNING member_id
                """, Long.class, lastName, firstName, key + "@review-test.invalid");
    }

    private void insertReview(
            long memberId,
            long productId,
            int rating,
            String title,
            boolean published,
            String createdAt) {
        jdbcTemplate.update("""
                INSERT INTO product_review (
                    member_id, product_id, rating, title, body, published, created_at, updated_at
                ) VALUES (?, ?, ?, ?, 'Integration test review body', ?, ?::timestamptz, ?::timestamptz)
                """, memberId, productId, rating, title, published, createdAt, createdAt);
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Required environment variable is not set: " + name);
        }
        return value;
    }
}
