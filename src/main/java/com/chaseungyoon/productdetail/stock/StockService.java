package com.chaseungyoon.productdetail.stock;

import com.chaseungyoon.productdetail.product.SaleStatus;

import org.springframework.stereotype.Service;

/**
 * 재고 조회 서비스. 캐시하지 않는다.
 */
@Service
public class StockService {

	private final StockRepository stockRepository;

	public StockService(StockRepository stockRepository) {
		this.stockRepository = stockRepository;
	}

	/**
	 * 상품의 재고와 구매 가능 여부를 돌려준다. 판매 상태는 상품 기본 정보에서 받아 온다.
	 */
	public StockInfo getStock(Long productId, SaleStatus saleStatus) {
		return StockInfo.of(saleStatus, stockRepository.findQuantityByProductId(productId));
	}

}
