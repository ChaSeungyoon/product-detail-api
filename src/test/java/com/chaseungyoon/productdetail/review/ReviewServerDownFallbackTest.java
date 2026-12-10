package com.chaseungyoon.productdetail.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.io.IOException;
import java.net.ConnectException;
import java.net.ServerSocket;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreaker.State;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

/**
 * 리뷰 서버가 아예 죽어 있을 때(연결 실패)의 폴백·서킷 브레이커 테스트.
 *
 * <p>목이 아니라 실제 연결 실패를 일으킨다. 3단계 {@code RedisDownFallbackTest}처럼 빈 포트를 하나 받아 바로 닫은 뒤,
 * 아무도 듣지 않는 그 포트를 리뷰 서비스 주소로 쓴다.</p>
 *
 * <p>서킷 브레이커가 기록한 실패의 원인을 이벤트로 받아 {@link ConnectException}인지 확인한다.
 * 타임아웃 등 다른 이유로 실패한 것을 연결 실패로 착각하지 않기 위해서다.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReviewServerDownFallbackTest {

	@DynamicPropertySource
	static void reviewServicePointsToClosedPort(DynamicPropertyRegistry registry) throws IOException {
		int closedPort;
		try (ServerSocket socket = new ServerSocket(0)) {
			closedPort = socket.getLocalPort();
		}
		registry.add("app.review-client.base-url", () -> "http://localhost:" + closedPort);
	}

	@Autowired
	private ReviewClient reviewClient;

	@Autowired
	private CircuitBreakerRegistry circuitBreakerRegistry;

	private CircuitBreaker circuitBreaker;

	/** 서킷 브레이커가 실패로 기록한 예외들. */
	private final List<Throwable> recordedErrors = new CopyOnWriteArrayList<>();

	@BeforeEach
	void setUp() {
		circuitBreaker = circuitBreakerRegistry.circuitBreaker(ReviewClient.CIRCUIT_BREAKER_NAME);
		circuitBreaker.reset();
		circuitBreaker.getEventPublisher().onError(event -> recordedErrors.add(event.getThrowable()));
	}

	@Test
	void 연결에_실패하면_예외_없이_폴백한다() {
		assertThatCode(() -> reviewClient.getSummary(1001L)).doesNotThrowAnyException();

		assertThat(reviewClient.getSummary(1001L)).isEqualTo(ReviewSummary.unavailable());
	}

	@Test
	void 연결_실패는_서킷_브레이커에_실패로_기록된다() {
		reviewClient.getSummary(1001L);

		assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
		assertThat(recordedErrors).singleElement().satisfies(error -> assertThat(isConnectionFailure(error))
				.as("기록된 실패의 원인이 연결 실패여야 한다: %s", error)
				.isTrue());
	}

	@Test
	void 연결_실패가_쌓이면_서킷이_열리고_이후에는_호출하지_않고_바로_폴백한다() {
		int minimumCalls = circuitBreaker.getCircuitBreakerConfig().getMinimumNumberOfCalls();

		for (int i = 0; i < minimumCalls; i++) {
			assertThat(circuitBreaker.getState()).isEqualTo(State.CLOSED);
			assertThat(reviewClient.getSummary(1001L)).isEqualTo(ReviewSummary.unavailable());
		}
		assertThat(circuitBreaker.getState()).isEqualTo(State.OPEN);
		assertThat(recordedErrors).hasSize(minimumCalls).allSatisfy(error -> assertThat(isConnectionFailure(error)).isTrue());

		// 열린 뒤에는 연결 시도 자체를 하지 않는다: 실패 기록은 늘지 않고 거절 수만 는다
		assertThat(reviewClient.getSummary(1001L)).isEqualTo(ReviewSummary.unavailable());
		assertThat(recordedErrors).hasSize(minimumCalls);
		assertThat(circuitBreaker.getMetrics().getNumberOfNotPermittedCalls()).isEqualTo(1);
	}

	/** 예외 또는 그 원인 중에 {@link ConnectException}이 있는지 본다. (HTTP 클라이언트가 다른 예외로 감싸서 던진다) */
	private static boolean isConnectionFailure(Throwable error) {
		return Stream.iterate(error, e -> e != null, Throwable::getCause)
				.anyMatch(ConnectException.class::isInstance);
	}

}
