package com.chaseungyoon.productdetail.mockreview;

import java.math.BigDecimal;

/**
 * 가짜 리뷰 서비스의 리뷰 요약 응답.
 *
 * @param productId     상품 ID
 * @param averageRating 평균 평점 (리뷰가 없으면 {@code null})
 * @param reviewCount   리뷰 수
 */
public record MockReviewSummaryResponse(Long productId, BigDecimal averageRating, int reviewCount) {
}
