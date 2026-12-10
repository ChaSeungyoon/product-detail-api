package com.chaseungyoon.productdetail.product;

import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * 상품 조회·수정 서비스.
 *
 * <p>조회는 Cache-Aside: 캐시를 먼저 보고, 없으면 DB에서 읽어 캐시에 넣는다.
 * 수정은 DB에 반영하고 <b>커밋이 끝난 뒤</b> 해당 상품 캐시를 지운다.</p>
 */
@Service
public class ProductService {

	private final ProductRepository productRepository;
	private final ProductCache productCache;

	public ProductService(ProductRepository productRepository, ProductCache productCache) {
		this.productRepository = productRepository;
		this.productCache = productCache;
	}

	public ProductResponse getProduct(Long productId) {
		Optional<ProductResponse> cached = productCache.get(productId);
		if (cached.isPresent()) {
			return cached.get();
		}

		// 없는 상품(404)은 캐시하지 않는다
		Product product = productRepository.findById(productId)
				.orElseThrow(() -> new ProductNotFoundException(productId));
		ProductResponse response = ProductResponse.from(product);
		productCache.put(productId, response);
		return response;
	}

	@Transactional
	public ProductResponse updateProduct(Long productId, ProductUpdateRequest request) {
		Product product = productRepository.findById(productId)
				.orElseThrow(() -> new ProductNotFoundException(productId));
		product.update(request.name(), request.listPrice(), request.saleStatus(), request.maxOrderQuantity());

		// 커밋 전에 지우면, 그 사이 들어온 조회가 아직 커밋되지 않은 옛 데이터를 다시 캐시에 넣을 수 있다.
		// 그래서 커밋이 끝난 뒤에 지운다. (롤백되면 지우지 않는다)
		TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
			@Override
			public void afterCommit() {
				productCache.evict(productId);
			}
		});

		return ProductResponse.from(product);
	}

}
