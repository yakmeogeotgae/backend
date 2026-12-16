package com.yakmeogeotgae.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.AsyncTasks;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@IntegrationTest
@RequiredArgsConstructor
class AsyncConfigTest {

    private final ThreadPoolTaskExecutor notificationExecutor;
    private final ThreadPoolTaskExecutor applicationTaskExecutor;
    private final AsyncConfigurer asyncConfigurer;
    private final AsyncTasks asyncTasks;

    @Covers("202:AC-1")
    @Test
    void 작업_10개가_실행_중이고_99개가_기다리면_새_작업은_대기열에_들어가고_앞의_작업이_끝난_뒤_실행된다() throws Exception {
        var release = new CountDownLatch(1);
        var running = new CountDownLatch(10);
        for (int i = 0; i < 10; i++) {
            notificationExecutor.submit(() -> {
                running.countDown();
                return release.await(10, TimeUnit.SECONDS);
            });
        }
        running.await(10, TimeUnit.SECONDS);
        for (int i = 0; i < 99; i++) {
            notificationExecutor.submit(() -> release.await(10, TimeUnit.SECONDS));
        }
        var executed = new AtomicBoolean();

        notificationExecutor.execute(() -> executed.set(true));

        var waiting = notificationExecutor.getQueueSize();
        var executedBeforeRelease = executed.get();
        release.countDown();
        asyncTasks.awaitAll();
        assertThat(waiting).isEqualTo(100);
        assertThat(executedBeforeRelease).isFalse();
        assertThat(executed).isTrue();
    }

    @Covers("202:AC-11")
    @Test
    void 실행기를_정하지_않은_작업은_공용_실행기가_맡는다() {
        assertThat(asyncConfigurer.getAsyncExecutor()).isSameAs(applicationTaskExecutor);
    }

    @Covers("202:AC-12")
    @Test
    void 공용_실행기의_작업_10개가_실행_중이고_1000개가_기다리면_새_작업은_맡긴_스레드가_실행한다() throws Exception {
        var release = new CountDownLatch(1);
        var running = new CountDownLatch(10);
        for (int i = 0; i < 10; i++) {
            applicationTaskExecutor.submit(() -> {
                running.countDown();
                return release.await(10, TimeUnit.SECONDS);
            });
        }
        running.await(10, TimeUnit.SECONDS);
        for (int i = 0; i < 1000; i++) {
            applicationTaskExecutor.submit(() -> release.await(10, TimeUnit.SECONDS));
        }
        var executedBy = new AtomicReference<Thread>();

        applicationTaskExecutor.execute(() -> executedBy.set(Thread.currentThread()));

        var executedByBeforeRelease = executedBy.get();
        release.countDown();
        asyncTasks.awaitAll();
        assertThat(executedByBeforeRelease).isSameAs(Thread.currentThread());
    }

}
