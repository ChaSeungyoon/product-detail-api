package com.chaseungyoon.productdetail.product;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.chaseungyoon.productdetail.common.WonAmounts;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * 상품 엔티티.
 *
 * <p>1단계에는 상품을 새로 만드는 API가 없어 ID를 자동 생성({@code @GeneratedValue})하지 않고,
 * 데이터를 넣는 쪽(샘플 데이터 로더 등)이 ID를 직접 지정한다. 이후 단계에서 상품 생성 API가
 * 추가된다면 그때 ID 할당 전략을 다시 정해야 한다.</p>
 */
@Entity
@Table(name = "product")
public class Product {

	@Id
	@Column(name = "product_id")
	private Long productId;

	@Column(nullable = false)
	private String name;

	@Column(name = "list_price", nullable = false, precision = 15, scale = 0)
	private BigDecimal listPrice;

	@Enumerated(EnumType.STRING)
	@Column(name = "sale_status", nullable = false)
	private SaleStatus saleStatus;

	@Column(name = "max_order_quantity", nullable = false)
	private Integer maxOrderQuantity;

	protected Product() {
		// JPA 기본 생성자
	}

	public Product(Long productId, String name, BigDecimal listPrice, SaleStatus saleStatus,
			Integer maxOrderQuantity) {
		this.productId = productId;
		this.name = name;
		this.listPrice = listPrice;
		this.saleStatus = saleStatus;
		this.maxOrderQuantity = maxOrderQuantity;
	}

	public Long getProductId() {
		return productId;
	}

	public String getName() {
		return name;
	}

	public BigDecimal getListPrice() {
		return listPrice;
	}

	public SaleStatus getSaleStatus() {
		return saleStatus;
	}

	public Integer getMaxOrderQuantity() {
		return maxOrderQuantity;
	}

	/**
	 * 상품 기본 정보를 수정한다. 트랜잭션 안에서 호출하면 변경 감지로 저장된다.
	 *
	 * <p>요청 검증에서 먼저 걸러지지만, 엔티티 불변식으로도 정가의 원 미만을 거부한다.
	 * 59000.00처럼 scale만 있는 값은 scale 0(59000)으로 맞춰 저장·응답·캐시에서 금액 표기가 바뀌지 않게 한다.
	 * ({@code stripTrailingZeros()}는 5.9E+4가 되므로 쓰지 않는다)</p>
	 */
	public void update(String name, BigDecimal listPrice, SaleStatus saleStatus, Integer maxOrderQuantity) {
		WonAmounts.requireWholeWon(listPrice, "정가");
		this.name = name;
		this.listPrice = listPrice.setScale(0, RoundingMode.UNNECESSARY);
		this.saleStatus = saleStatus;
		this.maxOrderQuantity = maxOrderQuantity;
	}

}
