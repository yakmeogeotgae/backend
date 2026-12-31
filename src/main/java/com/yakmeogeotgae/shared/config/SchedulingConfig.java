package com.yakmeogeotgae.shared.config;

import com.yakmeogeotgae.shared.logging.ScheduledTraceDecorator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.task.ThreadPoolTaskSchedulerCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "scheduling.enabled", matchIfMissing = true)
class SchedulingConfig {

    /**
     * Spring Boot가 스케줄러에 넣은 TaskDecorator 빈을 스케줄 작업의 것으로 바꾼다. 빈으로 등록하면 비동기 실행기가 고를 TaskDecorator가
     * 둘이 되어, 여기서 만든다.
     */
    @Bean
    ThreadPoolTaskSchedulerCustomizer scheduledTraceCustomizer() {
        return scheduler -> scheduler.setTaskDecorator(new ScheduledTraceDecorator());
    }

}
