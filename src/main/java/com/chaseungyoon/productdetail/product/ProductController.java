package com.chaseungyoon.productdetail.product;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProductController {

	private final ProductService productService;

	public ProductController(ProductService productService) {
		this.productService = productService;
	}

	@GetMapping("/api/products/{productId}")
	public ProductResponse getProduct(@PathVariable Long productId) {
		return productService.getProduct(productId);
	}

}
