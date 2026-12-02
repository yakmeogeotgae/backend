package com.yakmeogeotgae.shared.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** 현재 시각을 읽는 시계. 시간대는 앱이 시작할 때 {@code Asia/Seoul}로 맞춘다. */
@Configuration
class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemDefaultZone();
    }

}
