package com.chaseungyoon.productdetail.benefit;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Repository;

/**
 * 상품별 쿠폰 조회 저장소.
 *
 * <p>쿠폰은 DB 테이블이 아니라 코드 안의 샘플 데이터(메모리)로 둔다.
 * {@link Coupon}은 2단계부터 DB에 저장하지 않는 값 객체이고, 쿠폰을 수정하는 API가 없어 읽기만 하면 되기 때문이다.
 * 조회를 이 클래스로 분리해 두어, 나중에 DB로 바꿔도 서비스 코드는 그대로 둘 수 있다.</p>
 *
 * <p>샘플은 "적용되는 쿠폰, 기간이 지난 쿠폰, 최소 주문금액 미달 쿠폰"이 섞이도록 만들었다.
 * 기간은 서울 시간 기준 고정 날짜다.</p>
 */
@Repository
public class CouponRepository {

	private static final LocalDateTime ACTIVE_FROM = LocalDateTime.of(2026, 1, 1, 0, 0);
	private static final LocalDateTime ACTIVE_UNTIL = LocalDateTime.of(2099, 12, 31, 23, 59, 59);

	/** 정률 10%, 최대 5,000원. */
	private static final Coupon TEN_PERCENT = new Coupon(1L, "전 상품 10% 할인", DiscountType.RATE,
			new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("5000"), ACTIVE_FROM, ACTIVE_UNTIL);

	/** 정액 3,000원, 30,000원 이상 주문. */
	private static final Coupon THREE_THOUSAND_WON = new Coupon(2L, "3,000원 할인", DiscountType.AMOUNT,
			new BigDecimal("3000"), new BigDecimal("30000"), null, ACTIVE_FROM, ACTIVE_UNTIL);

	/** 정률 20%, 2025년에 끝난 쿠폰(만료). 유효했다면 가장 큰 할인이 되도록 만들었다. */
	private static final Coupon EXPIRED_TWENTY_PERCENT = new Coupon(3L, "지난 시즌 20% 할인", DiscountType.RATE,
			new BigDecimal("20"), BigDecimal.ZERO, null,
			LocalDateTime.of(2025, 1, 1, 0, 0), LocalDateTime.of(2025, 12, 31, 23, 59, 59));

	/** 정액 15,000원, 100,000원 이상 주문. 샘플 상품은 모두 최소 주문금액에 못 미친다. */
	private static final Coupon HIGH_ORDER_FIFTEEN_THOUSAND_WON = new Coupon(4L, "고액 주문 15,000원 할인",
			DiscountType.AMOUNT, new BigDecimal("15000"), new BigDecimal("100000"), null, ACTIVE_FROM, ACTIVE_UNTIL);

	/** 상품 ID → 그 상품에 쓸 수 있는 쿠폰 후보. (1004는 쿠폰 없음) */
	private static final Map<Long, List<Coupon>> COUPONS_BY_PRODUCT = Map.of(
			1001L, List.of(TEN_PERCENT, THREE_THOUSAND_WON, EXPIRED_TWENTY_PERCENT, HIGH_ORDER_FIFTEEN_THOUSAND_WON),
			1002L, List.of(THREE_THOUSAND_WON, HIGH_ORDER_FIFTEEN_THOUSAND_WON),
			1003L, List.of(TEN_PERCENT),
			1005L, List.of(THREE_THOUSAND_WON, EXPIRED_TWENTY_PERCENT, HIGH_ORDER_FIFTEEN_THOUSAND_WON));

	/**
	 * 상품의 쿠폰 후보를 돌려준다. 적용 가능 여부는 {@link BenefitCalculator}가 판단한다.
	 *
	 * @return 쿠폰 후보. 없으면 빈 리스트
	 */
	public List<Coupon> findByProductId(Long productId) {
		return COUPONS_BY_PRODUCT.getOrDefault(productId, List.of());
	}

}
