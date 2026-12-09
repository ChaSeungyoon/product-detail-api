package com.chaseungyoon.productdetail.benefit;

import java.math.BigDecimal;

/**
 * 원 단위 금액 검증 도우미 (benefit 패키지 내부 전용).
 *
 * <p>원 단위 금액에 원 미만(예: 3000.50)이 있으면 데이터 오류로 보고 거부한다.
 * 값이 정수이고 scale만 있는 경우(예: 3000.00)는 정상으로 받는다.</p>
 */
final class WonAmounts {

	private WonAmounts() {
	}

	/**
	 * 금액에 원 미만이 있으면 {@link IllegalArgumentException}을 던진다.
	 *
	 * @param amount    검사할 금액 ({@code null}이 아니어야 함)
	 * @param fieldName 예외 메시지에 쓸 항목 이름
	 */
	static void requireWholeWon(BigDecimal amount, String fieldName) {
		// scale과 무관하게 소수부가 0인지 본다: 3000.00 → 통과, 3000.50 → 거부
		if (amount.remainder(BigDecimal.ONE).signum() != 0) {
			throw new IllegalArgumentException(fieldName + "에 원 미만 금액이 있습니다: " + amount);
		}
	}

}
