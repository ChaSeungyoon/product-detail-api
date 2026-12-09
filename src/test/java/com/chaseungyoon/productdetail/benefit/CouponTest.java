package com.chaseungyoon.productdetail.benefit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/**
 * {@link Coupon} 생성값 검증 단위 테스트.
 */
class CouponTest {

	private static final LocalDateTime START = LocalDateTime.of(2026, 12, 1, 0, 0, 0);
	private static final LocalDateTime END = LocalDateTime.of(2026, 12, 31, 23, 59, 59);

	@Test
	void 올바른_값이면_쿠폰을_생성한다() {
		Coupon coupon = new Coupon(1L, "10% 할인", DiscountType.RATE, new BigDecimal("10"),
				new BigDecimal("30000"), new BigDecimal("5000"), START, END);

		assertThat(coupon.couponId()).isEqualTo(1L);
		assertThat(coupon.hasMaxDiscountAmount()).isTrue();
	}

	@Test
	void 최대_할인금액이_없어도_생성한다() {
		Coupon coupon = new Coupon(1L, "3천원 할인", DiscountType.AMOUNT, new BigDecimal("3000"),
				BigDecimal.ZERO, null, START, END);

		assertThat(coupon.hasMaxDiscountAmount()).isFalse();
	}

	@Test
	void 시작_시각과_종료_시각이_같아도_생성한다() {
		Coupon coupon = new Coupon(1L, "순간 쿠폰", DiscountType.AMOUNT, new BigDecimal("1000"),
				BigDecimal.ZERO, null, START, START);

		assertThat(coupon.startAt()).isEqualTo(coupon.endAt());
	}

	@Test
	void 필수값이_null이면_예외가_발생한다() {
		assertThatThrownBy(() -> new Coupon(null, "쿠폰", DiscountType.AMOUNT, new BigDecimal("1000"),
				BigDecimal.ZERO, null, START, END))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", null, new BigDecimal("1000"),
				BigDecimal.ZERO, null, START, END))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", DiscountType.AMOUNT, new BigDecimal("1000"),
				BigDecimal.ZERO, null, null, END))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void 할인_값이_0이면_예외가_발생한다() {
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", DiscountType.AMOUNT, BigDecimal.ZERO,
				BigDecimal.ZERO, null, START, END))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void 정률_할인_값이_100이면_생성한다() {
		Coupon coupon = new Coupon(1L, "전액 할인", DiscountType.RATE, new BigDecimal("100"),
				BigDecimal.ZERO, null, START, END);

		assertThat(coupon.discountValue()).isEqualByComparingTo("100");
	}

	@Test
	void 정률_할인_값이_100을_넘으면_예외가_발생한다() {
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", DiscountType.RATE, new BigDecimal("100.01"),
				BigDecimal.ZERO, null, START, END))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void 최소_주문금액이_음수이면_예외가_발생한다() {
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", DiscountType.AMOUNT, new BigDecimal("1000"),
				new BigDecimal("-1"), null, START, END))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void 최대_할인금액이_0이면_예외가_발생한다() {
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", DiscountType.RATE, new BigDecimal("10"),
				BigDecimal.ZERO, BigDecimal.ZERO, START, END))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void 시작_시각이_종료_시각보다_늦으면_예외가_발생한다() {
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", DiscountType.AMOUNT, new BigDecimal("1000"),
				BigDecimal.ZERO, null, END, START))
				.isInstanceOf(IllegalArgumentException.class);
	}

	// ---- 원 미만 금액 정책: 3000.50은 거부, 3000.00은 허용 ----

	@Test
	void 정액_할인_값에_원_미만이_있으면_예외가_발생한다() {
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", DiscountType.AMOUNT, new BigDecimal("3000.50"),
				BigDecimal.ZERO, null, START, END))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("정액 할인 값");
	}

	@Test
	void 정액_할인_값이_3000_00처럼_scale만_있으면_생성한다() {
		Coupon coupon = new Coupon(1L, "쿠폰", DiscountType.AMOUNT, new BigDecimal("3000.00"),
				BigDecimal.ZERO, null, START, END);

		assertThat(coupon.discountValue()).isEqualByComparingTo("3000");
	}

	@Test
	void 최소_주문금액에_원_미만이_있으면_예외가_발생한다() {
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", DiscountType.AMOUNT, new BigDecimal("1000"),
				new BigDecimal("30000.50"), null, START, END))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("최소 주문금액");
	}

	@Test
	void 최소_주문금액이_30000_00처럼_scale만_있으면_생성한다() {
		Coupon coupon = new Coupon(1L, "쿠폰", DiscountType.AMOUNT, new BigDecimal("1000"),
				new BigDecimal("30000.00"), null, START, END);

		assertThat(coupon.minOrderAmount()).isEqualByComparingTo("30000");
	}

	@Test
	void 최대_할인금액에_원_미만이_있으면_예외가_발생한다() {
		assertThatThrownBy(() -> new Coupon(1L, "쿠폰", DiscountType.RATE, new BigDecimal("10"),
				BigDecimal.ZERO, new BigDecimal("5000.50"), START, END))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("최대 할인금액");
	}

	@Test
	void 최대_할인금액이_5000_00처럼_scale만_있으면_생성한다() {
		Coupon coupon = new Coupon(1L, "쿠폰", DiscountType.RATE, new BigDecimal("10"),
				BigDecimal.ZERO, new BigDecimal("5000.00"), START, END);

		assertThat(coupon.maxDiscountAmount()).isEqualByComparingTo("5000");
	}

	@Test
	void 정률_할인_값은_12_5처럼_소수여도_생성한다() {
		Coupon coupon = new Coupon(1L, "12.5% 할인", DiscountType.RATE, new BigDecimal("12.5"),
				BigDecimal.ZERO, null, START, END);

		assertThat(coupon.discountValue()).isEqualByComparingTo("12.5");
	}

}
