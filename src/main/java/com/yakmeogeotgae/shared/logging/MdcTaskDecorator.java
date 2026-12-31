package com.yakmeogeotgae.shared.logging;

import java.util.Map;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;
import org.springframework.stereotype.Component;

/** MDC는 스레드마다 따로 있어, 작업을 맡긴 스레드의 것을 작업을 실행하는 스레드로 넘긴다. */
@Component
public class MdcTaskDecorator implements TaskDecorator {

    @Override
    public @NonNull Runnable decorate(@NonNull Runnable task) {
        Map<String, String> submitted = MDC.getCopyOfContextMap();

        return () -> {
            Map<String, String> previous = MDC.getCopyOfContextMap();
            replaceMdc(submitted);
            try {
                task.run();
            } finally {
                replaceMdc(previous);
            }
        };
    }

    private static void replaceMdc(@Nullable Map<String, String> contextMap) {
        if (contextMap == null) {
            MDC.clear();
            return;
        }
        MDC.setContextMap(contextMap);
    }

}
