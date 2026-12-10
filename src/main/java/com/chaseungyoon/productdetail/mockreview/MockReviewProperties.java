package com.chaseungyoon.productdetail.mockreview;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 가짜 리뷰 서비스의 장애 재현 설정 ({@code app.mock-review.*}).
 *
 * @param delay       응답 전에 기다리는 시간 (0 이상)
 * @param failureRate 실패(500) 비율. 0.0이면 항상 성공, 1.0이면 항상 실패
 */
@ConfigurationProperties("app.mock-review")
public record MockReviewProperties(Duration delay, double failureRate) {

	public MockReviewProperties {
		if (delay == null || delay.isNegative()) {
			throw new IllegalArgumentException("app.mock-review.delay는 0 이상이어야 합니다: " + delay);
		}
		if (failureRate < 0.0 || failureRate > 1.0) {
			throw new IllegalArgumentException("app.mock-review.failure-rate는 0.0~1.0이어야 합니다: " + failureRate);
		}
	}

}
