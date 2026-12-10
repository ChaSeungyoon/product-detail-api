package com.chaseungyoon.productdetail.benefit;

/**
 * 쿠폰 할인 방식.
 */
public enum DiscountType {

	/** 정률 할인: 할인 값은 퍼센트(%)이다. 예) 10 → 10% */
	RATE,

	/** 정액 할인: 할인 값은 원 단위 금액이다. 예) 3000 → 3,000원 */
	AMOUNT

}
