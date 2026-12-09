package com.chaseungyoon.productdetail.common;

/**
 * 공통 에러 응답 형식.
 */
public record ErrorResponse(String code, String message) {
}
