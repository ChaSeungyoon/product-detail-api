package com.chaseungyoon.productdetail.product;

import java.util.Optional;

/**
 * 상품 기본 정보 캐시.
 *
 * <p>구현체는 캐시 저장소 오류를 밖으로 던지지 않아야 한다. 캐시가 죽어도 조회는 DB로 정상 응답해야 하기 때문이다.
 * 조회 실패는 캐시 미스({@link Optional#empty()})로, 저장·삭제 실패는 무시(로그만)로 처리한다.</p>
 */
public interface ProductCache {

	Optional<ProductResponse> get(Long productId);

	void put(Long productId, ProductResponse product);

	void evict(Long productId);

}
