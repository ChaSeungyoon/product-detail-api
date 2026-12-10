package com.chaseungyoon.productdetail.benefit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * {@link BenefitCalculator} 단위 테스트 (Spring 없이 실행).
 *
 * <p>현재 시각은 2026-12-10 12:00:00 (Asia/Seoul)로 고정한다.
 * 금액은 오차 없이 정확한 값으로 비교한다. 대부분은 {@code isEqualByComparingTo}(값 비교)를 쓰고,
 * "결과 금액 자릿수" 묶음에서는 {@code isEqualTo}(BigDecimal.equals)로 scale까지 비교한다.</p>
 */
class BenefitCalculatorTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 10, 12, 0, 0);
	private static final Clock FIXED_CLOCK = Clock.fixed(NOW.atZone(SEOUL).toInstant(), SEOUL);

	/** 기본 유효기간: 어제 ~ 내일 (현재 시각을 넉넉히 포함). */
	private static final LocalDateTime DEFAULT_START = NOW.minusDays(1);
	private static final LocalDateTime DEFAULT_END = NOW.plusDays(1);

	private final BenefitCalculator calculator = new BenefitCalculator(FIXED_CLOCK);

	@Nested
	@DisplayName("정률 할인과 원 단위 미만 버림")
	class RateDiscount {

		@Test
		void 정률_쿠폰은_정가에_할인율을_곱한_금액만큼_할인한다() {
			Coupon coupon = rateCoupon(1L, "10", "0", null);

			BenefitResult result = calculator.calculate(won("59000"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualByComparingTo("5900");
			assertThat(result.benefitPrice()).isEqualByComparingTo("53100");
			assertThat(result.appliedCoupon()).isEqualTo(coupon);
		}

		@Test
		void 정률_할인_금액의_원_단위_미만은_버린다() {
			// 12,345 × 15% = 1,851.75 → 1,851
			Coupon coupon = rateCoupon(1L, "15", "0", null);

			BenefitResult result = calculator.calculate(won("12345"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualByComparingTo("1851");
			assertThat(result.benefitPrice()).isEqualByComparingTo("10494");
		}

		@Test
		void 버림_결과_할인_금액이_0원이면_쿠폰을_적용하지_않는다() {
			// 9 × 10% = 0.9 → 0원
			Coupon coupon = rateCoupon(1L, "10", "0", null);

			BenefitResult result = calculator.calculate(won("9"), List.of(coupon));

			assertNoCoupon(result, "9");
		}

	}

	@Nested
	@DisplayName("최대 할인금액 상한")
	class MaxDiscountCap {

		@Test
		void 할인_금액이_상한_직전이면_그대로_할인한다() {
			// 99,990 × 10% = 9,999 (상한 10,000 직전)
			Coupon coupon = rateCoupon(1L, "10", "0", "10000");

			BenefitResult result = calculator.calculate(won("99990"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualByComparingTo("9999");
			assertThat(result.benefitPrice()).isEqualByComparingTo("89991");
		}

		@Test
		void 할인_금액이_상한과_같으면_그대로_할인한다() {
			// 100,000 × 10% = 10,000 (상한과 같음)
			Coupon coupon = rateCoupon(1L, "10", "0", "10000");

			BenefitResult result = calculator.calculate(won("100000"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualByComparingTo("10000");
			assertThat(result.benefitPrice()).isEqualByComparingTo("90000");
		}

		@Test
		void 할인_금액이_상한을_초과하면_상한으로_제한한다() {
			// 100,010 × 10% = 10,001 → 상한 10,000으로 제한
			Coupon coupon = rateCoupon(1L, "10", "0", "10000");

			BenefitResult result = calculator.calculate(won("100010"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualByComparingTo("10000");
			assertThat(result.benefitPrice()).isEqualByComparingTo("90010");
		}

		@Test
		void 상한이_없으면_할인_금액을_제한하지_않는다() {
			Coupon coupon = rateCoupon(1L, "50", "0", null);

			BenefitResult result = calculator.calculate(won("200000"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualByComparingTo("100000");
			assertThat(result.benefitPrice()).isEqualByComparingTo("100000");
		}

	}

	@Nested
	@DisplayName("정액 할인")
	class AmountDiscount {

		@Test
		void 정액_쿠폰은_할인_값만큼_할인한다() {
			Coupon coupon = amountCoupon(1L, "3000", "0");

			BenefitResult result = calculator.calculate(won("59000"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualByComparingTo("3000");
			assertThat(result.benefitPrice()).isEqualByComparingTo("56000");
		}

		@Test
		void 정액_할인_값이_정가와_같으면_혜택가는_0원이다() {
			Coupon coupon = amountCoupon(1L, "3000", "0");

			BenefitResult result = calculator.calculate(won("3000"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualByComparingTo("3000");
			assertThat(result.benefitPrice()).isEqualByComparingTo("0");
		}

		@Test
		void 정액_할인_값이_정가보다_크면_정가까지만_할인한다() {
			Coupon coupon = amountCoupon(1L, "5000", "0");

			BenefitResult result = calculator.calculate(won("3000"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualByComparingTo("3000");
			assertThat(result.benefitPrice()).isEqualByComparingTo("0");
		}

	}

	@Nested
	@DisplayName("최소 주문금액")
	class MinOrderAmount {

		private final Coupon coupon = amountCoupon(1L, "1000", "30000");

		@Test
		void 정가가_최소_주문금액_직전이면_적용하지_않는다() {
			BenefitResult result = calculator.calculate(won("29999"), List.of(coupon));

			assertNoCoupon(result, "29999");
		}

		@Test
		void 정가가_최소_주문금액과_같으면_적용한다() {
			BenefitResult result = calculator.calculate(won("30000"), List.of(coupon));

			assertThat(result.appliedCoupon()).isEqualTo(coupon);
			assertThat(result.benefitPrice()).isEqualByComparingTo("29000");
		}

		@Test
		void 정가가_최소_주문금액_직후이면_적용한다() {
			BenefitResult result = calculator.calculate(won("30001"), List.of(coupon));

			assertThat(result.appliedCoupon()).isEqualTo(coupon);
			assertThat(result.benefitPrice()).isEqualByComparingTo("29001");
		}

	}

	@Nested
	@DisplayName("사용 시작 시각")
	class StartAt {

		@Test
		void 시작_시각이_현재보다_1초_뒤이면_아직_시작_전이라_제외한다() {
			Coupon coupon = periodCoupon(NOW.plusSeconds(1), DEFAULT_END);

			BenefitResult result = calculator.calculate(won("10000"), List.of(coupon));

			assertNoCoupon(result, "10000");
		}

		@Test
		void 시작_시각이_현재와_같으면_적용한다() {
			Coupon coupon = periodCoupon(NOW, DEFAULT_END);

			BenefitResult result = calculator.calculate(won("10000"), List.of(coupon));

			assertThat(result.appliedCoupon()).isEqualTo(coupon);
		}

		@Test
		void 시작_시각이_현재보다_1초_전이면_적용한다() {
			Coupon coupon = periodCoupon(NOW.minusSeconds(1), DEFAULT_END);

			BenefitResult result = calculator.calculate(won("10000"), List.of(coupon));

			assertThat(result.appliedCoupon()).isEqualTo(coupon);
		}

	}

	@Nested
	@DisplayName("사용 종료 시각")
	class EndAt {

		@Test
		void 종료_시각이_현재보다_1초_뒤이면_적용한다() {
			Coupon coupon = periodCoupon(DEFAULT_START, NOW.plusSeconds(1));

			BenefitResult result = calculator.calculate(won("10000"), List.of(coupon));

			assertThat(result.appliedCoupon()).isEqualTo(coupon);
		}

		@Test
		void 종료_시각이_현재와_같으면_적용한다() {
			Coupon coupon = periodCoupon(DEFAULT_START, NOW);

			BenefitResult result = calculator.calculate(won("10000"), List.of(coupon));

			assertThat(result.appliedCoupon()).isEqualTo(coupon);
		}

		@Test
		void 종료_시각이_현재보다_1초_전이면_만료되어_제외한다() {
			Coupon coupon = periodCoupon(DEFAULT_START, NOW.minusSeconds(1));

			BenefitResult result = calculator.calculate(won("10000"), List.of(coupon));

			assertNoCoupon(result, "10000");
		}

	}

	@Nested
	@DisplayName("쿠폰 선택")
	class CouponSelection {

		@Test
		void 적용_가능한_쿠폰_중_할인_금액이_가장_큰_쿠폰_1장만_적용한다() {
			// 정가 50,000 기준: 5% = 2,500 / 정액 3,000 / 10% = 5,000
			Coupon rate5 = rateCoupon(1L, "5", "0", null);
			Coupon amount3000 = amountCoupon(2L, "3000", "0");
			Coupon rate10 = rateCoupon(3L, "10", "0", null);

			BenefitResult result = calculator.calculate(won("50000"), List.of(rate5, amount3000, rate10));

			assertThat(result.appliedCoupon()).isEqualTo(rate10);
			assertThat(result.discountAmount()).isEqualByComparingTo("5000");
			assertThat(result.benefitPrice()).isEqualByComparingTo("45000");
		}

		@Test
		void 할인율이_높아도_상한을_적용한_실제_할인_금액으로_비교한다() {
			// 정가 100,000 기준: 30%(=30,000)지만 상한 5,000 / 정액 8,000 → 정액이 더 크다
			Coupon cappedRate = rateCoupon(1L, "30", "0", "5000");
			Coupon amount8000 = amountCoupon(2L, "8000", "0");

			BenefitResult result = calculator.calculate(won("100000"), List.of(cappedRate, amount8000));

			assertThat(result.appliedCoupon()).isEqualTo(amount8000);
			assertThat(result.discountAmount()).isEqualByComparingTo("8000");
		}

		@Test
		void 할인_금액이_가장_큰_쿠폰이_적용_불가면_그다음_쿠폰을_적용한다() {
			Coupon expired = new Coupon(1L, "만료된 큰 쿠폰", DiscountType.AMOUNT, won("20000"), won("0"), null,
					DEFAULT_START, NOW.minusSeconds(1));
			Coupon tooHighMinOrder = amountCoupon(2L, "15000", "60000");
			Coupon available = amountCoupon(3L, "2000", "0");

			BenefitResult result = calculator.calculate(won("50000"),
					List.of(expired, tooHighMinOrder, available));

			assertThat(result.appliedCoupon()).isEqualTo(available);
			assertThat(result.benefitPrice()).isEqualByComparingTo("48000");
		}

		@Test
		void 할인_금액이_같으면_쿠폰_ID가_작은_쿠폰을_적용한다() {
			// 정가 30,000 기준: ID 20 정액 3,000 / ID 10 정률 10% = 3,000 (같음). 목록에는 ID 20을 먼저 넣는다.
			Coupon id20 = amountCoupon(20L, "3000", "0");
			Coupon id10 = rateCoupon(10L, "10", "0", null);

			BenefitResult result = calculator.calculate(won("30000"), List.of(id20, id10));

			assertThat(result.appliedCoupon()).isEqualTo(id10);
			assertThat(result.discountAmount()).isEqualByComparingTo("3000");
		}

	}

	@Nested
	@DisplayName("적용할 쿠폰 없음")
	class NoApplicableCoupon {

		@Test
		void 쿠폰_목록이_비어_있으면_혜택가는_정가이고_적용_쿠폰이_없다() {
			BenefitResult result = calculator.calculate(won("59000"), List.of());

			assertNoCoupon(result, "59000");
		}

		@Test
		void 모든_쿠폰이_적용_불가면_혜택가는_정가이고_적용_쿠폰이_없다() {
			Coupon notStarted = periodCoupon(NOW.plusSeconds(1), DEFAULT_END);
			Coupon tooHighMinOrder = amountCoupon(2L, "1000", "100000");

			BenefitResult result = calculator.calculate(won("59000"), List.of(notStarted, tooHighMinOrder));

			assertNoCoupon(result, "59000");
		}

	}

	@Nested
	@DisplayName("결과 금액 자릿수")
	class ResultScale {

		// 이 묶음은 isEqualTo(BigDecimal.equals)로 값과 scale을 함께 비교한다.

		@Test
		void 정가와_정액_값의_scale이_2여도_결과는_scale_0이다() {
			Coupon coupon = amountCoupon(1L, "3000.00", "0");

			BenefitResult result = calculator.calculate(new BigDecimal("59000.00"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualTo(new BigDecimal("3000"));
			assertThat(result.benefitPrice()).isEqualTo(new BigDecimal("56000"));
		}

		@Test
		void 정률_할인에서_정가의_scale이_2여도_결과는_scale_0이다() {
			// 12,345.00 × 15% = 1,851.75 → 1,851
			Coupon coupon = rateCoupon(1L, "15", "0", null);

			BenefitResult result = calculator.calculate(new BigDecimal("12345.00"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualTo(new BigDecimal("1851"));
			assertThat(result.benefitPrice()).isEqualTo(new BigDecimal("10494"));
		}

		@Test
		void 상한_값의_scale이_2여도_결과는_scale_0이다() {
			Coupon coupon = rateCoupon(1L, "10", "0", "10000.00");

			BenefitResult result = calculator.calculate(new BigDecimal("100010.00"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualTo(new BigDecimal("10000"));
			assertThat(result.benefitPrice()).isEqualTo(new BigDecimal("90010"));
		}

		@Test
		void 정액이_정가보다_커서_혜택가가_0원이어도_scale_0이다() {
			Coupon coupon = amountCoupon(1L, "5000.00", "0");

			BenefitResult result = calculator.calculate(new BigDecimal("3000.00"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualTo(new BigDecimal("3000"));
			assertThat(result.benefitPrice()).isEqualTo(new BigDecimal("0"));
		}

		@Test
		void 적용할_쿠폰이_없어도_할인_금액과_혜택가는_scale_0이다() {
			BenefitResult result = calculator.calculate(new BigDecimal("59000.00"), List.of());

			assertThat(result.discountAmount()).isEqualTo(new BigDecimal("0"));
			assertThat(result.benefitPrice()).isEqualTo(new BigDecimal("59000"));
			assertThat(result.appliedCoupon()).isNull();
		}

	}

	@Nested
	@DisplayName("잘못된 입력")
	class InvalidInput {

		@Test
		void 정가가_null이면_예외가_발생한다() {
			assertThatThrownBy(() -> calculator.calculate(null, List.of()))
					.isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		void 정가가_음수이면_예외가_발생한다() {
			assertThatThrownBy(() -> calculator.calculate(won("-1"), List.of()))
					.isInstanceOf(IllegalArgumentException.class);
		}

		@Test
		void 쿠폰_목록이_null이면_예외가_발생한다() {
			assertThatThrownBy(() -> calculator.calculate(won("10000"), null))
					.isInstanceOf(IllegalArgumentException.class);
		}

	}

	@Nested
	@DisplayName("원 미만 금액 정책")
	class WonUnitPolicy {

		// 원 단위 금액에 원 미만이 있으면 거부하고, 3000.00처럼 scale만 있는 값은 허용한다.
		// 허용 케이스는 isEqualTo(BigDecimal.equals)로 값과 scale을 함께 비교한다.

		@Test
		void 정가에_원_미만이_있으면_예외가_발생한다() {
			Coupon coupon = amountCoupon(1L, "1000", "0");

			assertThatThrownBy(() -> calculator.calculate(new BigDecimal("3000.50"), List.of(coupon)))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("정가");
		}

		@Test
		void 정가가_3000_00처럼_scale만_있으면_허용하고_결과는_scale_0이다() {
			Coupon coupon = amountCoupon(1L, "1000", "0");

			BenefitResult result = calculator.calculate(new BigDecimal("3000.00"), List.of(coupon));

			assertThat(result.appliedCoupon()).isEqualTo(coupon);
			assertThat(result.discountAmount()).isEqualTo(new BigDecimal("1000"));
			assertThat(result.benefitPrice()).isEqualTo(new BigDecimal("2000"));
		}

		@Test
		void 정액_쿠폰_값에_원_미만이_있으면_쿠폰을_만들_수_없다() {
			assertThatThrownBy(() -> amountCoupon(1L, "3000.50", "0"))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageContaining("정액 할인 값");
		}

		@Test
		void 정액_쿠폰_값이_3000_00처럼_scale만_있으면_허용하고_결과는_scale_0이다() {
			Coupon coupon = amountCoupon(1L, "3000.00", "0");

			BenefitResult result = calculator.calculate(won("10000"), List.of(coupon));

			assertThat(result.appliedCoupon()).isEqualTo(coupon);
			assertThat(result.discountAmount()).isEqualTo(new BigDecimal("3000"));
			assertThat(result.benefitPrice()).isEqualTo(new BigDecimal("7000"));
		}

		@Test
		void 정률_할인_값은_12_5처럼_소수여도_허용한다() {
			// 10,000 × 12.5% = 1,250
			Coupon coupon = rateCoupon(1L, "12.5", "0", null);

			BenefitResult result = calculator.calculate(won("10000"), List.of(coupon));

			assertThat(result.discountAmount()).isEqualTo(new BigDecimal("1250"));
			assertThat(result.benefitPrice()).isEqualTo(new BigDecimal("8750"));
		}

	}

	// ---- 테스트 헬퍼 ----

	private static BigDecimal won(String amount) {
		return new BigDecimal(amount);
	}

	private static Coupon rateCoupon(Long id, String ratePercent, String minOrderAmount, String maxDiscountAmount) {
		return new Coupon(id, "정률 쿠폰 " + id, DiscountType.RATE, won(ratePercent), won(minOrderAmount),
				maxDiscountAmount == null ? null : won(maxDiscountAmount), DEFAULT_START, DEFAULT_END);
	}

	private static Coupon amountCoupon(Long id, String amount, String minOrderAmount) {
		return new Coupon(id, "정액 쿠폰 " + id, DiscountType.AMOUNT, won(amount), won(minOrderAmount), null,
				DEFAULT_START, DEFAULT_END);
	}

	/** 기간 경계 테스트용: 정액 1,000원, 최소 주문금액 없음. */
	private static Coupon periodCoupon(LocalDateTime startAt, LocalDateTime endAt) {
		return new Coupon(1L, "기간 쿠폰", DiscountType.AMOUNT, won("1000"), won("0"), null, startAt, endAt);
	}

	private static void assertNoCoupon(BenefitResult result, String expectedListPrice) {
		assertThat(result.appliedCoupon()).isNull();
		assertThat(result.hasAppliedCoupon()).isFalse();
		assertThat(result.discountAmount()).isEqualByComparingTo("0");
		assertThat(result.benefitPrice()).isEqualByComparingTo(expectedListPrice);
	}

}
