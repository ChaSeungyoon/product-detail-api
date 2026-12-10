package com.chaseungyoon.productdetail.review;

import java.net.http.HttpClient;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 리뷰 서비스 호출용 {@link RestClient} 설정.
 *
 * <p>Java 기본 HttpClient를 쓴다. 연결 타임아웃은 HttpClient에, 응답 타임아웃은 요청마다 건다.
 * 응답 타임아웃은 "응답 헤더를 받을 때까지"의 시간이라, 헤더 이후 본문을 아주 느리게 보내는 경우는 끊지 못한다.</p>
 */
@Configuration
public class ReviewClientConfig {

	@Bean
	public RestClient reviewRestClient(RestClient.Builder builder, ReviewClientProperties properties) {
		HttpClient httpClient = HttpClient.newBuilder()
				.connectTimeout(properties.connectTimeout())
				// HTTP/2 업그레이드 시도 없이 평문 HTTP/1.1로 호출한다
				.version(HttpClient.Version.HTTP_1_1)
				.build();
		JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
		requestFactory.setReadTimeout(properties.readTimeout());

		return builder
				.baseUrl(properties.baseUrl())
				.requestFactory(requestFactory)
				.build();
	}

}
