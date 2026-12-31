package com.yakmeogeotgae.shared.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.logging.MdcTaskDecorator;
import java.time.Instant;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.task.TaskSchedulingAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;

/** 테스트의 공용 컨텍스트는 스케줄 작업을 꺼 두어, 설정이 스케줄러에 하는 일을 그 컨텍스트 없이 확인한다. */
class SchedulingConfigTest {

    private final BlockingQueue<Optional<String>> traceIdsLeftAfterRun = new LinkedBlockingQueue<>();
    private final ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler() {

        @Override
        protected void afterExecute(@NonNull Runnable task, @Nullable Throwable ex) {
            traceIdsLeftAfterRun.add(Optional.ofNullable(MDC.get("traceId")));
        }

    };

    @BeforeEach
    void setUp() {
        new SchedulingConfig().scheduledTraceCustomizer().customize(scheduler);
        scheduler.initialize();
    }

    @AfterEach
    void cleanUp() {
        scheduler.shutdown();
    }

    @Test
    void 스케줄_작업은_실행마다_다른_추적_id를_가지고_끝나면_남지_않는다() throws Exception {
        String first = traceIdSeenByTask();
        Optional<String> leftAfterFirst = traceIdsLeftAfterRun.poll(10, TimeUnit.SECONDS);
        String second = traceIdSeenByTask();

        assertThat(first).isNotNull();
        assertThat(second).isNotNull().isNotEqualTo(first);
        assertThat(leftAfterFirst).isEmpty();
    }

    @Test
    void 스케줄_작업이_실패하면_실패를_처리하는_곳에서_그_실행의_추적_id가_보인다() throws Exception {
        var seenByTask = new AtomicReference<String>();
        var seenByErrorHandler = new AtomicReference<String>();
        scheduler.setErrorHandler(failure -> seenByErrorHandler.set(MDC.get("traceId")));

        scheduler.schedule(() -> {
            seenByTask.set(MDC.get("traceId"));
            throw new IllegalStateException("스케줄 작업의 실패");
        }, Instant.now()).get(10, TimeUnit.SECONDS);

        assertThat(seenByErrorHandler.get()).isNotNull().isEqualTo(seenByTask.get());
    }

    @Test
    void 스프링이_만든_스케줄러의_작업에_추적_id가_보인다() {
        // 운영처럼 TaskDecorator 빈이 있어야, 설정이 그 빈보다 뒤에 적용되는지 확인된다.
        new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(TaskSchedulingAutoConfiguration.class))
            .withUserConfiguration(SchedulingConfig.class, MdcTaskDecorator.class, ScheduledTask.class)
            .run(context -> {
                Optional<String> traceId = context.getBean(ScheduledTask.class).traceIds.poll(10, TimeUnit.SECONDS);

                assertThat(traceId).isPresent();
            });
    }

    private String traceIdSeenByTask() throws Exception {
        var seen = new AtomicReference<String>();
        scheduler.schedule(() -> seen.set(MDC.get("traceId")), Instant.now()).get(10, TimeUnit.SECONDS);

        return seen.get();
    }

    static class ScheduledTask {

        final BlockingQueue<Optional<String>> traceIds = new LinkedBlockingQueue<>();

        @Scheduled(fixedDelay = 1, timeUnit = TimeUnit.HOURS)
        void run() {
            traceIds.add(Optional.ofNullable(MDC.get("traceId")));
        }

    }

}
