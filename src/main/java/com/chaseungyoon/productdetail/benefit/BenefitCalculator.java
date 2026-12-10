package com.chaseungyoon.productdetail.benefit;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.chaseungyoon.productdetail.common.WonAmounts;

import org.springframework.stereotype.Component;

/**
 * 혜택가(쿠폰 적용가) 계산기.
 *
 * <p>규칙</p>
 * <ol>
 *   <li>사용 시작 시각 이상, 종료 시각 이하인 쿠폰만 유효하다.</li>
 *   <li>정가가 최소 주문금액 미만이면 적용할 수 없다(같으면 적용 가능).</li>
 *   <li>정률: 정가 × 할인율 / 100, 원 단위 미만 버림.</li>
 *   <li>최대 할인금액이 있으면 그 값을 넘지 않게 제한한다.</li>
 *   <li>할인 금액은 정가를 넘지 않는다(혜택가는 0원 이상).</li>
 *   <li>할인 금액이 0원인 쿠폰은 적용하지 않는다.</li>
 *   <li>적용 가능한 쿠폰 중 할인 금액이 가장 큰 1장만 적용하고, 같으면 쿠폰 ID가 작은 쿠폰을 고른다.</li>
 *   <li>적용할 쿠폰이 없으면 혜택가 = 정가.</li>
 * </ol>
 *
 * <p>현재 시각은 주입받은 {@link Clock}에서 읽으므로 테스트에서 고정할 수 있다.</p>
 */
@Component
public class BenefitCalculator {

	private static final BigDecimal PERCENT_DIVISOR = BigDecimal.valueOf(100);

	/** 할인 금액이 큰 순서, 같으면 쿠폰 ID가 작은 순서. */
	private static final Comparator<CouponDiscount> BEST_FIRST =
			Comparator.comparing(CouponDiscount::discountAmount, Comparator.reverseOrder())
					.thenComparing(candidate -> candidate.coupon().couponId());

	private final Clock clock;

	public BenefitCalculator(Clock clock) {
		this.clock = clock;
	}

	/**
	 * 정가와 쿠폰 목록으로 혜택가를 계산한다.
	 *
	 * @param listPrice 정가 (0 이상, 원 단위. 3000.50처럼 원 미만이 있으면 거부, 3000.00은 허용)
	 * @param coupons   후보 쿠폰 목록 (비어 있을 수 있음, {@code null} 불가)
	 * @return 계산 결과. 할인 금액과 혜택가는 원 단위(scale 0)
	 */
	public BenefitResult calculate(BigDecimal listPrice, List<Coupon> coupons) {
		if (listPrice == null || listPrice.signum() < 0) {
			throw new IllegalArgumentException("정가는 0 이상이어야 합니다: " + listPrice);
		}
		WonAmounts.requireWholeWon(listPrice, "정가");
		if (coupons == null) {
			throw new IllegalArgumentException("쿠폰 목록은 null일 수 없습니다.");
		}

		LocalDateTime now = LocalDateTime.now(clock);

		Optional<CouponDiscount> best = coupons.stream()
				.filter(coupon -> isWithinPeriod(coupon, now))
				.filter(coupon -> meetsMinOrderAmount(coupon, listPrice))
				.map(coupon -> new CouponDiscount(coupon, calculateDiscount(coupon, listPrice)))
				.filter(candidate -> candidate.discountAmount().signum() > 0)
				.min(BEST_FIRST);

		return best
				.map(candidate -> BenefitResult.applied(listPrice, candidate.discountAmount(), candidate.coupon()))
				.orElseGet(() -> BenefitResult.noCoupon(listPrice));
	}

	/** 사용 시작 시각 이상, 종료 시각 이하인지 확인한다(양 끝 포함). */
	private boolean isWithinPeriod(Coupon coupon, LocalDateTime now) {
		return !now.isBefore(coupon.startAt()) && !now.isAfter(coupon.endAt());
	}

	/** 정가가 최소 주문금액 이상인지 확인한다. */
	private boolean meetsMinOrderAmount(Coupon coupon, BigDecimal listPrice) {
		return listPrice.compareTo(coupon.minOrderAmount()) >= 0;
	}

	/** 쿠폰 1장의 할인 금액을 계산한다. 결과는 원 단위(scale 0)이다. */
	private BigDecimal calculateDiscount(Coupon coupon, BigDecimal listPrice) {
		BigDecimal discount = switch (coupon.discountType()) {
			case RATE -> listPrice.multiply(coupon.discountValue())
					.divide(PERCENT_DIVISOR, 0, RoundingMode.DOWN);
			case AMOUNT -> coupon.discountValue();
		};

		if (coupon.hasMaxDiscountAmount()) {
			discount = discount.min(coupon.maxDiscountAmount());
		}
		discount = discount.min(listPrice);

		return discount.setScale(0, RoundingMode.DOWN);
	}

	/** 계산 중에만 쓰는 쿠폰-할인 금액 쌍. */
	private record CouponDiscount(Coupon coupon, BigDecimal discountAmount) {
	}

}
