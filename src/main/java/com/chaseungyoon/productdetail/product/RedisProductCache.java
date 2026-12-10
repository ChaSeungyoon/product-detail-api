package com.chaseungyoon.productdetail.product;

import java.time.Duration;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Redis에 상품 기본 정보를 JSON 문자열로 저장하는 캐시.
 *
 * <p>Java 직렬화나 타입 정보({@code @class})가 붙는 직렬화기를 쓰지 않고, {@link StringRedisTemplate}과
 * 앱의 {@link ObjectMapper}로 직접 변환한다. 그래서 {@code redis-cli GET product:1001}로 값을 바로 읽을 수 있다.</p>
 *
 * <p>Redis 오류(연결 실패, 타임아웃 등)와 JSON 변환 오류는 모두 잡아서 경고 로그만 남긴다.</p>
 */
@Component
public class RedisProductCache implements ProductCache {

	private static final Logger log = LoggerFactory.getLogger(RedisProductCache.class);

	private static final String KEY_PREFIX = "product:";

	private final StringRedisTemplate redisTemplate;
	private final ObjectMapper objectMapper;
	private final Duration ttl;

	public RedisProductCache(StringRedisTemplate redisTemplate, ObjectMapper objectMapper,
			@Value("${app.cache.product-ttl}") Duration ttl) {
		this.redisTemplate = redisTemplate;
		this.objectMapper = objectMapper;
		this.ttl = ttl;
	}

	@Override
	public Optional<ProductResponse> get(Long productId) {
		String key = key(productId);
		String json;
		try {
			json = redisTemplate.opsForValue().get(key);
		}
		catch (RuntimeException ex) {
			log.warn("상품 캐시 조회 실패, DB에서 조회합니다. key={}, error={}", key, ex.toString());
			return Optional.empty();
		}
		if (json == null) {
			return Optional.empty();
		}
		try {
			return Optional.of(objectMapper.readValue(json, ProductResponse.class));
		}
		catch (JsonProcessingException ex) {
			// 깨진 값이나 예전 형식의 값은 미스로 보고 DB에서 다시 읽는다 (다음 저장 때 덮어쓴다)
			log.warn("상품 캐시 값을 읽을 수 없어 미스로 처리합니다. key={}, error={}", key, ex.toString());
			return Optional.empty();
		}
	}

	@Override
	public void put(Long productId, ProductResponse product) {
		String key = key(productId);
		try {
			String json = objectMapper.writeValueAsString(product);
			redisTemplate.opsForValue().set(key, json, ttl);
		}
		catch (JsonProcessingException | RuntimeException ex) {
			log.warn("상품 캐시 저장 실패, 응답에는 영향 없음. key={}, error={}", key, ex.toString());
		}
	}

	@Override
	public void evict(Long productId) {
		String key = key(productId);
		try {
			redisTemplate.delete(key);
		}
		catch (RuntimeException ex) {
			// DB는 이미 바뀌었으므로 TTL이 끝날 때까지 옛 값이 보일 수 있다
			log.warn("상품 캐시 삭제 실패, TTL({}) 동안 옛 값이 보일 수 있습니다. key={}, error={}", ttl, key, ex.toString());
		}
	}

	private static String key(Long productId) {
		return KEY_PREFIX + productId;
	}

}
