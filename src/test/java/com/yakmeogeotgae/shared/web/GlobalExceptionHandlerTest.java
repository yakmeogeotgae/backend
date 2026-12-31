package com.yakmeogeotgae.shared.web;

import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.response.ApiResponse;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.context.annotation.Import;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@ControllerSliceTest(GlobalExceptionHandlerTest.SampleController.class)
@Import(GlobalExceptionHandlerTest.SampleController.class)
class GlobalExceptionHandlerTest {

    private final MockMvcTester mvcTester;

    GlobalExceptionHandlerTest(MockMvcTester mvcTester) {
        this.mvcTester = mvcTester;
    }

    @ParameterizedTest
    @CsvSource({"/api/v1/samples", "/api/v1/samples/with-parameter-rule?size=1"})
    void 요청_본문이_검증에_실패하면_실패한_필드마다_사유가_응답된다(String uri) {
        mvcTester.post()
            .uri(uri)
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"name": "", "count": 0}
                """)
            .assertThat()
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", code -> code.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"))
            .extractingPath("$.error.data")
            .asArray()
            .containsExactlyInAnyOrder(
                Map.of("field", "name", "reason", "이름은 필수입니다."),
                Map.of("field", "count", "reason", "개수는 1 이상이어야 합니다.")
            );
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        클래스 단위 제약                       | /api/v1/samples/range                            | {"from": 2, "to": 1}
        클래스 단위 제약과 파라미터 검증       | /api/v1/samples/range-with-parameter-rule?size=1 | {"from": 2, "to": 1}
        목록 원소의 제약                       | /api/v1/samples/names                            | [""]
        """)
    void 필드_오류가_아닌_본문_검증_실패도_검증_실패로_응답된다(String description, String uri, String body) {
        mvcTester.post()
            .uri(uri)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .assertThat()
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .isEqualTo("""
                {
                  "result": "ERROR",
                  "data": null,
                  "error": {
                    "status": 400,
                    "code": "DEFAULT_VALIDATION_FAILED",
                    "message": "요청 값이 올바르지 않습니다.",
                    "data": []
                  }
                }
                """, JsonCompareMode.STRICT);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        깨진 JSON          | POST | /api/v1/samples                  | {"name":
        파라미터 타입 불일치 | GET | /api/v1/samples?size=many       | ''
        필수 파라미터 누락 | GET  | /api/v1/samples                  | ''
        파라미터 검증 실패 | GET  | /api/v1/samples?size=0           | ''
        파라미터 객체의 검증 실패 | GET | /api/v1/samples/filtered?size=0 | ''
        """)
    void 요청의_형식이_틀리면_형식_오류로_거절된다(String description, String method, String uri, String body) {
        mvcTester.method(HttpMethod.valueOf(method))
            .uri(uri)
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .assertThat()
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .isEqualTo(errorBody(400, "DEFAULT_MALFORMED_REQUEST", "요청 형식이 올바르지 않습니다."), JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        404 | DEFAULT_NOT_FOUND              | 요청한 리소스를 찾을 수 없습니다.
        405 | DEFAULT_METHOD_NOT_ALLOWED     | 지원하지 않는 요청 방식입니다.
        415 | DEFAULT_UNSUPPORTED_MEDIA_TYPE | 지원하지 않는 요청 본문 형식입니다.
        406 | DEFAULT_MALFORMED_REQUEST      | 요청 형식이 올바르지 않습니다.
        503 | DEFAULT_INTERNAL_ERROR         | 서버 내부 오류가 발생했습니다.
        """)
    void 표준_예외는_상태를_유지하고_상태에_맞는_오류_코드로_응답된다(int status, String code, String message) {
        mvcTester.get()
            .uri("/api/v1/samples/status/{status}", status)
            .assertThat()
            .hasStatus(status)
            .bodyJson()
            .isEqualTo(errorBody(status, code, message), JsonCompareMode.STRICT);
    }

    @Test
    void 처리하지_못한_예외는_내부_정보_없이_서버_오류로_응답된다() {
        mvcTester.get()
            .uri("/api/v1/samples/crash")
            .assertThat()
            .hasStatus(HttpStatus.INTERNAL_SERVER_ERROR)
            .bodyJson()
            .isEqualTo(errorBody(500, "DEFAULT_INTERNAL_ERROR", "서버 내부 오류가 발생했습니다."), JsonCompareMode.STRICT);
    }

    @ParameterizedTest
    @EnumSource
    void DB를_기다리다_실패하면_내부_정보_없이_잠시_후_다시_시도하라고_응답된다(DatabaseFailure failure) {
        mvcTester.get()
            .uri("/api/v1/samples/database/{failure}", failure)
            .assertThat()
            .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
            .bodyJson()
            .isEqualTo(
                errorBody(503, "DEFAULT_TEMPORARILY_UNAVAILABLE", "지금은 요청을 처리할 수 없습니다. 잠시 후 다시 시도해 주세요."),
                JsonCompareMode.STRICT
            );
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', textBlock = """
        없는 상수     | {"name": "콩이", "kind": "UNKNOWN"}
        소문자        | {"name": "콩이", "kind": "first"}
        숫자          | {"name": "콩이", "kind": 0}
        빈 문자열     | {"name": "콩이", "kind": ""}
        """)
    void enum_필드에_상수가_아닌_값이_오면_그_필드와_사유로_검증_실패를_응답한다(String description, String body) {
        mvcTester.post()
            .uri("/api/v1/samples/kinds")
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .assertThat()
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .isEqualTo("""
                {
                  "result": "ERROR",
                  "data": null,
                  "error": {
                    "status": 400,
                    "code": "DEFAULT_VALIDATION_FAILED",
                    "message": "요청 값이 올바르지 않습니다.",
                    "data": [{"field": "kind", "reason": "허용하지 않는 값입니다."}]
                  }
                }
                """, JsonCompareMode.STRICT);
    }

    @Test
    void enum_필드와_다른_필드가_함께_틀리면_enum_필드_하나만_응답한다() {
        mvcTester.post()
            .uri("/api/v1/samples/kinds")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"name": "", "kind": "UNKNOWN"}
                """)
            .assertThat()
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .extractingPath("$.error.data")
            .asArray()
            .containsExactly(Map.of("field", "kind", "reason", "허용하지 않는 값입니다."));
    }

    private static String errorBody(int status, String code, String message) {
        return """
            {
              "result": "ERROR",
              "data": null,
              "error": {"status": %d, "code": "%s", "message": "%s", "data": null}
            }
            """.formatted(status, code, message);
    }

    @RestController
    @RequestMapping("/api/v1")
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

        @PostMapping("/samples/kinds")
        ApiResponse<Void> createKind(@Valid @RequestBody SampleKindRequest request) {
            return ApiResponse.success();
        }

        @PostMapping("/samples/range")
        ApiResponse<Void> createRange(@Valid @RequestBody SampleRange request) {
            return ApiResponse.success();
        }

        @PostMapping("/samples/range-with-parameter-rule")
        ApiResponse<Void> createRangeWithParameterRule(
            @RequestParam @Positive int size,
            @Valid @RequestBody SampleRange request
        ) {
            return ApiResponse.success();
        }

        @PostMapping("/samples/names")
        ApiResponse<Void> createNames(@RequestBody List<@NotBlank String> request) {
            return ApiResponse.success();
        }

        @GetMapping("/samples")
        ApiResponse<Void> search(@RequestParam @Positive int size) {
            return ApiResponse.success();
        }

        @GetMapping("/samples/filtered")
        ApiResponse<Void> filtered(@Valid @ModelAttribute SampleFilter filter) {
            return ApiResponse.success();
        }

        @GetMapping("/samples/status/{status}")
        ApiResponse<Void> status(@PathVariable int status) {
            throw new ResponseStatusException(HttpStatusCode.valueOf(status), "내부 사유");
        }

        @GetMapping("/samples/crash")
        ApiResponse<Void> crash() {
            throw new IllegalStateException("내부 예외의 메시지");
        }

        @GetMapping("/samples/database/{failure}")
        ApiResponse<Void> database(@PathVariable DatabaseFailure failure) {
            throw failure.exception();
        }

    }

    enum DatabaseFailure {

        LOCK_WAIT,
        QUERY_TIMEOUT,
        CONNECTION_WAIT_WITH_TRANSACTION,
        CONNECTION_WAIT_WITHOUT_TRANSACTION;

        RuntimeException exception() {
            return switch (this) {
                case LOCK_WAIT -> new CannotAcquireLockException("내부 예외의 메시지");
                case QUERY_TIMEOUT -> new QueryTimeoutException("내부 예외의 메시지");
                case CONNECTION_WAIT_WITH_TRANSACTION -> new CannotCreateTransactionException("내부 예외의 메시지");
                case CONNECTION_WAIT_WITHOUT_TRANSACTION -> new DataAccessResourceFailureException("내부 예외의 메시지");
            };
        }

    }

    record SampleFilter(
        @Positive
        int size
    ) {
    }

    enum SampleKind {
        FIRST,
        SECOND
    }

    record SampleKindRequest(
        @NotBlank(message = "이름은 필수입니다.")
        String name,

        @NotNull(message = "종류는 필수입니다.")
        SampleKind kind
    ) {
    }

    record SampleRequest(
        @NotBlank(message = "이름은 필수입니다.")
        String name,

        @Positive(message = "개수는 1 이상이어야 합니다.")
        int count
    ) {
    }

    @Target(ElementType.TYPE)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = OrderedValidator.class)
    @interface Ordered {

        String message() default "시작이 끝보다 늦습니다.";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};

    }

    public static class OrderedValidator implements ConstraintValidator<Ordered, SampleRange> {

        @Override
        public boolean isValid(SampleRange range, ConstraintValidatorContext context) {
            return range.from() <= range.to();
        }

    }

    @Ordered
    record SampleRange(
        int from,
        int to
    ) {
    }

}
