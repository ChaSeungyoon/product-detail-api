package com.chaseungyoon.productdetail.product;

import static org.hamcrest.Matchers.closeTo;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * 상품 조회 API 통합 테스트.
 *
 * <p>앱이 뜰 때 {@link ProductSampleDataLoader}가 1001~1005 상품을 미리 넣어 두므로,
 * 그 데이터를 그대로 사용해 정상 조회와 404를 검증한다.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
class ProductControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@Test
	void 존재하는_상품을_조회하면_200과_상품_정보를_응답한다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}", 1001L))
				.andExpect(status().isOk())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.productId", is(1001)))
				.andExpect(jsonPath("$.name", is("무선 블루투스 이어폰")))
				// BigDecimal(scale=2)이 JSON에 59000.00으로 직렬화되고, jsonPath는 이를
				// Double로 읽으므로 is(int)가 아닌 closeTo로 수치만 비교한다.
				.andExpect(jsonPath("$.listPrice", closeTo(59000, 0.001)))
				.andExpect(jsonPath("$.saleStatus", is("ON_SALE")))
				.andExpect(jsonPath("$.maxOrderQuantity", is(5)));
	}

	@Test
	void 존재하지_않는_상품을_조회하면_404와_공통_에러_응답을_반환한다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}", 9999L))
				.andExpect(status().isNotFound())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code", is("PRODUCT_NOT_FOUND")))
				.andExpect(jsonPath("$.message").exists());
	}

}
