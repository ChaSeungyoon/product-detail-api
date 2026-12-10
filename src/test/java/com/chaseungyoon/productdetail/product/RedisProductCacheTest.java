package com.chaseungyoon.productdetail.product;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.http.converter.json.Jackson2ObjectMapperBuilder;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * {@link RedisProductCache} 단위 테스트.
 *
 * <p>Redis 서버 없이 {@link StringRedisTemplate}을 목으로 바꿔 키·TTL·JSON 형식과 오류 처리를 검증한다.
 * ObjectMapper는 Spring Boot와 같은 기본 설정을 쓰는 {@link Jackson2ObjectMapperBuilder}로 만든다.</p>
 */
class RedisProductCacheTest {

	private static final Duration TTL = Duration.ofMinutes(10);

	private final ObjectMapper objectMapper = Jackson2ObjectMapperBuilder.json().build();

	private StringRedisTemplate redisTemplate;
	private ValueOperations<String, String> valueOperations;
	private RedisProductCache cache;

	@BeforeEach
	@SuppressWarnings("unchecked")
	void setUp() {
		redisTemplate = mock(StringRedisTemplate.class);
		valueOperations = mock(ValueOperations.class);
		given(redisTemplate.opsForValue()).willReturn(valueOperations);
		cache = new RedisProductCache(redisTemplate, objectMapper, TTL);
	}

	private static ProductResponse sample() {
		return new ProductResponse(1001L, "무선 블루투스 이어폰", new BigDecimal("59000"), SaleStatus.ON_SALE, 5);
	}

	@Test
	void 저장하면_product_아이디_키에_JSON과_설정된_TTL로_넣는다() {
		cache.put(1001L, sample());

		ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
		verify(valueOperations).set(eq("product:1001"), json.capture(), eq(TTL));
		assertThat(json.getValue())
				.startsWith("{")
				.contains("\"productId\":1001")
				.contains("\"listPrice\":59000,")
				.doesNotContain("59000.0")
				.doesNotContain("@class");
	}

	@Test
	void 저장한_JSON을_다시_읽으면_금액_scale까지_같은_값이_된다() {
		cache.put(1001L, sample());
		ArgumentCaptor<String> json = ArgumentCaptor.forClass(String.class);
		verify(valueOperations).set(anyString(), json.capture(), any(Duration.class));
		given(valueOperations.get("product:1001")).willReturn(json.getValue());

		Optional<ProductResponse> result = cache.get(1001L);

		// record의 equals는 BigDecimal.equals(scale까지 비교)를 쓰므로 59000.00이면 실패한다
		assertThat(result).contains(sample());
		assertThat(result.get().listPrice().scale()).isZero();
	}

	@Test
	void 키가_없으면_빈_값을_돌려준다() {
		given(valueOperations.get("product:1001")).willReturn(null);

		assertThat(cache.get(1001L)).isEmpty();
	}

	@Test
	void 조회_중_Redis_오류가_나면_예외_없이_빈_값을_돌려준다() {
		given(valueOperations.get("product:1001")).willThrow(new RedisConnectionFailureException("연결 실패"));

		assertThat(cache.get(1001L)).isEmpty();
	}

	@Test
	void 캐시_값이_깨져_있으면_미스로_처리한다() {
		given(valueOperations.get("product:1001")).willReturn("{깨진 JSON");

		assertThat(cache.get(1001L)).isEmpty();
	}

	@Test
	void 저장_중_Redis_오류가_나도_예외를_던지지_않는다() {
		willThrow(new RedisConnectionFailureException("연결 실패"))
				.given(valueOperations).set(anyString(), anyString(), any(Duration.class));

		assertThatCode(() -> cache.put(1001L, sample())).doesNotThrowAnyException();
	}

	@Test
	void 삭제하면_product_아이디_키를_지운다() {
		cache.evict(1001L);

		verify(redisTemplate).delete("product:1001");
	}

	@Test
	void 삭제_중_Redis_오류가_나도_예외를_던지지_않는다() {
		given(redisTemplate.delete("product:1001")).willThrow(new RedisConnectionFailureException("연결 실패"));

		assertThatCode(() -> cache.evict(1001L)).doesNotThrowAnyException();
	}

}
