package com.yakmeogeotgae.shared.error;

import java.lang.reflect.Method;
import java.util.Arrays;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.event.Level;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.stereotype.Component;

/** 비동기 작업의 예외는 요청으로 돌아가지 않아, 여기서 남기는 로그가 실패를 아는 유일한 방법이다. */
@Slf4j
@Component
public class AsyncExceptionHandler implements AsyncUncaughtExceptionHandler {

    @Override
    public void handleUncaughtException(@NonNull Throwable ex, @NonNull Method method, @Nullable Object... params) {
        String task = method.getDeclaringClass().getSimpleName() + "." + method.getName();
        String args = Arrays.toString(params);

        if (ex instanceof CustomException customException) {
            ErrorCode errorCode = customException.getErrorCode();
            log.atLevel(Level.valueOf(errorCode.getLogLevel().name()))
                .setCause(ex)
                .log(
                    "[AsyncExceptionHandler] 비동기 작업 실패 - task={}, code={}, args={}",
                    task,
                    errorCode.name(),
                    args
                );
            return;
        }

        log.error("[AsyncExceptionHandler] 비동기 작업 실패 - task={}, args={}", task, args, ex);
    }

}
