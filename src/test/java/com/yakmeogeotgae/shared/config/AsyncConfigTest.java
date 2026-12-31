package com.yakmeogeotgae.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@IntegrationTest
@RequiredArgsConstructor
class AsyncConfigTest {

    private final ThreadPoolTaskExecutor applicationTaskExecutor;
    private final AsyncConfigurer asyncConfigurer;

    @Covers("202:AC-11")
    @Test
    void 실행기를_정하지_않은_작업은_공용_실행기가_맡는다() {
        assertThat(asyncConfigurer.getAsyncExecutor()).isSameAs(applicationTaskExecutor);
    }

}
