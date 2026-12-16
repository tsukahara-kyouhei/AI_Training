package jp.co.skig.officeorder.service.review;

import jp.co.skig.officeorder.model.review.ProductReviewPage;
import jp.co.skig.officeorder.model.review.ProductReviewView;
import jp.co.skig.officeorder.model.review.ReviewForm;
import jp.co.skig.officeorder.model.review.ReviewSummaryView;
import jp.co.skig.officeorder.repository.OrderRepository;
import jp.co.skig.officeorder.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ReviewServiceTest {

    private ReviewRepository reviewRepository;
    private OrderRepository orderRepository;
    private ReviewService service;

    @BeforeEach
    void setUp() {
        reviewRepository = Mockito.mock(ReviewRepository.class);
        orderRepository = Mockito.mock(OrderRepository.class);
        service = new ReviewService(reviewRepository, orderRepository);
    }

    @Test
    void getProductReviewSummary_shouldDelegateToRepository() {
        Long productId = 10L;
        ReviewSummaryView expected = new ReviewSummaryView();
        expected.setAverageRating(4.5);
        expected.setReviewCount(3L);
        when(reviewRepository.findProductReviewSummary(productId)).thenReturn(expected);

        ReviewSummaryView actual = service.getProductReviewSummary(productId);

        assertSame(expected, actual);
        verify(reviewRepository).findProductReviewSummary(productId);
    }

    @Test
    void getProductReviews_shouldReturnPageWithReviewsAndTotalCount() {
        Long productId = 10L;
        int limit = 5;
        int offset = 10;
        List<ProductReviewView> reviews = List.of(new ProductReviewView(), new ProductReviewView());
        when(reviewRepository.findProductReviews(productId, limit, offset)).thenReturn(reviews);
        when(reviewRepository.countProductReviews(productId)).thenReturn(12L);

        ProductReviewPage page = service.getProductReviews(productId, limit, offset);

        assertSame(reviews, page.getItems());
        assertEquals(12L, page.getTotalCount());
        verify(reviewRepository).findProductReviews(productId, limit, offset);
        verify(reviewRepository).countProductReviews(productId);
    }

    @Test
    void getProductReviews_shouldReturnEmptyPageWhenNoReviews() {
        Long productId = 10L;
        when(reviewRepository.findProductReviews(productId, 5, 0)).thenReturn(List.of());
        when(reviewRepository.countProductReviews(productId)).thenReturn(0L);

        ProductReviewPage page = service.getProductReviews(productId, 5, 0);

        assertTrue(page.getItems().isEmpty());
        assertEquals(0L, page.getTotalCount());
    }

    @Test
    void getMemberReview_shouldReturnReviewWhenExists() {
        Long memberId = 20L;
        Long productId = 10L;
        Optional<ProductReviewView> expected = Optional.of(new ProductReviewView());
        when(reviewRepository.findMemberProductReview(memberId, productId)).thenReturn(expected);

        Optional<ProductReviewView> actual = service.getMemberReview(memberId, productId);

        assertSame(expected, actual);
        verify(reviewRepository).findMemberProductReview(memberId, productId);
    }

    @Test
    void getMemberReview_shouldReturnEmptyWhenReviewDoesNotExist() {
        Long memberId = 20L;
        Long productId = 10L;
        when(reviewRepository.findMemberProductReview(memberId, productId)).thenReturn(Optional.empty());

        Optional<ProductReviewView> actual = service.getMemberReview(memberId, productId);

        assertFalse(actual.isPresent());
    }

    @Test
    void hasPurchasedProduct_shouldReturnTrueWhenPurchased() {
        Long memberId = 20L;
        Long productId = 10L;
        when(orderRepository.hasPurchasedProduct(memberId, productId)).thenReturn(true);

        assertTrue(service.hasPurchasedProduct(memberId, productId));

        verify(orderRepository).hasPurchasedProduct(memberId, productId);
    }

    @Test
    void hasPurchasedProduct_shouldReturnFalseWhenNotPurchased() {
        Long memberId = 20L;
        Long productId = 10L;
        when(orderRepository.hasPurchasedProduct(memberId, productId)).thenReturn(false);

        assertFalse(service.hasPurchasedProduct(memberId, productId));
    }

    @Test
    void saveOrUpdateReview_shouldUpdateWhenReviewExists() {
        Long memberId = 20L;
        ReviewForm form = new ReviewForm();
        form.setProductId(10L);
        when(reviewRepository.findMemberProductReview(memberId, form.getProductId()))
                .thenReturn(Optional.of(new ProductReviewView()));

        service.saveOrUpdateReview(memberId, form);

        verify(reviewRepository).updateReview(memberId, form);
        verify(reviewRepository, never()).insertReview(memberId, form);
    }

    @Test
    void saveOrUpdateReview_shouldInsertWhenReviewDoesNotExist() {
        Long memberId = 20L;
        ReviewForm form = new ReviewForm();
        form.setProductId(10L);
        when(reviewRepository.findMemberProductReview(memberId, form.getProductId()))
                .thenReturn(Optional.empty());

        service.saveOrUpdateReview(memberId, form);

        verify(reviewRepository).insertReview(memberId, form);
        verify(reviewRepository, never()).updateReview(memberId, form);
    }
}
