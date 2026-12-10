package com.chaseungyoon.productdetail.product;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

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

	@PutMapping("/api/products/{productId}")
	public ProductResponse updateProduct(@PathVariable Long productId,
			@Valid @RequestBody ProductUpdateRequest request) {
		return productService.updateProduct(productId, request);
	}

}
