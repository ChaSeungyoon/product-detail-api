package com.chaseungyoon.productdetail.product;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 앱 시작 시 샘플 상품 데이터를 넣는다.
 *
 * <p>상품 ID는 1001부터 1005까지 직접 지정한다. {@link Product}는 {@code @GeneratedValue}를
 * 쓰지 않으므로 자동 생성 ID와 겹칠 일이 없다.</p>
 */
@Component
public class ProductSampleDataLoader implements ApplicationRunner {

	private final ProductRepository productRepository;

	public ProductSampleDataLoader(ProductRepository productRepository) {
		this.productRepository = productRepository;
	}

	@Override
	public void run(ApplicationArguments args) {
		if (productRepository.count() > 0) {
			return;
		}

		productRepository.saveAll(List.of(
				new Product(1001L, "무선 블루투스 이어폰", new BigDecimal("59000"), SaleStatus.ON_SALE, 5),
				new Product(1002L, "접이식 캠핑 테이블", new BigDecimal("89000"), SaleStatus.ON_SALE, 3),
				new Product(1003L, "스테인리스 텀블러", new BigDecimal("21000"), SaleStatus.SOLD_OUT, 10),
				new Product(1004L, "구형 블루투스 스피커", new BigDecimal("45000"), SaleStatus.STOPPED, 2),
				new Product(1005L, "휴대용 미니 선풍기", new BigDecimal("15900"), SaleStatus.ON_SALE, 20)
		));
	}

}
