package com.chaseungyoon.productdetail.common;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chaseungyoon.productdetail.benefit.BenefitCalculator;
import com.chaseungyoon.productdetail.product.InMemoryProductCache;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 공통 예외 처리 테스트.
 *
 * <ul>
 *   <li>예상하지 못한 예외는 500 공통 에러로 응답하고, 내부 오류 메시지는 노출하지 않는다.</li>
 *   <li>전체 예외 처리를 추가해도 Spring이 정한 400·404·405는 500으로 바뀌지 않는다.</li>
 * </ul>
 *
 * <p>500은 상세 조합 도중 혜택가 계산기가 예외를 던지도록 만들어 일으킨다(리뷰 호출 전에 실패한다).</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(InMemoryProductCache.Config.class)
class GlobalExceptionHandlerTest {

	private static final String INTERNAL_DETAIL = "내부 비밀 메시지: jdbc 연결 정보";

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private BenefitCalculator benefitCalculator;

	@Test
	void 예상하지_못한_예외는_500_공통_에러로_응답하고_내부_메시지를_노출하지_않는다() throws Exception {
		given(benefitCalculator.calculate(any(), any())).willThrow(new IllegalStateException(INTERNAL_DETAIL));

		mockMvc.perform(get("/api/products/{productId}/detail", 1001L))
				.andExpect(status().isInternalServerError())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code", is("INTERNAL_ERROR")))
				.andExpect(jsonPath("$.message").isNotEmpty())
				.andExpect(content().string(not(containsString("내부 비밀 메시지"))))
				.andExpect(content().string(not(containsString("IllegalStateException"))));
	}

	@Test
	void 상품_ID_형식이_틀리면_400이다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}/detail", "abc"))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code", is("INVALID_REQUEST")));
	}

	@Test
	void 없는_경로는_500이_아니라_404다() throws Exception {
		mockMvc.perform(get("/api/no-such-path"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code", is("NOT_FOUND")));
	}

	@Test
	void 지원하지_않는_메서드는_500이_아니라_405다() throws Exception {
		mockMvc.perform(delete("/api/products/{productId}/detail", 1001L))
				.andExpect(status().isMethodNotAllowed())
				.andExpect(jsonPath("$.code", is("METHOD_NOT_ALLOWED")));
	}

}
