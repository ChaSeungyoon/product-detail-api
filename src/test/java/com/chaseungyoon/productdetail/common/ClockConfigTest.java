package com.chaseungyoon.productdetail.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.ZoneId;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * {@link ClockConfig}가 application.yml의 {@code app.time-zone}(Asia/Seoul)으로
 * {@link Clock} 빈을 만드는지 확인한다. 서버 시스템 기본 시간대와 무관해야 한다.
 */
@SpringBootTest
class ClockConfigTest {

	@Autowired
	private Clock clock;

	@Test
	void Clock_빈의_시간대는_설정값인_Asia_Seoul이다() {
		assertThat(clock.getZone()).isEqualTo(ZoneId.of("Asia/Seoul"));
	}

}
