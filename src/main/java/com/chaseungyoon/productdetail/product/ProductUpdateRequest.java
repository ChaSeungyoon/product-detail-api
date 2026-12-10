package com.chaseungyoon.productdetail.product;

import java.math.BigDecimal;

import com.chaseungyoon.productdetail.common.WholeWon;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * 상품 수정 요청 DTO. 부분 수정이 아니므로 모든 항목이 필수다.
 *
 * @param name             상품명 (공백 불가, 255자 이하)
 * @param listPrice        정가 (1원 이상, 원 미만 불가. 59000.00처럼 scale만 있는 값은 허용)
 * @param saleStatus       판매 상태
 * @param maxOrderQuantity 최대 주문 수량 (1 이상)
 */
public record ProductUpdateRequest(
		@NotBlank @Size(max = 255) String name,
		@NotNull @Positive @WholeWon BigDecimal listPrice,
		@NotNull SaleStatus saleStatus,
		@NotNull @Min(1) Integer maxOrderQuantity
) {
}
