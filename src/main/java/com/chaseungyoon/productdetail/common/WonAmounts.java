package com.chaseungyoon.productdetail.common;

import java.math.BigDecimal;

/**
 * 원 단위 금액 검증 도우미.
 *
 * <p>원 단위 금액에 원 미만(예: 3000.50)이 있으면 데이터 오류로 보고 거부한다.
 * 값이 정수이고 scale만 있는 경우(예: 3000.00)는 정상으로 받는다.</p>
 *
 * <p>2단계에서는 benefit 패키지 내부 전용이었으나, 3단계 상품 수정 API에서도 정가를 같은 기준으로
 * 검증해야 해서 common으로 옮기고 공개했다.</p>
 */
public final class WonAmounts {

	private WonAmounts() {
	}

	/**
	 * 금액이 원 단위(원 미만 없음)인지 확인한다.
	 *
	 * @param amount 검사할 금액 ({@code null}이 아니어야 함)
	 * @return 원 미만이 없으면 {@code true}
	 */
	public static boolean isWholeWon(BigDecimal amount) {
		// scale과 무관하게 소수부가 0인지 본다: 3000.00 → true, 3000.50 → false
		return amount.remainder(BigDecimal.ONE).signum() == 0;
	}

	/**
	 * 금액에 원 미만이 있으면 {@link IllegalArgumentException}을 던진다.
	 *
	 * @param amount    검사할 금액 ({@code null}이 아니어야 함)
	 * @param fieldName 예외 메시지에 쓸 항목 이름
	 */
	public static void requireWholeWon(BigDecimal amount, String fieldName) {
		if (!isWholeWon(amount)) {
			throw new IllegalArgumentException(fieldName + "에 원 미만 금액이 있습니다: " + amount);
		}
	}

}
