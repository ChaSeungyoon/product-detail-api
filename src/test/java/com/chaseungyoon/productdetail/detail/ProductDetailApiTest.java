package com.chaseungyoon.productdetail.detail;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

import com.chaseungyoon.productdetail.product.InMemoryProductCache;
import com.chaseungyoon.productdetail.review.ReviewClient;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;

/**
 * 상품 상세 API 통합 테스트. Docker(Redis) 없이 돈다.
 *
 * <ul>
 *   <li>상품 캐시: {@link InMemoryProductCache}로 바꿔 끼워 실제 Redis에 쓰지 않는다.</li>
 *   <li>리뷰: 목이 아니라 앱 안의 실제 가짜 리뷰 서비스(/mock-review)를 HTTP로 호출한다. 4단계 통합 테스트처럼
 *       빈 포트를 받아 {@code server.port}와 리뷰 base-url에 함께 넣는다.</li>
 *   <li>현재 시각: 2026-06-01 12:00(서울)으로 고정한다. 샘플 쿠폰의 유효기간 판단이 실행 날짜에 따라 바뀌지 않게 하기 위해서다.</li>
 * </ul>
 *
 * <p>기대값은 {@code ProductSampleDataLoader}, {@code CouponRepository}, {@code StockRepository},
 * {@code MockReviewService}의 샘플 데이터를 기준으로 한다.</p>
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT)
@AutoConfigureMockMvc
@Import({ InMemoryProductCache.Config.class, ProductDetailApiTest.FixedClockConfig.class })
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ProductDetailApiTest {

	static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");

	@DynamicPropertySource
	static void serverPortAndReviewBaseUrl(DynamicPropertyRegistry registry) throws IOException {
		int port;
		try (ServerSocket socket = new ServerSocket(0)) {
			port = socket.getLocalPort();
		}
		registry.add("server.port", () -> port);
		registry.add("app.review-client.base-url", () -> "http://localhost:" + port);
	}

	@TestConfiguration
	static class FixedClockConfig {

		@Bean
		@Primary
		Clock fixedClock() {
			return Clock.fixed(LocalDateTime.of(2026, 6, 1, 12, 0).atZone(SEOUL).toInstant(), SEOUL);
		}

	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private CircuitBreakerRegistry circuitBreakerRegistry;

	@Autowired
	private InMemoryProductCache productCache;

	@BeforeEach
	void setUp() {
		// 다른 테스트의 실패 기록 때문에 서킷이 열린 채로 시작하지 않게 한다
		circuitBreakerRegistry.circuitBreaker(ReviewClient.CIRCUIT_BREAKER_NAME).reset();
		productCache.clear();
	}

	@Test
	void 쿠폰과_리뷰를_포함한_상세를_응답한다() throws Exception {
		// 1001: 정가 59,000. 쿠폰 1(10%, 최대 5,000) → 5,900이 상한 5,000으로 제한되어 적용.
		// 쿠폰 2(3,000)는 할인이 작고, 쿠폰 3(20%)은 만료, 쿠폰 4(15,000)는 최소 주문금액 100,000 미달
		mockMvc.perform(get("/api/products/{productId}/detail", 1001L))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.productId", is(1001)))
				.andExpect(jsonPath("$.name", is("무선 블루투스 이어폰")))
				.andExpect(jsonPath("$.saleStatus", is("ON_SALE")))
				.andExpect(jsonPath("$.maxOrderQuantity", is(5)))
				.andExpect(jsonPath("$.price.listPrice", is(59000)))
				.andExpect(jsonPath("$.price.benefitPrice", is(54000)))
				.andExpect(jsonPath("$.price.appliedCoupon.couponId", is(1)))
				.andExpect(jsonPath("$.price.appliedCoupon.name", is("전 상품 10% 할인")))
				.andExpect(jsonPath("$.price.appliedCoupon.discountAmount", is(5000)))
				.andExpect(jsonPath("$.stock.available", is(true)))
				.andExpect(jsonPath("$.stock.quantity", is(120)))
				.andExpect(jsonPath("$.review.reviewAvailable", is(true)))
				.andExpect(jsonPath("$.review.averageRating", is(4.5)))
				.andExpect(jsonPath("$.review.reviewCount", is(128)));
	}

	@Test
	void 금액은_소수점_없이_응답한다() throws Exception {
		// jsonPath의 is(정수)는 값이 Integer일 때만 통과한다(59000.0은 Double이라 실패).
		// 응답 원문에도 원 단위 금액 뒤에 소수점이 붙지 않았는지 직접 확인한다.
		mockMvc.perform(get("/api/products/{productId}/detail", 1001L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.price.listPrice", is(59000)))
				.andExpect(jsonPath("$.price.benefitPrice", is(54000)))
				.andExpect(jsonPath("$.price.appliedCoupon.discountAmount", is(5000)))
				.andExpect(content().string(containsString("\"listPrice\":59000,")))
				.andExpect(content().string(containsString("\"benefitPrice\":54000,")))
				.andExpect(content().string(containsString("\"discountAmount\":5000}")))
				.andExpect(content().string(not(containsString("59000.0"))))
				.andExpect(content().string(not(containsString("54000.0"))))
				.andExpect(content().string(not(containsString("5000.0"))));
	}

	@Test
	void 캐시에서_읽은_상품도_금액이_소수점_없이_응답된다() throws Exception {
		// 첫 요청은 DB에서 읽어 캐시에 넣고, 두 번째 요청은 캐시에서 읽는다
		mockMvc.perform(get("/api/products/{productId}/detail", 1002L)).andExpect(status().isOk());

		// 1002: 정가 89,000. 쿠폰 2(3,000) 적용, 쿠폰 4(최소 100,000)는 미달
		mockMvc.perform(get("/api/products/{productId}/detail", 1002L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.price.listPrice", is(89000)))
				.andExpect(jsonPath("$.price.benefitPrice", is(86000)))
				.andExpect(jsonPath("$.price.appliedCoupon.couponId", is(2)))
				.andExpect(jsonPath("$.price.appliedCoupon.discountAmount", is(3000)));
	}

	@Test
	void 품절_상품은_구매할_수_없다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}/detail", 1003L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.saleStatus", is("SOLD_OUT")))
				.andExpect(jsonPath("$.stock.available", is(false)))
				.andExpect(jsonPath("$.stock.quantity", is(0)));
	}

	@Test
	void 판매중지_상품은_재고가_있어도_구매할_수_없다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}/detail", 1004L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.saleStatus", is("STOPPED")))
				.andExpect(jsonPath("$.stock.available", is(false)))
				.andExpect(jsonPath("$.stock.quantity", is(30)));
	}

	@Test
	void 쿠폰이_없으면_적용_쿠폰은_null이고_혜택가는_정가다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}/detail", 1004L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.price.listPrice", is(45000)))
				.andExpect(jsonPath("$.price.benefitPrice", is(45000)))
				.andExpect(jsonPath("$.price.appliedCoupon").value(nullValue()))
				// 키는 남기고 값만 null이다
				.andExpect(content().string(containsString("\"appliedCoupon\":null")));
	}

	@Test
	void 쿠폰이_전부_적용_불가면_적용_쿠폰은_null이고_혜택가는_정가다() throws Exception {
		// 1005: 정가 15,900. 쿠폰 2(최소 30,000)·4(최소 100,000)는 미달, 쿠폰 3은 만료
		mockMvc.perform(get("/api/products/{productId}/detail", 1005L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.price.listPrice", is(15900)))
				.andExpect(jsonPath("$.price.benefitPrice", is(15900)))
				.andExpect(jsonPath("$.price.appliedCoupon").value(nullValue()))
				.andExpect(content().string(containsString("\"appliedCoupon\":null")));
	}

	@Test
	void 없는_상품은_404와_공통_에러_응답을_반환한다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}/detail", 9999L))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code", is("PRODUCT_NOT_FOUND")))
				.andExpect(jsonPath("$.message").exists());
	}

	@Test
	void 기존_상품_조회_API는_그대로다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}", 1001L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.productId", is(1001)))
				.andExpect(jsonPath("$.listPrice", is(59000)))
				.andExpect(jsonPath("$.price").doesNotExist());
	}

	@Nested
	@TestPropertySource(properties = "app.mock-review.failure-rate=1.0")
	@DisplayName("리뷰 서비스가 항상 실패하면")
	class WhenReviewServiceAlwaysFails {

		// 중첩 클래스는 바깥 클래스와 다른 컨텍스트(실패율 1.0)를 쓴다.
		// 바깥 클래스의 필드를 쓰면 요청이 바깥(정상) 컨텍스트로 가므로, 이 컨텍스트의 빈을 따로 주입받는다
		@Autowired
		private MockMvc failingMockMvc;

		@Autowired
		private CircuitBreakerRegistry failingCircuitBreakerRegistry;

		@BeforeEach
		void resetCircuitBreaker() {
			failingCircuitBreakerRegistry.circuitBreaker(ReviewClient.CIRCUIT_BREAKER_NAME).reset();
		}

		@Test
		void 상세는_200이고_리뷰_영역만_비운다() throws Exception {
			// 가짜 리뷰 서비스가 실제로 500을 응답하고, 리뷰 클라이언트가 폴백한다
			failingMockMvc.perform(get("/api/products/{productId}/detail", 1001L))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.productId", is(1001)))
					.andExpect(jsonPath("$.price.benefitPrice", is(54000)))
					.andExpect(jsonPath("$.stock.available", is(true)))
					.andExpect(jsonPath("$.review.reviewAvailable", is(false)))
					.andExpect(jsonPath("$.review.averageRating").doesNotExist())
					.andExpect(jsonPath("$.review.reviewCount").doesNotExist())
					.andExpect(content().string(containsString("\"review\":{\"reviewAvailable\":false}")));
		}

	}

}
