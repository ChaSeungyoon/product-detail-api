package com.chaseungyoon.productdetail.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreaker.State;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

/**
 * 리뷰 클라이언트의 타임아웃·서킷 브레이커·폴백 테스트.
 *
 * <p>리뷰 서비스 자리에 {@link ReviewStubServer}(실제 HTTP 서버)를 두고 실제로 지연·실패를 일으킨다.
 * 무작위 요소는 없다: 스텁은 정해진 대로만 응답한다.</p>
 *
 * <p>설정값은 application.yml의 운영 값을 그대로 쓰고, 회복 테스트를 위해 <b>서킷이 열려 있는 시간만</b> 짧게 덮어쓴다.
 * 회복 테스트의 대기는 "그 시간보다 길게 기다리면 된다"는 조건이라 느린 머신에서도 결과가 바뀌지 않는다.</p>
 */
@SpringBootTest(
		webEnvironment = SpringBootTest.WebEnvironment.NONE,
		properties = "resilience4j.circuitbreaker.instances.reviewService.wait-duration-in-open-state=300ms")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReviewClientTest {

	private static final ReviewStubServer stub = ReviewStubServer.start();

	/** 리뷰 서비스 응답 지연. 응답 타임아웃(500ms)보다 충분히 길게 둔다. */
	private static final Duration SLOW_RESPONSE = Duration.ofMillis(1500);

	/** 서킷이 열려 있는 시간이 지난 것을 확실히 하기 위한 여유 시간. */
	private static final Duration WAIT_MARGIN = Duration.ofMillis(200);

	@DynamicPropertySource
	static void reviewServicePointsToStub(DynamicPropertyRegistry registry) {
		registry.add("app.review-client.base-url", stub::baseUrl);
	}

	@AfterAll
	static void stopStub() {
		stub.stop();
	}

	@Autowired
	private ReviewClient reviewClient;

	@Autowired
	private CircuitBreakerRegistry circuitBreakerRegistry;

	@Autowired
	private ReviewClientProperties properties;

	@Value("${resilience4j.circuitbreaker.instances.reviewService.wait-duration-in-open-state}")
	private Duration waitDurationInOpenState;

	private CircuitBreaker circuitBreaker;

	@BeforeEach
	void setUp() {
		stub.reset();
		circuitBreaker = circuitBreakerRegistry.circuitBreaker(ReviewClient.CIRCUIT_BREAKER_NAME);
		circuitBreaker.reset();
	}

	@Test
	void application_yml의_서킷_브레이커_설정이_적용되어_있다() {
		CircuitBreakerConfig config = circuitBreaker.getCircuitBreakerConfig();

		assertThat(config.getSlidingWindowType()).isEqualTo(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED);
		assertThat(config.getSlidingWindowSize()).isEqualTo(10);
		assertThat(config.getMinimumNumberOfCalls()).isEqualTo(5);
		assertThat(config.getFailureRateThreshold()).isEqualTo(50f);
		assertThat(config.getPermittedNumberOfCallsInHalfOpenState()).isEqualTo(3);
		assertThat(config.isAutomaticTransitionFromOpenToHalfOpenEnabled()).isFalse();
		assertThat(properties.connectTimeout()).isEqualTo(Duration.ofMillis(200));
		assertThat(properties.readTimeout()).isEqualTo(Duration.ofMillis(500));
	}

	@Test
	void 정상_응답이면_리뷰_요약을_돌려준다() {
		ReviewSummary summary = reviewClient.getSummary(1001L);

		assertThat(summary).isEqualTo(ReviewSummary.available(new BigDecimal("4.5"), 128));
		assertThat(stub.requestCount()).isEqualTo(1);
		assertThat(circuitBreaker.getState()).isEqualTo(State.CLOSED);
	}

	@Test
	void 응답이_타임아웃보다_늦으면_기다리지_않고_폴백한다() {
		stub.respondOkAfter(SLOW_RESPONSE);

		long startNanos = System.nanoTime();
		ReviewSummary summary = reviewClient.getSummary(1001L);
		Duration elapsed = Duration.ofNanos(System.nanoTime() - startNanos);

		assertThat(summary).isEqualTo(ReviewSummary.unavailable());
		// 타임아웃만큼은 기다렸지만, 리뷰 서비스의 응답(1.5초)까지 기다리지는 않았다
		assertThat(elapsed).isGreaterThanOrEqualTo(properties.readTimeout()).isLessThan(SLOW_RESPONSE);
		// 타임아웃은 서킷 브레이커에 실패로 기록된다
		assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
	}

	@Test
	void 서버_오류도_예외_없이_폴백하고_실패로_기록된다() {
		stub.respondWithStatus(500);

		assertThat(reviewClient.getSummary(1001L)).isEqualTo(ReviewSummary.unavailable());
		assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isEqualTo(1);
	}

	@Test
	void 실패가_쌓이면_서킷이_열리고_리뷰_서비스를_호출하지_않고_바로_폴백한다() {
		openCircuit();
		int requestsWhenOpened = stub.requestCount();

		// 리뷰 서비스가 이미 회복했더라도, 열려 있는 동안에는 호출 자체를 하지 않는다
		stub.respondOk();
		for (int i = 0; i < 3; i++) {
			assertThat(reviewClient.getSummary(1001L)).isEqualTo(ReviewSummary.unavailable());
		}

		assertThat(stub.requestCount()).isEqualTo(requestsWhenOpened);
		assertThat(circuitBreaker.getMetrics().getNumberOfNotPermittedCalls()).isEqualTo(3);
		assertThat(circuitBreaker.getState()).isEqualTo(State.OPEN);
	}

	@Test
	void 열린_시간이_지나면_다시_호출해_보고_성공하면_서킷이_닫힌다() throws InterruptedException {
		openCircuit();
		int requestsWhenOpened = stub.requestCount();
		stub.respondOk();

		Thread.sleep(waitDurationInOpenState.plus(WAIT_MARGIN).toMillis());

		int permittedCalls = circuitBreaker.getCircuitBreakerConfig().getPermittedNumberOfCallsInHalfOpenState();
		for (int i = 0; i < permittedCalls; i++) {
			assertThat(reviewClient.getSummary(1001L)).isEqualTo(ReviewSummary.available(new BigDecimal("4.5"), 128));
		}

		assertThat(stub.requestCount()).isEqualTo(requestsWhenOpened + permittedCalls);
		assertThat(circuitBreaker.getState()).isEqualTo(State.CLOSED);
	}

	@Test
	void 회복_시험_호출이_다시_실패하면_서킷이_다시_열린다() throws InterruptedException {
		openCircuit();

		Thread.sleep(waitDurationInOpenState.plus(WAIT_MARGIN).toMillis());

		// 리뷰 서비스는 여전히 500
		int permittedCalls = circuitBreaker.getCircuitBreakerConfig().getPermittedNumberOfCallsInHalfOpenState();
		for (int i = 0; i < permittedCalls; i++) {
			assertThat(reviewClient.getSummary(1001L)).isEqualTo(ReviewSummary.unavailable());
		}

		assertThat(circuitBreaker.getState()).isEqualTo(State.OPEN);
	}

	@Test
	void 클라이언트_오류_4xx는_폴백하지만_서킷을_열지_않는다() {
		stub.respondWithStatus(404);
		int calls = circuitBreaker.getCircuitBreakerConfig().getSlidingWindowSize();

		for (int i = 0; i < calls; i++) {
			assertThat(reviewClient.getSummary(1001L)).isEqualTo(ReviewSummary.unavailable());
		}

		assertThat(stub.requestCount()).isEqualTo(calls);
		assertThat(circuitBreaker.getMetrics().getNumberOfFailedCalls()).isZero();
		assertThat(circuitBreaker.getState()).isEqualTo(State.CLOSED);
	}

	/** 리뷰 서비스가 500을 내게 하고, 서킷이 판단을 시작하는 최소 호출 수만큼 호출해 서킷을 연다. */
	private void openCircuit() {
		stub.respondWithStatus(500);
		int minimumCalls = circuitBreaker.getCircuitBreakerConfig().getMinimumNumberOfCalls();

		for (int i = 0; i < minimumCalls; i++) {
			assertThat(circuitBreaker.getState()).isEqualTo(State.CLOSED);
			assertThat(reviewClient.getSummary(1001L)).isEqualTo(ReviewSummary.unavailable());
		}

		assertThat(stub.requestCount()).isEqualTo(minimumCalls);
		assertThat(circuitBreaker.getState()).isEqualTo(State.OPEN);
	}

}
