package com.chaseungyoon.productdetail.detail;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProductDetailController {

	private final ProductDetailService productDetailService;

	public ProductDetailController(ProductDetailService productDetailService) {
		this.productDetailService = productDetailService;
	}

	@GetMapping("/api/products/{productId}/detail")
	public ProductDetailResponse getDetail(@PathVariable Long productId) {
		return productDetailService.getDetail(productId);
	}

}
