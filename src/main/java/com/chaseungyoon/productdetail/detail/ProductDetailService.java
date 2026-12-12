package com.chaseungyoon.productdetail.detail;

import com.chaseungyoon.productdetail.benefit.BenefitCalculator;
import com.chaseungyoon.productdetail.benefit.BenefitResult;
import com.chaseungyoon.productdetail.benefit.CouponRepository;
import com.chaseungyoon.productdetail.product.ProductResponse;
import com.chaseungyoon.productdetail.product.ProductService;
import com.chaseungyoon.productdetail.review.ReviewClient;
import com.chaseungyoon.productdetail.review.ReviewSummary;
import com.chaseungyoon.productdetail.stock.StockInfo;
import com.chaseungyoon.productdetail.stock.StockService;

import org.springframework.stereotype.Service;

/**
 * 상품 상세 조합 서비스. 상품 기본 정보, 혜택가, 재고, 리뷰 요약을 모아 한 번에 응답한다.
 *
 * <ol>
 *   <li>상품 기본 정보: {@link ProductService}의 캐시 경로(Cache-Aside)를 그대로 쓴다. 없는 상품이면 여기서 404가 난다.</li>
 *   <li>혜택가: 상품의 쿠폰 후보로 {@link BenefitCalculator}가 계산한다. (판매 상태와 관계없이 계산한다)</li>
 *   <li>재고: 캐시하지 않고 매번 읽는다.</li>
 *   <li>리뷰: {@link ReviewClient}는 예외를 던지지 않는다. 리뷰 서비스가 실패해도 리뷰 영역만 비고 상세는 정상 응답한다.</li>
 * </ol>
 */
@Service
public class ProductDetailService {

	private final ProductService productService;
	private final CouponRepository couponRepository;
	private final BenefitCalculator benefitCalculator;
	private final StockService stockService;
	private final ReviewClient reviewClient;

	public ProductDetailService(ProductService productService, CouponRepository couponRepository,
			BenefitCalculator benefitCalculator, StockService stockService, ReviewClient reviewClient) {
		this.productService = productService;
		this.couponRepository = couponRepository;
		this.benefitCalculator = benefitCalculator;
		this.stockService = stockService;
		this.reviewClient = reviewClient;
	}

	public ProductDetailResponse getDetail(Long productId) {
		ProductResponse product = productService.getProduct(productId);
		BenefitResult benefit = benefitCalculator.calculate(product.listPrice(),
				couponRepository.findByProductId(productId));
		StockInfo stock = stockService.getStock(productId, product.saleStatus());
		ReviewSummary review = reviewClient.getSummary(productId);
		return ProductDetailResponse.of(product, benefit, stock, review);
	}

}
