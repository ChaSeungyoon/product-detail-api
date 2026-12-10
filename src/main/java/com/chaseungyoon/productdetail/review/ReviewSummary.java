package com.chaseungyoon.productdetail.review;

import java.math.BigDecimal;

/**
 * 리뷰 요약. 리뷰 서비스 호출에 실패하면 {@link #unavailable()}을 쓴다.
 *
 * @param reviewAvailable 리뷰 정보를 가져왔는지 여부. {@code false}면 나머지 값은 {@code null}
 * @param averageRating   평균 평점 (리뷰가 없거나 가져오지 못했으면 {@code null})
 * @param reviewCount     리뷰 수 (가져오지 못했으면 {@code null})
 */
public record ReviewSummary(boolean reviewAvailable, BigDecimal averageRating, Integer reviewCount) {

	private static final ReviewSummary UNAVAILABLE = new ReviewSummary(false, null, null);

	public static ReviewSummary available(BigDecimal averageRating, int reviewCount) {
		return new ReviewSummary(true, averageRating, reviewCount);
	}

	public static ReviewSummary unavailable() {
		return UNAVAILABLE;
	}

}
