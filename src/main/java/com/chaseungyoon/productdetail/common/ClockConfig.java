package com.chaseungyoon.productdetail.common;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 현재 시각을 제공하는 {@link Clock} 빈 설정.
 *
 * <p>서버의 시스템 기본 시간대에 의존하지 않도록 {@code app.time-zone} 설정값(기본 Asia/Seoul)을
 * 명시적으로 사용한다. 테스트에서는 {@link Clock#fixed}로 바꿔 끼워 시각을 고정한다.</p>
 */
@Configuration
public class ClockConfig {

	@Bean
	public Clock clock(@Value("${app.time-zone}") String timeZone) {
		return Clock.system(ZoneId.of(timeZone));
	}

}
