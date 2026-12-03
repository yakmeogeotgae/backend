package com.yakmeogeotgae.shared.web;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.response.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.slf4j.LoggerFactory;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@ExtendWith(OutputCaptureExtension.class)
@ControllerSliceTest(GlobalExceptionHandlerLogTest.SampleController.class)
@Import(GlobalExceptionHandlerLogTest.SampleController.class)
class GlobalExceptionHandlerLogTest {

    private static final String SENT_VALUE = "010-1234-5678";

    private final MockMvcTester mvcTester;
    private final Logger handlerLogger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private final ListAppender<ILoggingEvent> handlerLogs = new ListAppender<>();

    GlobalExceptionHandlerLogTest(MockMvcTester mvcTester) {
        this.mvcTester = mvcTester;
    }

    @BeforeEach
    void captureHandlerLogs() {
        handlerLogs.start();
        handlerLogger.addAppender(handlerLogs);
    }

    @AfterEach
    void releaseHandlerLogs() {
        handlerLogger.detachAppender(handlerLogs);
    }

    @Covers("10:AC-10")
    @ParameterizedTest
    @CsvSource({"DEFAULT_CONFLICT, INFO", "DEFAULT_FORBIDDEN, WARN", "DEFAULT_INTERNAL_ERROR, ERROR"})
    void 공통_예외는_오류_코드의_로그_수준으로_한_번_남는다(ErrorCode errorCode, String level) {
        mvcTester.get().uri("/v1/samples/errors/{code}", errorCode).exchange();

        assertThat(handlerLogs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.toLevel(level));
            assertThat(event.getFormattedMessage()).contains(errorCode.name());
        });
    }

    @Covers("10:AC-10")
    @Test
    void 처리하지_못한_예외는_원인과_함께_오류_수준으로_한_번_남는다() {
        mvcTester.get().uri("/v1/samples/crash").exchange();

        assertThat(handlerLogs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getThrowableProxy().getMessage()).isEqualTo("원인");
        });
    }

    @Covers("10:AC-10")
    @Test
    void 표준_예외의_서버_오류는_원인과_함께_오류_수준으로_한_번_남는다() {
        mvcTester.get().uri("/v1/samples/status/{status}?memo={memo}", 503, "원인").exchange();

        assertThat(handlerLogs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.ERROR);
            assertThat(event.getThrowableProxy().getMessage()).contains("원인");
        });
    }

    @Covers({"10:AC-10", "10:AC-11"})
    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        본문 검증 실패          | POST | /v1/samples                               | {"name": "010-1234-5678", "count": 1} | DEFAULT_VALIDATION_FAILED
        본문과 파라미터 검증    | POST | /v1/samples/with-parameter-rule?size=1    | {"name": "010-1234-5678", "count": 1} | DEFAULT_VALIDATION_FAILED
        깨진 JSON               | POST | /v1/samples                               | {"name": 010-1234-5678}               | DEFAULT_MALFORMED_REQUEST
        enum 필드의 상수가 아님 | POST | /v1/samples                               | {"kind": "010-1234-5678"}           | DEFAULT_VALIDATION_FAILED
        본문의 타입 불일치      | POST | /v1/samples                               | {"count": "010-1234-5678"}            | DEFAULT_MALFORMED_REQUEST
        파라미터 타입 불일치    | GET  | /v1/samples?size=010-1234-5678            | ''                                    | DEFAULT_MALFORMED_REQUEST
        파라미터 검증 실패      | GET  | /v1/samples?size=-1&memo=010-1234-5678    | ''                                    | DEFAULT_MALFORMED_REQUEST
        지원하지 않는 요청 방식 | PUT  | /v1/samples?memo=010-1234-5678            | ''                                    | DEFAULT_METHOD_NOT_ALLOWED
        없는 자원               | GET  | /v1/samples/status/404?memo=010-1234-5678 | ''                                    | DEFAULT_NOT_FOUND
        지원하지 않는 본문 형식 | GET  | /v1/samples/status/415?memo=010-1234-5678 | ''                                    | DEFAULT_UNSUPPORTED_MEDIA_TYPE
        그 밖의 4xx             | GET  | /v1/samples/status/406?memo=010-1234-5678 | ''                                    | DEFAULT_MALFORMED_REQUEST
        """)
    void 요청을_거절한_로그는_한_번_남고_보낸_값이_없다(
        String description,
        String method,
        String uri,
        String body,
        String code,
        CapturedOutput output
    ) {
        mvcTester.method(HttpMethod.valueOf(method))
            .uri(uri)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();

        assertThat(handlerLogs.list).singleElement().satisfies(event -> {
            assertThat(event.getLevel()).isEqualTo(Level.INFO);
            assertThat(event.getFormattedMessage()).contains(code);
        });
        assertThat(output.getAll()).doesNotContain(SENT_VALUE);
    }

    @RestController
    static class SampleController {

        @PostMapping("/samples")
        ApiResponse<Void> create(@Valid @RequestBody SampleRequest request) {
            return ApiResponse.success();
        }

        @PostMapping("/samples/with-parameter-rule")
        ApiResponse<Void> createWithParameterRule(
            @RequestParam @Positive int size,
            @Valid @RequestBody SampleRequest request
        ) {
            return ApiResponse.success();
        }

        @GetMapping("/samples")
        ApiResponse<Void> search(@RequestParam @Positive int size) {
            return ApiResponse.success();
        }

        @GetMapping("/samples/errors/{code}")
        ApiResponse<Void> error(@PathVariable ErrorCode code) {
            throw new CustomException(code);
        }

        /** 예외의 메시지에 보낸 값을 담아, 예외를 로그에 남기면 드러나게 한다. */
        @GetMapping("/samples/status/{status}")
        ApiResponse<Void> status(@PathVariable int status, @RequestParam String memo) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(status), memo);
        }

        @GetMapping("/samples/crash")
        ApiResponse<Void> crash() {
            throw new IllegalStateException("원인");
        }

    }

    enum SampleKind {
        FIRST
    }

    record SampleRequest(
        @Size(max = 3, message = "이름은 3자 이하여야 합니다.")
        String name,

        int count,

        SampleKind kind
    ) {
    }

}
