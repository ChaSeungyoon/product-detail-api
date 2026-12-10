package com.chaseungyoon.productdetail.mockreview;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

/**
 * 가짜 리뷰 서비스 엔드포인트. 외부 리뷰 서비스라고 가정하고, 우리 서비스는 {@code review.ReviewClient}로 HTTP 호출한다.
 */
@RestController
public class MockReviewController {

	private final MockReviewService mockReviewService;

	public MockReviewController(MockReviewService mockReviewService) {
		this.mockReviewService = mockReviewService;
	}

	@GetMapping("/mock-review/products/{productId}/summary")
	public MockReviewSummaryResponse getSummary(@PathVariable Long productId) {
		return mockReviewService.getSummary(productId);
	}

}
