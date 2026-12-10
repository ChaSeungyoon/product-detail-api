package com.chaseungyoon.productdetail.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.is;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import jakarta.persistence.EntityManagerFactory;

/**
 * Cache-Aside 동작 통합 테스트.
 *
 * <p>"DB를 거쳤는지"는 Hibernate 통계의 SQL 실행 횟수(prepared statement 수)로 센다.
 * 캐시는 테스트용 메모리 캐시를 쓴다(Redis 없이 실행).</p>
 *
 * <p>상품 데이터를 수정하므로 클래스가 끝나면 컨텍스트(H2 포함)를 버려 다른 테스트에 영향이 없게 한다.
 * 커밋 후 캐시 삭제를 검증해야 하므로 {@code @Transactional} 롤백은 쓰지 않는다.</p>
 */
@SpringBootTest(properties = "spring.jpa.properties.hibernate.generate_statistics=true")
@AutoConfigureMockMvc
@Import(InMemoryProductCache.Config.class)
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class ProductCacheIntegrationTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private InMemoryProductCache cache;

	@Autowired
	private EntityManagerFactory entityManagerFactory;

	private Statistics statistics;

	@BeforeEach
	void setUp() {
		cache.clear();
		statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
		statistics.clear();
	}

	@Test
	void 두_번째_조회는_DB를_거치지_않고_캐시에서_응답한다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}", 1002L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name", is("접이식 캠핑 테이블")));
		long queriesAfterFirst = statistics.getPrepareStatementCount();
		assertThat(queriesAfterFirst).isEqualTo(1);
		assertThat(cache.contains(1002L)).isTrue();

		mockMvc.perform(get("/api/products/{productId}", 1002L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name", is("접이식 캠핑 테이블")))
				.andExpect(jsonPath("$.listPrice", is(89000)));

		assertThat(statistics.getPrepareStatementCount()).isEqualTo(queriesAfterFirst);
	}

	@Test
	void 수정하면_캐시가_지워지고_다음_조회는_DB에서_새_값을_읽는다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}", 1001L)).andExpect(status().isOk());
		assertThat(cache.contains(1001L)).isTrue();

		mockMvc.perform(put("/api/products/{productId}", 1001L)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"name":"무선 이어폰 2세대","listPrice":62000,"saleStatus":"SOLD_OUT","maxOrderQuantity":3}
								"""))
				.andExpect(status().isOk());
		assertThat(cache.contains(1001L)).isFalse();

		statistics.clear();
		mockMvc.perform(get("/api/products/{productId}", 1001L))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.name", is("무선 이어폰 2세대")))
				.andExpect(jsonPath("$.listPrice", is(62000)))
				.andExpect(jsonPath("$.saleStatus", is("SOLD_OUT")))
				.andExpect(jsonPath("$.maxOrderQuantity", is(3)));

		assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
		assertThat(cache.get(1001L)).hasValueSatisfying(
				cached -> assertThat(cached.name()).isEqualTo("무선 이어폰 2세대"));
	}

	@Test
	void 없는_상품은_캐시하지_않는다() throws Exception {
		mockMvc.perform(get("/api/products/{productId}", 9999L)).andExpect(status().isNotFound());

		assertThat(cache.contains(9999L)).isFalse();
	}

}
