package com.chaseungyoon.productdetail.mockreview;

/**
 * 가짜 리뷰 서비스가 설정한 실패율에 따라 일부러 일으키는 장애. 500 응답으로 변환된다.
 */
public class MockReviewFailureException extends RuntimeException {

	public MockReviewFailureException(String message) {
		super(message);
	}

}
