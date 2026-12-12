package com.chaseungyoon.productdetail.stock;

import static org.assertj.core.api.Assertions.assertThat;

import com.chaseungyoon.productdetail.product.SaleStatus;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * 구매 가능 여부 규칙: 판매 상태가 ON_SALE이고 재고가 0보다 클 때만 구매 가능.
 * 재고 경계값(0, 1)을 판매 상태별로 확인한다.
 */
class StockInfoTest {

	@ParameterizedTest(name = "{0}, 재고 {1}개 → available={2}")
	@CsvSource({
			"ON_SALE,  0, false",
			"ON_SALE,  1, true",
			"SOLD_OUT, 0, false",
			"SOLD_OUT, 1, false",
			"STOPPED,  0, false",
			"STOPPED,  1, false"
	})
	void 판매중이고_재고가_있을_때만_구매_가능하다(SaleStatus saleStatus, int quantity, boolean expected) {
		StockInfo stock = StockInfo.of(saleStatus, quantity);

		assertThat(stock.available()).isEqualTo(expected);
		assertThat(stock.quantity()).isEqualTo(quantity);
	}

}
