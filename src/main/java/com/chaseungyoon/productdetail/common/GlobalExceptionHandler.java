package com.chaseungyoon.productdetail.common;

import java.util.stream.Collectors;

import com.chaseungyoon.productdetail.mockreview.MockReviewFailureException;
import com.chaseungyoon.productdetail.product.ProductNotFoundException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 모든 컨트롤러에서 발생하는 예외를 공통 형식({@code { code, message }})으로 변환한다.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

	private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

	private static final String INVALID_REQUEST = "INVALID_REQUEST";

	@ExceptionHandler(ProductNotFoundException.class)
	public ResponseEntity<ErrorResponse> handleProductNotFound(ProductNotFoundException ex) {
		ErrorResponse body = new ErrorResponse("PRODUCT_NOT_FOUND", ex.getMessage());
		return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
	}

	/**
	 * 가짜 리뷰 서비스가 설정한 실패율에 따라 일부러 낸 장애. 외부 서비스의 500 응답을 흉내 낸다.
	 */
	@ExceptionHandler(MockReviewFailureException.class)
	public ResponseEntity<ErrorResponse> handleMockReviewFailure(MockReviewFailureException ex) {
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ErrorResponse("MOCK_REVIEW_FAILURE", ex.getMessage()));
	}

	/**
	 * 요청 본문 검증(@Valid) 실패. 어떤 항목이 왜 틀렸는지 메시지에 모아 준다. 예: "listPrice: 원 미만 금액은 입력할 수 없습니다."
	 */
	@ExceptionHandler(MethodArgumentNotValidException.class)
	public ResponseEntity<ErrorResponse> handleValidation(MethodArgumentNotValidException ex) {
		String message = ex.getBindingResult().getFieldErrors().stream()
				.map(error -> error.getField() + ": " + error.getDefaultMessage())
				.sorted()
				.collect(Collectors.joining(", "));
		return ResponseEntity.badRequest().body(new ErrorResponse(INVALID_REQUEST, message));
	}

	/**
	 * 요청 본문을 읽을 수 없음: 깨진 JSON, 없는 판매 상태 값, 숫자 자리에 문자 등.
	 * 내부 파싱 오류 내용은 그대로 노출하지 않는다.
	 */
	@ExceptionHandler(HttpMessageNotReadableException.class)
	public ResponseEntity<ErrorResponse> handleNotReadable(HttpMessageNotReadableException ex) {
		return ResponseEntity.badRequest()
				.body(new ErrorResponse(INVALID_REQUEST, "요청 본문을 읽을 수 없습니다. JSON 형식과 각 항목의 값을 확인해 주세요."));
	}

	/**
	 * 경로 변수 타입이 맞지 않음: 예) {@code /api/products/abc/detail}.
	 * 아래 전체 예외 처리에 걸려 500이 되지 않도록 400으로 따로 처리한다.
	 */
	@ExceptionHandler(MethodArgumentTypeMismatchException.class)
	public ResponseEntity<ErrorResponse> handleTypeMismatch(MethodArgumentTypeMismatchException ex) {
		return ResponseEntity.badRequest()
				.body(new ErrorResponse(INVALID_REQUEST, "요청 경로나 파라미터 값의 형식이 올바르지 않습니다: " + ex.getName()));
	}

	/**
	 * 예상하지 못한 예외. 내부 오류 메시지는 응답에 넣지 않고 서버 로그에만 남긴다.
	 *
	 * <p>단, Spring이 상태 코드를 정해 둔 예외(없는 경로 404, 지원하지 않는 메서드 405 등,
	 * {@link org.springframework.web.ErrorResponse} 구현체)는 그 상태 코드를 유지한다.
	 * 전체 예외를 잡으면서 이런 요청까지 500이 되지 않게 하기 위해서다.</p>
	 */
	@ExceptionHandler(Exception.class)
	public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex) {
		if (ex instanceof org.springframework.web.ErrorResponse springError
				&& !springError.getStatusCode().is5xxServerError()) {
			HttpStatus status = HttpStatus.valueOf(springError.getStatusCode().value());
			return ResponseEntity.status(status)
					.body(new ErrorResponse(status.name(), "요청을 처리할 수 없습니다: " + status.getReasonPhrase()));
		}
		log.error("예상하지 못한 오류가 발생했습니다.", ex);
		return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
				.body(new ErrorResponse("INTERNAL_ERROR", "일시적인 오류가 발생했습니다. 잠시 후 다시 시도해 주세요."));
	}

}
