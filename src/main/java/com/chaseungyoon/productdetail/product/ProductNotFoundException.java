package com.chaseungyoon.productdetail.product;

/**
 * 요청한 상품 ID가 존재하지 않을 때 던지는 예외.
 */
public class ProductNotFoundException extends RuntimeException {

	public ProductNotFoundException(Long productId) {
		super("상품을 찾을 수 없습니다. productId=" + productId);
	}

}
