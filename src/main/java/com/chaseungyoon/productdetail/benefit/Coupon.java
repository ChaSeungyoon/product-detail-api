package com.chaseungyoon.productdetail.benefit;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.chaseungyoon.productdetail.common.WonAmounts;

/**
 * 쿠폰 도메인 객체.
 *
 * <p>2단계에서는 DB에 저장하지 않고 계산기 입력값으로만 쓴다.
 * 잘못된 값으로는 만들 수 없도록 생성 시점에 검증하고, 위반하면 {@link IllegalArgumentException}을 던진다.
 * 원 단위 금액(정액 할인 값, 최소 주문금액, 최대 할인금액)에 원 미만이 있으면 거부한다(3000.00처럼 scale만 있는 값은 허용).</p>
 *
 * @param couponId          쿠폰 ID (할인 금액이 같을 때 작은 ID가 우선)
 * @param name              쿠폰 이름
 * @param discountType      할인 방식 (정률/정액)
 * @param discountValue     할인 값. 정률이면 퍼센트(0 초과 100 이하, 소수 허용), 정액이면 원 단위 금액(0 초과)
 * @param minOrderAmount    최소 주문금액 (0 이상, 원 단위). 정가가 이 값 이상이어야 적용 가능
 * @param maxDiscountAmount 최대 할인금액 (0 초과, 원 단위). {@code null}이면 상한 없음
 * @param startAt           사용 시작 시각 (이 시각 포함)
 * @param endAt             사용 종료 시각 (이 시각 포함)
 */
public record Coupon(
		Long couponId,
		String name,
		DiscountType discountType,
		BigDecimal discountValue,
		BigDecimal minOrderAmount,
		BigDecimal maxDiscountAmount,
		LocalDateTime startAt,
		LocalDateTime endAt
) {

	private static final BigDecimal MAX_RATE_PERCENT = BigDecimal.valueOf(100);

	public Coupon {
		requireNonNull(couponId, "couponId");
		requireNonNull(name, "name");
		requireNonNull(discountType, "discountType");
		requireNonNull(discountValue, "discountValue");
		requireNonNull(minOrderAmount, "minOrderAmount");
		requireNonNull(startAt, "startAt");
		requireNonNull(endAt, "endAt");

		if (discountValue.signum() <= 0) {
			throw new IllegalArgumentException("할인 값은 0보다 커야 합니다: " + discountValue);
		}
		if (discountType == DiscountType.RATE && discountValue.compareTo(MAX_RATE_PERCENT) > 0) {
			throw new IllegalArgumentException("정률 할인 값은 100 이하여야 합니다: " + discountValue);
		}
		if (minOrderAmount.signum() < 0) {
			throw new IllegalArgumentException("최소 주문금액은 0 이상이어야 합니다: " + minOrderAmount);
		}
		if (maxDiscountAmount != null && maxDiscountAmount.signum() <= 0) {
			throw new IllegalArgumentException("최대 할인금액은 0보다 커야 합니다: " + maxDiscountAmount);
		}
		// 원 단위 금액에 원 미만이 있으면 거부한다. 정률 할인 값(퍼센트)은 12.5 같은 소수를 허용한다.
		if (discountType == DiscountType.AMOUNT) {
			WonAmounts.requireWholeWon(discountValue, "정액 할인 값");
		}
		WonAmounts.requireWholeWon(minOrderAmount, "최소 주문금액");
		if (maxDiscountAmount != null) {
			WonAmounts.requireWholeWon(maxDiscountAmount, "최대 할인금액");
		}
		if (startAt.isAfter(endAt)) {
			throw new IllegalArgumentException(
					"사용 시작 시각이 종료 시각보다 늦을 수 없습니다: " + startAt + " > " + endAt);
		}
	}

	/** 최대 할인금액이 설정되어 있는지 여부. */
	public boolean hasMaxDiscountAmount() {
		return maxDiscountAmount != null;
	}

	private static void requireNonNull(Object value, String fieldName) {
		if (value == null) {
			throw new IllegalArgumentException(fieldName + "은(는) 필수입니다.");
		}
	}

}
