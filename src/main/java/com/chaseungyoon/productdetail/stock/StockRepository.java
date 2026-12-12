package com.chaseungyoon.productdetail.stock;

import java.util.Map;

import org.springframework.stereotype.Repository;

/**
 * 상품별 재고 수량 조회 저장소.
 *
 * <p>쿠폰과 같은 이유로 DB 테이블이 아니라 코드 안의 샘플 데이터(메모리)로 둔다. 재고를 바꾸는 API는 없다.
 * 재고는 자주 바뀌는 값이라 캐시하지 않고 매번 여기서 읽는다.</p>
 */
@Repository
public class StockRepository {

	/** 상품 ID → 재고 수량. 1004(판매중지)는 재고가 있어도 판매 불가인 경우를 보여 주려고 30개로 둔다. */
	private static final Map<Long, Integer> QUANTITY_BY_PRODUCT = Map.of(
			1001L, 120,
			1002L, 8,
			1003L, 0,
			1004L, 30,
			1005L, 50);

	/**
	 * 상품의 재고 수량을 돌려준다.
	 *
	 * @return 재고 수량. 재고 데이터가 없는 상품은 0
	 */
	public int findQuantityByProductId(Long productId) {
		return QUANTITY_BY_PRODUCT.getOrDefault(productId, 0);
	}

}
