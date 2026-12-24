package com.yakmeogeotgae.shared.config;

import com.yakmeogeotgae.shared.error.AsyncExceptionHandler;
import java.util.concurrent.Executor;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor.CallerRunsPolicy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.boot.autoconfigure.task.TaskExecutionAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

@Slf4j
@Configuration
@EnableAsync
@RequiredArgsConstructor
class AsyncConfig implements AsyncConfigurer {

    private final TaskDecorator mdcTaskDecorator;
    private final AsyncExceptionHandler asyncExceptionHandler;

    /** 실행기를 정하지 않은 비동기 작업이 쓴다. 어떤 작업이 올지 몰라, 가득 차도 버리지 않고 맡긴 스레드가 실행한다. */
    @Bean(name = TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME)
    ThreadPoolTaskExecutor applicationTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("async-");
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(1000);
        executor.setWaitForTasksToCompleteOnShutdown(true); // 서버를 끌 때 실행 중이거나 대기 중인 작업을 버리지 않고 마저 실행한다
        executor.setAwaitTerminationSeconds(10); // 그 작업을 최대 10초까지 기다린다. 넘으면 기다리지 않고 종료를 이어 간다
        executor.setTaskDecorator(mdcTaskDecorator);
        executor.setRejectedExecutionHandler(new CallerRunsPolicy());

        return executor;
    }

    /** 가득 차면 버린다. 맡긴 스레드가 실행하면 기록의 요청이 DB 연결을 잡은 채 FCM의 응답을 기다린다. */
    @Bean
    ThreadPoolTaskExecutor notificationExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("notification-");
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(100);
        executor.setWaitForTasksToCompleteOnShutdown(true); // 서버를 끌 때 실행 중이거나 대기 중인 작업을 버리지 않고 마저 실행한다
        executor.setAwaitTerminationSeconds(10); // 그 작업을 최대 10초까지 기다린다. 넘으면 기다리지 않고 종료를 이어 간다
        executor.setTaskDecorator(mdcTaskDecorator);
        executor.setRejectedExecutionHandler(AsyncConfig::discard);

        return executor;
    }

    /** 가득 차면 버린다. 맡긴 스레드가 실행하면 하나뿐인 스케줄러의 스레드가 FCM의 응답을 기다려, 다음 분의 확인과 다른 스케줄 작업이 밀린다. */
    @Bean
    ThreadPoolTaskExecutor doseReminderExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix("dose-reminder-");
        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(1000);
        executor.setWaitForTasksToCompleteOnShutdown(true); // 서버를 끌 때 실행 중이거나 대기 중인 작업을 버리지 않고 마저 실행한다
        executor.setAwaitTerminationSeconds(10); // 그 작업을 최대 10초까지 기다린다. 넘으면 기다리지 않고 종료를 이어 간다
        executor.setTaskDecorator(mdcTaskDecorator);
        executor.setRejectedExecutionHandler(AsyncConfig::discard);

        return executor;
    }

    @Override
    public Executor getAsyncExecutor() {
        return applicationTaskExecutor();
    }

    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return asyncExceptionHandler;
    }

    private static void discard(Runnable task, ThreadPoolExecutor executor) {
        log.warn(
            "[AsyncConfig] 알림 작업 버림 - active={}, queued={}, shutdown={}",
            executor.getActiveCount(),
            executor.getQueue().size(),
            executor.isShutdown()
        );
    }

}
