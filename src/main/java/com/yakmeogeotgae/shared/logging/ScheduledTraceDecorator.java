package com.yakmeogeotgae.shared.logging;

import org.jspecify.annotations.NonNull;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;

/** 스케줄 작업은 요청 없이 시작해 넘겨받을 추적 id가 없어, 실행마다 새로 만든다. */
public class ScheduledTraceDecorator implements TaskDecorator {

    @Override
    public @NonNull Runnable decorate(@NonNull Runnable task) {
        // 주기로 도는 작업은 처음 한 번만 여기를 지나, 추적 id는 실행할 때마다 만든다.
        return () -> {
            // application.yml과 logback 설정 파일의 로그 형식이 같은 이름으로 읽는다.
            MDC.put("traceId", TraceId.generate());
            try {
                task.run();
            } finally {
                // 작업이 넣은 다른 값도 다음 실행에 남지 않게 모두 비운다.
                MDC.clear();
            }
        };
    }

}
