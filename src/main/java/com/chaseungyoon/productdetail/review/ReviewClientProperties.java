package com.chaseungyoon.productdetail.review;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * 리뷰 서비스 호출 설정 ({@code app.review-client.*}). 값을 정한 이유는 application.yml 주석에 있다.
 *
 * @param baseUrl        리뷰 서비스 주소
 * @param connectTimeout 연결 타임아웃
 * @param readTimeout    응답 타임아웃 (요청을 보낸 뒤 응답 헤더를 받을 때까지)
 */
@Validated
@ConfigurationProperties("app.review-client")
public record ReviewClientProperties(
		@NotBlank String baseUrl,
		@NotNull Duration connectTimeout,
		@NotNull Duration readTimeout) {
}
