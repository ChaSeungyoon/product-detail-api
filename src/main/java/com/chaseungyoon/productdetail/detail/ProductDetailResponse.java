package com.chaseungyoon.productdetail.detail;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.chaseungyoon.productdetail.benefit.BenefitResult;
import com.chaseungyoon.productdetail.product.ProductResponse;
import com.chaseungyoon.productdetail.product.SaleStatus;
import com.chaseungyoon.productdetail.review.ReviewSummary;
import com.chaseungyoon.productdetail.stock.StockInfo;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * 상품 상세 응답 DTO.
 *
 * <p>금액(정가, 혜택가, 할인 금액)은 모두 원 단위(scale 0)로 응답한다.</p>
 */
public record ProductDetailResponse(
		Long productId,
		String name,
		SaleStatus saleStatus,
		Integer maxOrderQuantity,
		Price price,
		Stock stock,
		Review review
) {

	public static ProductDetailResponse of(ProductResponse product, BenefitResult benefit, StockInfo stock,
			ReviewSummary review) {
		return new ProductDetailResponse(
				product.productId(),
				product.name(),
				product.saleStatus(),
				product.maxOrderQuantity(),
				Price.from(benefit),
				new Stock(stock.available(), stock.quantity()),
				Review.from(review));
	}

	/**
	 * 가격 정보.
	 *
	 * @param appliedCoupon 적용된 쿠폰. 적용할 쿠폰이 없으면 {@code null}로 응답한다(필드는 남긴다)
	 */
	public record Price(BigDecimal listPrice, BigDecimal benefitPrice, AppliedCoupon appliedCoupon) {

		static Price from(BenefitResult benefit) {
			AppliedCoupon coupon = benefit.hasAppliedCoupon()
					? new AppliedCoupon(benefit.appliedCoupon().couponId(), benefit.appliedCoupon().name(),
							benefit.discountAmount())
					: null;
			// BenefitResult는 정가를 입력값 그대로 담는다. 계산기가 원 단위임을 이미 검증했으므로 버려지는 금액 없이 scale만 0으로 맞춘다
			BigDecimal listPrice = benefit.listPrice().setScale(0, RoundingMode.UNNECESSARY);
			return new Price(listPrice, benefit.benefitPrice(), coupon);
		}

	}

	public record AppliedCoupon(Long couponId, String name, BigDecimal discountAmount) {
	}

	public record Stock(boolean available, int quantity) {
	}

	/**
	 * 리뷰 요약. 값이 {@code null}인 필드는 응답에서 뺀다.
	 * 리뷰 서비스 장애로 폴백하면 {@code { "reviewAvailable": false }}만 나간다.
	 * (리뷰 서비스가 성공했지만 리뷰가 0개라 평점이 없을 때도 {@code averageRating}은 빠진다)
	 */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record Review(boolean reviewAvailable, BigDecimal averageRating, Integer reviewCount) {

		static Review from(ReviewSummary summary) {
			return new Review(summary.reviewAvailable(), summary.averageRating(), summary.reviewCount());
		}

	}

}
