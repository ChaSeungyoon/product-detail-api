package com.chaseungyoon.productdetail.product;

import java.math.BigDecimal;

/**
 * 상품 조회 응답 DTO.
 *
 * <p>지금은 상품 기본 정보만 담는다. 혜택가·재고·리뷰는 다음 단계에서 추가한다.</p>
 */
public record ProductResponse(
		Long productId,
		String name,
		BigDecimal listPrice,
		SaleStatus saleStatus,
		Integer maxOrderQuantity
) {

	public static ProductResponse from(Product product) {
		return new ProductResponse(
				product.getProductId(),
				product.getName(),
				product.getListPrice(),
				product.getSaleStatus(),
				product.getMaxOrderQuantity()
		);
	}

}
