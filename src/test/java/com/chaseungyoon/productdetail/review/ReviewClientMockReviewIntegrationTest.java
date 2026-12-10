package com.chaseungyoon.productdetail.review;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.ServerSocket;
import java.time.Duration;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;

/**
 * 리뷰 클라이언트 → 실제 가짜 리뷰 서비스 엔드포인트(/mock-review)를 HTTP로 호출하는 종단 간 테스트.
 *
 * <p>앱이 자기 자신을 호출하므로 base-url에 앱 포트가 필요하다. 빈 포트를 하나 받아 바로 닫은 뒤
 * {@code server.port}와 base-url에 함께 넣는다. (컨텍스트마다 새 포트를 받는다)</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ReviewClientMockReviewIntegrationTest {

	@DynamicPropertySource
	static void serverPortAndReviewBaseUrl(DynamicPropertyRegistry registry) throws IOException {
		int port;
		try (ServerSocket socket = new ServerSocket(0)) {
			port = socket.getLocalPort();
		}
		registry.add("server.port", () -> port);
		registry.add("app.review-client.base-url", () -> "http://localhost:" + port);
	}

	@Nested
	@DisplayName("가짜 리뷰 서비스가 정상이면")
	class WhenMockReviewIsHealthy {

		@Autowired
		private ReviewClient reviewClient;

		@Test
		void 리뷰_요약을_가져온다() {
			assertThat(reviewClient.getSummary(1002L))
					.isEqualTo(ReviewSummary.available(new BigDecimal("4.2"), 57));
		}

		@Test
		void 리뷰가_없는_상품은_평점_없이_0개로_가져온다() {
			assertThat(reviewClient.getSummary(9999L)).isEqualTo(new ReviewSummary(true, null, 0));
		}

	}

	@Nested
	@TestPropertySource(properties = "app.mock-review.delay=1500ms")
	@DisplayName("가짜 리뷰 서비스가 타임아웃보다 느리면")
	class WhenMockReviewIsSlowerThanTimeout {

		private static final Duration MOCK_DELAY = Duration.ofMillis(1500);

		@Autowired
		private ReviewClient reviewClient;

		@Autowired
		private ReviewClientProperties properties;

		@Test
		void 타임아웃_후_폴백한다() {
			long startNanos = System.nanoTime();
			ReviewSummary summary = reviewClient.getSummary(1002L);
			Duration elapsed = Duration.ofNanos(System.nanoTime() - startNanos);

			assertThat(summary).isEqualTo(ReviewSummary.unavailable());
			assertThat(elapsed).isGreaterThanOrEqualTo(properties.readTimeout()).isLessThan(MOCK_DELAY);
		}

	}

	@Nested
	@TestPropertySource(properties = "app.mock-review.failure-rate=1.0")
	@DisplayName("가짜 리뷰 서비스가 항상 실패하면")
	class WhenMockReviewAlwaysFails {

		@Autowired
		private ReviewClient reviewClient;

		@Test
		void 예외_없이_폴백한다() {
			assertThat(reviewClient.getSummary(1002L)).isEqualTo(ReviewSummary.unavailable());
		}

	}

}
