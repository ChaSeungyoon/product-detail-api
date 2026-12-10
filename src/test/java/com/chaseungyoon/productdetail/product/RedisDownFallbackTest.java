package com.chaseungyoon.productdetail.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.net.ServerSocket;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Redis가 죽어 있을 때도 상품 조회·수정이 DB로 정상 동작하는지 검증한다.
 *
 * <p>목이 아니라 <b>실제 {@link RedisProductCache}</b>를 쓰고, Redis 접속 포트를 아무도 듣지 않는 포트로 바꿔
 * 실제 연결 실패를 일으킨다. (빈 포트를 하나 받아 바로 닫은 뒤 그 포트를 쓴다)</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class RedisDownFallbackTest {

	@DynamicPropertySource
	static void redisPointsToClosedPort(DynamicPropertyRegistry registry) throws IOException {
		int closedPort;
		try (ServerSocket socket = new ServerSocket(0)) {
			closedPort = socket.getLocalPort();
		}
		registry.add("spring.data.redis.host", () -> "localhost");
		registry.add("spring.data.redis.port", () -> closedPort);
	}

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ProductCache productCache;

	@Test
	void 실제_Redis_캐시_구현을_쓰고_있다() {
		assertThat(productCache).isInstanceOf(RedisProductCache.class);
	}

	@Test
	void Redis에_연결할_수_없어도_조회는_DB에서_200으로_응답한다() throws Exception {
		for (int i = 0; i < 2; i++) {
			mockMvc.perform(get("/api/products/{productId}", 1002L))
					.andExpect(status().isOk())
					.andExpect(jsonPath("$.productId", is(1002)))
					.andExpect(jsonPath("$.name", is("접이식 캠핑 테이블")))
					.andExpect(jsonPath("$.listPrice", is(89000)));
		}
	}

	@Test
	void Redis에_연결할_수_없어도_수정은_200이고_이후_조회에_반영된다() throws Exception {
		mockMvc.perform(put("/api/products/{productId}", 1003L)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"스테인리스 텀블러 대용량","listPrice":25000,"saleStatus":"ON_SALE","maxOrderQuantity":8}
								"""))
				.andExpect(status().isOk());

		mockMvc.perform(get("/api/products/{productId}", 1003L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name", is("스테인리스 텀블러 대용량")))
				.andExpect(jsonPath("$.listPrice", is(25000)))
				.andExpect(jsonPath("$.saleStatus", is("ON_SALE")));
	}

}
