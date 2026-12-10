package com.chaseungyoon.productdetail.product;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 테스트용 메모리 캐시. Redis 없이 Cache-Aside 흐름(조회·저장·삭제)을 검증할 때 쓴다.
 *
 * <p>통합 테스트에서 {@code @Import(InMemoryProductCache.Config.class)}로 등록하면
 * 실제 {@link RedisProductCache} 대신 이 캐시가 주입된다({@code @Primary}).
 * 로컬에 Redis가 떠 있어도 테스트가 실제 Redis에 값을 쓰지 않게 하는 목적도 있다.</p>
 */
public class InMemoryProductCache implements ProductCache {

	private final Map<Long, ProductResponse> store = new ConcurrentHashMap<>();

	@Override
	public Optional<ProductResponse> get(Long productId) {
		return Optional.ofNullable(store.get(productId));
	}

	@Override
	public void put(Long productId, ProductResponse product) {
		store.put(productId, product);
	}

	@Override
	public void evict(Long productId) {
		store.remove(productId);
	}

	public boolean contains(Long productId) {
		return store.containsKey(productId);
	}

	public void clear() {
		store.clear();
	}

	@TestConfiguration
	public static class Config {

		@Bean
		@Primary
		public InMemoryProductCache inMemoryProductCache() {
			return new InMemoryProductCache();
		}

	}

}
