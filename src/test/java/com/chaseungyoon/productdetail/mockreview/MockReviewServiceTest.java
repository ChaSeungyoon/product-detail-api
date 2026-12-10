package com.chaseungyoon.productdetail.mockreview;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Duration;

import org.junit.jupiter.api.Test;

/**
 * 가짜 리뷰 서비스의 지연·실패율 단위 테스트.
 *
 * <p>실패율은 0.0(항상 성공)과 1.0(항상 실패)만 써서 결과가 매번 같게 한다.</p>
 */
class MockReviewServiceTest {

	@Test
	void 샘플_상품의_리뷰_요약을_돌려준다() {
		MockReviewService service = new MockReviewService(new MockReviewProperties(Duration.ZERO, 0.0));

		assertThat(service.getSummary(1001L))
				.isEqualTo(new MockReviewSummaryResponse(1001L, new BigDecimal("4.5"), 128));
	}

	@Test
	void 샘플에_없는_상품은_리뷰_0개로_응답한다() {
		MockReviewService service = new MockReviewService(new MockReviewProperties(Duration.ZERO, 0.0));

		assertThat(service.getSummary(9999L)).isEqualTo(new MockReviewSummaryResponse(9999L, null, 0));
	}

	@Test
	void 실패율이_0이면_항상_성공한다() {
		MockReviewService service = new MockReviewService(new MockReviewProperties(Duration.ZERO, 0.0));

		for (int i = 0; i < 100; i++) {
			assertThat(service.getSummary(1002L).reviewCount()).isEqualTo(57);
		}
	}

	@Test
	void 실패율이_1이면_항상_실패한다() {
		MockReviewService service = new MockReviewService(new MockReviewProperties(Duration.ZERO, 1.0));

		for (int i = 0; i < 100; i++) {
			assertThatThrownBy(() -> service.getSummary(1002L)).isInstanceOf(MockReviewFailureException.class);
		}
	}

	@Test
	void 설정한_지연만큼_늦게_응답한다() {
		Duration delay = Duration.ofMillis(300);
		MockReviewService service = new MockReviewService(new MockReviewProperties(delay, 0.0));

		long startNanos = System.nanoTime();
		service.getSummary(1001L);

		assertThat(Duration.ofNanos(System.nanoTime() - startNanos)).isGreaterThanOrEqualTo(delay);
	}

	@Test
	void 지연한_뒤에_실패한다() {
		Duration delay = Duration.ofMillis(300);
		MockReviewService service = new MockReviewService(new MockReviewProperties(delay, 1.0));

		long startNanos = System.nanoTime();
		assertThatThrownBy(() -> service.getSummary(1001L)).isInstanceOf(MockReviewFailureException.class);

		assertThat(Duration.ofNanos(System.nanoTime() - startNanos)).isGreaterThanOrEqualTo(delay);
	}

	@Test
	void 실패율이_0보다_작거나_1보다_크면_설정_오류다() {
		assertThatThrownBy(() -> new MockReviewProperties(Duration.ZERO, -0.1))
				.isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new MockReviewProperties(Duration.ZERO, 1.1))
				.isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	void 지연이_음수면_설정_오류다() {
		assertThatThrownBy(() -> new MockReviewProperties(Duration.ofMillis(-1), 0.0))
				.isInstanceOf(IllegalArgumentException.class);
	}

}
