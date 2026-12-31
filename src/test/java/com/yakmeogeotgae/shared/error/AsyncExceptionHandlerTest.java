package com.yakmeogeotgae.shared.error;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.yakmeogeotgae.shared.Covers;
import java.lang.reflect.Method;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.LoggerFactory;

class AsyncExceptionHandlerTest {

    private final AsyncExceptionHandler handler = new AsyncExceptionHandler();
    private final Logger handlerLogger = (Logger) LoggerFactory.getLogger(AsyncExceptionHandler.class);
    private final ListAppender<ILoggingEvent> handlerLogs = new ListAppender<>();

    @BeforeEach
    void captureHandlerLogs() {
        handlerLogs.start();
        handlerLogger.addAppender(handlerLogs);
    }

    @AfterEach
    void releaseHandlerLogs() {
        handlerLogger.detachAppender(handlerLogs);
    }

    @Covers("202:AC-4")
    @ParameterizedTest
    @CsvSource({"DEFAULT_NOT_FOUND, INFO", "DEFAULT_FORBIDDEN, WARN", "DEFAULT_INTERNAL_ERROR, ERROR"})
    void 작업이_공통_예외로_실패하면_작업과_오류_코드와_인자와_예외가_오류_코드의_로그_수준으로_한_번_남는다(
        ErrorCode errorCode,
        String level
    ) throws Exception {
        handler.handleUncaughtException(new CustomException(errorCode), sampleTask(), 7L, "콩이");

        assertThat(handlerLogs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.toLevel(level));
            assertThat(event.getFormattedMessage()).contains("SampleTasks.send", "code=" + errorCode.name(), "[7, 콩이]");
            assertThat(event.getThrowableProxy().getMessage()).isEqualTo(errorCode.getMessage());
        });
    }

    @Covers("202:AC-5")
    @Test
    void 작업이_그_밖의_예외로_실패하면_작업과_인자와_예외가_오류_수준으로_한_번_남는다() throws Exception {
        handler.handleUncaughtException(new IllegalStateException("원인"), sampleTask(), 7L, "콩이");

        assertThat(handlerLogs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getFormattedMessage()).contains("SampleTasks.send", "[7, 콩이]");
            assertThat(event.getThrowableProxy().getMessage()).isEqualTo("원인");
        });
    }

    private static Method sampleTask() throws NoSuchMethodException {
        return SampleTasks.class.getDeclaredMethod("send", Long.class, String.class);
    }

    static class SampleTasks {

        void send(Long id, String name) {
        }

    }

}
