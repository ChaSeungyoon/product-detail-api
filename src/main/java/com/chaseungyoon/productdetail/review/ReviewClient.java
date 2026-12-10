package com.chaseungyoon.productdetail.review;

import java.math.BigDecimal;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

/**
 * 외부 리뷰 서비스(가짜 리뷰 서비스)를 HTTP로 호출하는 클라이언트.
 *
 * <p>장애가 우리 서비스로 번지지 않도록 세 가지를 건다.</p>
 * <ul>
 *   <li>타임아웃: {@link ReviewClientConfig}의 연결·응답 타임아웃</li>
 *   <li>서킷 브레이커: 실패가 쌓이면 잠시 호출 자체를 멈춘다 (설정은 {@code resilience4j.circuitbreaker.instances.reviewService})</li>
 *   <li>폴백: 실패하거나 서킷이 열려 있으면 {@link ReviewSummary#unavailable()}을 돌려준다. <b>예외를 밖으로 던지지 않는다.</b></li>
 * </ul>
 *
 * <p>애너테이션({@code @CircuitBreaker}) 대신 코드로 직접 감싼다. AOP 의존성이 필요 없고, 폴백 흐름이 코드에 그대로 보인다.</p>
 */
@Component
public class ReviewClient {

	public static final String CIRCUIT_BREAKER_NAME = "reviewService";

	private static final Logger log = LoggerFactory.getLogger(ReviewClient.class);

	private final RestClient restClient;
	private final CircuitBreaker circuitBreaker;

	public ReviewClient(@Qualifier("reviewRestClient") RestClient restClient, CircuitBreakerRegistry circuitBreakerRegistry) {
		this.restClient = restClient;
		this.circuitBreaker = circuitBreakerRegistry.circuitBreaker(CIRCUIT_BREAKER_NAME);
		this.circuitBreaker.getEventPublisher().onStateTransition(event -> log.info("리뷰 서비스 서킷 상태 변경: {} → {}",
				event.getStateTransition().getFromState(), event.getStateTransition().getToState()));
	}

	/**
	 * 상품의 리뷰 요약을 가져온다. 어떤 경우에도 예외를 던지지 않는다.
	 *
	 * @return 성공하면 리뷰 요약, 실패하거나 서킷이 열려 있으면 {@code reviewAvailable=false}
	 */
	public ReviewSummary getSummary(Long productId) {
		try {
			return circuitBreaker.executeSupplier(() -> fetch(productId));
		}
		catch (CallNotPermittedException ex) {
			// 서킷이 열려 있어 HTTP 호출 자체를 하지 않았다
			log.debug("리뷰 서비스 서킷이 열려 있어 호출하지 않고 폴백합니다. productId={}", productId);
			return ReviewSummary.unavailable();
		}
		catch (RuntimeException ex) {
			// 타임아웃, 연결 실패, 4xx·5xx, 응답 형식 오류 등
			log.warn("리뷰 서비스 호출 실패, 리뷰 없이 응답합니다. productId={}, error={}", productId, ex.toString());
			return ReviewSummary.unavailable();
		}
	}

	private ReviewSummary fetch(Long productId) {
		RemoteReviewSummary body = restClient.get()
				.uri("/mock-review/products/{productId}/summary", productId)
				.retrieve()
				.body(RemoteReviewSummary.class);
		if (body == null || body.reviewCount() == null) {
			throw new IllegalStateException("리뷰 서비스 응답 본문이 비어 있거나 리뷰 수가 없습니다. productId=" + productId);
		}
		return ReviewSummary.available(body.averageRating(), body.reviewCount());
	}

	/** 리뷰 서비스가 보내는 응답 형식. 외부 서비스로 가정하므로 mockreview 패키지의 클래스를 직접 쓰지 않는다. */
	record RemoteReviewSummary(Long productId, BigDecimal averageRating, Integer reviewCount) {
	}

}
