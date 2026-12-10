package com.chaseungyoon.productdetail.mockreview;

import java.math.BigDecimal;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

import org.springframework.stereotype.Service;

/**
 * 외부 리뷰 서비스를 흉내 내는 가짜 서비스.
 *
 * <p>처리 순서는 <b>① 지연 → ② 실패 판정 → ③ 응답</b>이다. "느리게 응답하다가 실패"하는 장애도 재현된다.</p>
 *
 * <p>실패 판정은 {@code 난수(0.0 이상 1.0 미만) < failureRate}다. 그래서 0.0이면 항상 성공, 1.0이면 항상 실패해
 * 테스트에서는 결과가 매번 같다.</p>
 *
 * <p>같은 앱 안에서 동작하므로 지연은 Tomcat 워커 스레드를 붙잡는다. 기능 시연용이며 부하 재현용으로는 맞지 않는다.</p>
 */
@Service
public class MockReviewService {

	/** 샘플 리뷰 요약. 상품 1001~1005에 맞춰 직접 만든 값이다. */
	private static final Map<Long, MockReviewSummaryResponse> SAMPLE_SUMMARIES = Map.of(
			1001L, new MockReviewSummaryResponse(1001L, new BigDecimal("4.5"), 128),
			1002L, new MockReviewSummaryResponse(1002L, new BigDecimal("4.2"), 57),
			1003L, new MockReviewSummaryResponse(1003L, new BigDecimal("4.8"), 342),
			1004L, new MockReviewSummaryResponse(1004L, new BigDecimal("3.9"), 15),
			1005L, new MockReviewSummaryResponse(1005L, new BigDecimal("4.0"), 9));

	private final MockReviewProperties properties;

	public MockReviewService(MockReviewProperties properties) {
		this.properties = properties;
	}

	/**
	 * 상품의 리뷰 요약을 돌려준다. 샘플에 없는 상품은 "리뷰 0개"로 응답한다(실제 리뷰 서비스라면 404가 아니라 0개라고 답한다고 가정).
	 *
	 * @throws MockReviewFailureException 설정한 실패율에 걸린 경우
	 */
	public MockReviewSummaryResponse getSummary(Long productId) {
		delay();
		if (ThreadLocalRandom.current().nextDouble() < properties.failureRate()) {
			throw new MockReviewFailureException("가짜 리뷰 서비스 장애(설정한 실패율에 따른 실패). productId=" + productId);
		}
		return SAMPLE_SUMMARIES.getOrDefault(productId, new MockReviewSummaryResponse(productId, null, 0));
	}

	private void delay() {
		long millis = properties.delay().toMillis();
		if (millis == 0) {
			return;
		}
		try {
			Thread.sleep(millis);
		}
		catch (InterruptedException ex) {
			Thread.currentThread().interrupt();
			throw new MockReviewFailureException("가짜 리뷰 서비스 지연 중 중단되었습니다.");
		}
	}

}
