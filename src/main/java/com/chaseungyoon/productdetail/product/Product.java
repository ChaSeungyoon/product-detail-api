package com.chaseungyoon.productdetail.product;

import java.math.BigDecimal;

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

}
