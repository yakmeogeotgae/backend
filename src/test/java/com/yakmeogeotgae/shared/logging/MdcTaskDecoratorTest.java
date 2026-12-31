package com.yakmeogeotgae.shared.logging;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

class MdcTaskDecoratorTest {

    private final MdcTaskDecorator decorator = new MdcTaskDecorator();
    private final ExecutorService worker = Executors.newSingleThreadExecutor();

    @AfterEach
    void cleanUp() {
        MDC.clear();
        worker.shutdownNow();
    }

    @Covers("202:AC-9")
    @Test
    void 맡긴_스레드의_추적_id가_작업을_실행하는_스레드에_보인다() throws Exception {
        MDC.put("traceId", "first");

        assertThat(traceIdSeenByTask()).isEqualTo("first");
    }

    @Covers("202:AC-10")
    @Test
    void 추적_id_없이_맡긴_작업에는_같은_스레드가_앞에서_실행한_작업의_추적_id가_보이지_않는다() throws Exception {
        MDC.put("traceId", "first");
        traceIdSeenByTask();
        MDC.clear();

        assertThat(traceIdSeenByTask()).isNull();
    }

    private String traceIdSeenByTask() throws Exception {
        var seen = new AtomicReference<String>();
        worker.submit(decorator.decorate(() -> seen.set(MDC.get("traceId")))).get(10, TimeUnit.SECONDS);

        return seen.get();
    }

}
