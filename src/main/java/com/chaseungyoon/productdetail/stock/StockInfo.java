package com.chaseungyoon.productdetail.stock;

import com.chaseungyoon.productdetail.product.SaleStatus;

/**
 * 재고·구매 가능 여부.
 *
 * @param available 구매 가능 여부. 판매 상태가 {@code ON_SALE}이고 재고가 0보다 클 때만 {@code true}
 * @param quantity  재고 수량 (구매 불가여도 그대로 보여 준다)
 */
public record StockInfo(boolean available, int quantity) {

	public static StockInfo of(SaleStatus saleStatus, int quantity) {
		boolean available = saleStatus == SaleStatus.ON_SALE && quantity > 0;
		return new StockInfo(available, quantity);
	}

}
