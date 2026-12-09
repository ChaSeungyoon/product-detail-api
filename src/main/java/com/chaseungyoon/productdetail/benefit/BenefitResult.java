package com.chaseungyoon.productdetail.benefit;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 혜택가 계산 결과.
 *
 * <p>{@code discountAmount}와 {@code benefitPrice}는 항상 원 단위(scale 0)이다.
 * {@code listPrice}는 입력받은 값을 그대로 담는다.</p>
 *
 * @param listPrice      정가 (입력값 그대로)
 * @param discountAmount 할인 금액 (scale 0)
 * @param benefitPrice   혜택가 = 정가 - 할인 금액 (scale 0, 0원 이상)
 * @param appliedCoupon  적용된 쿠폰. 적용할 쿠폰이 없으면 {@code null}
 */
public record BenefitResult(
		BigDecimal listPrice,
		BigDecimal discountAmount,
		BigDecimal benefitPrice,
		Coupon appliedCoupon
) {

	/** 적용할 쿠폰이 없을 때의 결과: 할인 0원, 혜택가 = 정가. */
	public static BenefitResult noCoupon(BigDecimal listPrice) {
		return new BenefitResult(listPrice, BigDecimal.ZERO, toWon(listPrice), null);
	}

	/** 쿠폰을 적용했을 때의 결과. 할인 금액과 혜택가를 원 단위로 맞춘다. */
	public static BenefitResult applied(BigDecimal listPrice, BigDecimal discountAmount, Coupon coupon) {
		BigDecimal discount = toWon(discountAmount);
		BigDecimal benefitPrice = toWon(listPrice.subtract(discount));
		return new BenefitResult(listPrice, discount, benefitPrice, coupon);
	}

	/** 쿠폰이 적용되었는지 여부. */
	public boolean hasAppliedCoupon() {
		return appliedCoupon != null;
	}

	/**
	 * scale을 0으로 맞춘다(예: 3000.00 → 3000).
	 * 입력 금액은 원 단위로 검증되어 있으므로 여기서 실제로 버려지는 금액은 없다.
	 */
	private static BigDecimal toWon(BigDecimal amount) {
		return amount.setScale(0, RoundingMode.DOWN);
	}

}
