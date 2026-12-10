package com.chaseungyoon.productdetail.mockreview;

import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 가짜 리뷰 서비스 엔드포인트 테스트. application.yml 설정이 실제로 적용되는지도 함께 본다.
 */
@SpringBootTest
@AutoConfigureMockMvc
class MockReviewControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void 기본_설정에서는_리뷰_요약을_200으로_응답한다() throws Exception {
		mockMvc.perform(get("/mock-review/products/{productId}/summary", 1001L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.productId", is(1001)))
				.andExpect(jsonPath("$.averageRating", is(4.5)))
				.andExpect(jsonPath("$.reviewCount", is(128)));
	}

	@Test
	void 리뷰가_없는_상품은_평점_없이_리뷰_0개로_응답한다() throws Exception {
		mockMvc.perform(get("/mock-review/products/{productId}/summary", 9999L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.averageRating", nullValue()))
				.andExpect(jsonPath("$.reviewCount", is(0)));
	}

	@Nested
	@TestPropertySource(properties = "app.mock-review.failure-rate=1.0")
	@DisplayName("실패율이 1이면")
	class WhenFailureRateIsOne {

		// 바깥 클래스의 mockMvc는 바깥 컨텍스트(실패율 0.0) 것이므로, 이 설정의 컨텍스트에서 따로 주입받는다
		@Autowired
		private MockMvc mockMvc;

		@Test
		void 공통_에러_형식의_500으로_응답한다() throws Exception {
			mockMvc.perform(get("/mock-review/products/{productId}/summary", 1001L))
					.andExpect(status().isInternalServerError())
					.andExpect(jsonPath("$.code", is("MOCK_REVIEW_FAILURE")))
					.andExpect(jsonPath("$.message", is("가짜 리뷰 서비스 장애(설정한 실패율에 따른 실패). productId=1001")));
		}

	}

}
