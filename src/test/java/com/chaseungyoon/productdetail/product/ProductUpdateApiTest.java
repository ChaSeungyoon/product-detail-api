package com.chaseungyoon.productdetail.product;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * 상품 수정 API(PUT /api/products/{id}) 테스트: 정상, 404, 400과 경계값.
 *
 * <p>상품 데이터를 수정하므로 클래스가 끝나면 컨텍스트(H2 포함)를 버린다. 수정 대상은 1005번 상품만 쓴다.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(InMemoryProductCache.Config.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ProductUpdateApiTest {

	private static final long PRODUCT_ID = 1005L;

	@Autowired
	private MockMvc mockMvc;

	private ResultActions putProduct(long productId, String json) throws Exception {
		return mockMvc.perform(put("/api/products/{productId}", productId)
				.contentType(MediaType.APPLICATION_JSON)
				.content(json));
	}

	private static String body(String name, String listPrice, String saleStatus, String maxOrderQuantity) {
		return """
				{"name":%s,"listPrice":%s,"saleStatus":%s,"maxOrderQuantity":%s}
				""".formatted(name, listPrice, saleStatus, maxOrderQuantity);
	}

	private ResultActions expectInvalid(ResultActions result) throws Exception {
		return result.andExpect(status().isBadRequest())
				.andExpect(content().contentType(MediaType.APPLICATION_JSON))
				.andExpect(jsonPath("$.code", is("INVALID_REQUEST")))
				.andExpect(jsonPath("$.message").exists());
	}

	// ── 정상 ──

	@Test
	void 정상_요청이면_200과_수정된_상품을_응답한다() throws Exception {
		putProduct(PRODUCT_ID, body("\"휴대용 미니 선풍기 2세대\"", "17900", "\"SOLD_OUT\"", "10"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.productId", is(1005)))
				.andExpect(jsonPath("$.name", is("휴대용 미니 선풍기 2세대")))
				.andExpect(jsonPath("$.listPrice", is(17900)))
				.andExpect(jsonPath("$.saleStatus", is("SOLD_OUT")))
				.andExpect(jsonPath("$.maxOrderQuantity", is(10)));
	}

	// ── 404 ──

	@Test
	void 없는_상품을_수정하면_404와_공통_에러_응답을_반환한다() throws Exception {
		putProduct(9999L, body("\"없는 상품\"", "10000", "\"ON_SALE\"", "1"))
				.andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code", is("PRODUCT_NOT_FOUND")))
				.andExpect(jsonPath("$.message").exists());
	}

	// ── 정가 경계값 ──

	@Test
	void 정가가_0원이면_400() throws Exception {
		expectInvalid(putProduct(PRODUCT_ID, body("\"상품\"", "0", "\"ON_SALE\"", "1")))
				.andExpect(jsonPath("$.message", containsString("listPrice")));
	}

	@Test
	void 정가가_1원이면_200() throws Exception {
		putProduct(PRODUCT_ID, body("\"상품\"", "1", "\"ON_SALE\"", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.listPrice", is(1)));
	}

	@Test
	void 정가가_음수면_400() throws Exception {
		expectInvalid(putProduct(PRODUCT_ID, body("\"상품\"", "-1000", "\"ON_SALE\"", "1")));
	}

	@Test
	void 정가에_원_미만이_있으면_400() throws Exception {
		expectInvalid(putProduct(PRODUCT_ID, body("\"상품\"", "59000.50", "\"ON_SALE\"", "1")))
				.andExpect(jsonPath("$.message", containsString("listPrice: 원 미만 금액은 입력할 수 없습니다.")));
	}

	@Test
	void 정가가_59000_00처럼_scale만_있으면_200이고_응답은_59000으로_나간다() throws Exception {
		putProduct(PRODUCT_ID, body("\"상품\"", "59000.00", "\"ON_SALE\"", "1"))
				.andExpect(status().isOk())
				.andExpect(content().string(containsString("\"listPrice\":59000,")));
	}

	// ── 최대 주문 수량 경계값 ──

	@Test
	void 최대_주문_수량이_0이면_400() throws Exception {
		expectInvalid(putProduct(PRODUCT_ID, body("\"상품\"", "10000", "\"ON_SALE\"", "0")))
				.andExpect(jsonPath("$.message", containsString("maxOrderQuantity")));
	}

	@Test
	void 최대_주문_수량이_1이면_200() throws Exception {
		putProduct(PRODUCT_ID, body("\"상품\"", "10000", "\"ON_SALE\"", "1"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.maxOrderQuantity", is(1)));
	}

	// ── 그 밖의 잘못된 입력 ──

	@Test
	void 상품명이_공백이면_400() throws Exception {
		expectInvalid(putProduct(PRODUCT_ID, body("\"   \"", "10000", "\"ON_SALE\"", "1")))
				.andExpect(jsonPath("$.message", containsString("name")));
	}

	@Test
	void 상품명이_255자면_200_256자면_400() throws Exception {
		putProduct(PRODUCT_ID, body("\"" + "가".repeat(255) + "\"", "10000", "\"ON_SALE\"", "1"))
				.andExpect(status().isOk());
		expectInvalid(putProduct(PRODUCT_ID, body("\"" + "가".repeat(256) + "\"", "10000", "\"ON_SALE\"", "1")))
				.andExpect(jsonPath("$.message", containsString("name")));
	}

	@Test
	void 필수_항목이_null이면_항목별로_400_메시지에_모두_담는다() throws Exception {
		expectInvalid(putProduct(PRODUCT_ID, body("null", "null", "null", "null")))
				.andExpect(jsonPath("$.message", containsString("name")))
				.andExpect(jsonPath("$.message", containsString("listPrice")))
				.andExpect(jsonPath("$.message", containsString("saleStatus")))
				.andExpect(jsonPath("$.message", containsString("maxOrderQuantity")));
	}

	@Test
	void 없는_판매_상태면_400() throws Exception {
		expectInvalid(putProduct(PRODUCT_ID, body("\"상품\"", "10000", "\"DELETED\"", "1")));
	}

	@Test
	void 정가_자리에_문자가_오면_400() throws Exception {
		expectInvalid(putProduct(PRODUCT_ID, body("\"상품\"", "\"만원\"", "\"ON_SALE\"", "1")));
	}

	@Test
	void JSON이_깨져_있으면_400() throws Exception {
		expectInvalid(putProduct(PRODUCT_ID, "{\"name\": "));
	}

}
