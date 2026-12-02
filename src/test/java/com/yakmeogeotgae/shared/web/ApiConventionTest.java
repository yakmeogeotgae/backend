package com.yakmeogeotgae.shared.web;

import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.response.ApiResponse;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** ADR-0005의 공통 약속을 지키는 설정. */
@ControllerSliceTest(ApiConventionTest.SampleController.class)
@Import(ApiConventionTest.SampleController.class)
class ApiConventionTest {

    private final MockMvcTester mvcTester;

    ApiConventionTest(MockMvcTester mvcTester) {
        this.mvcTester = mvcTester;
    }

    @Covers("10:AC-12")
    @Test
    void 컨트롤러의_경로는_v1을_붙여야_열린다() {
        mvcTester.get().uri("/v1/samples").assertThat().hasStatus(HttpStatus.OK);
        mvcTester.get().uri("/samples").assertThat().hasStatus(HttpStatus.NOT_FOUND);
    }

    @Covers("10:AC-13")
    @Test
    void 응답의_값이_없는_필드는_내보내지_않는다() {
        mvcTester.get().uri("/v1/samples").assertThat().bodyJson().isEqualTo("""
            {
              "result": "SUCCESS",
              "data": {"name": "콩이", "children": [{"name": "보리"}]},
              "error": null
            }
            """, JsonCompareMode.STRICT);
    }

    @Covers("10:AC-13")
    @Test
    void 오류의_부가_정보에서도_값이_없는_필드는_내보내지_않는다() {
        mvcTester.get().uri("/v1/samples/no-reason").assertThat().bodyJson().isEqualTo("""
            {
              "result": "ERROR",
              "data": null,
              "error": {
                "status": 400,
                "code": "DEFAULT_VALIDATION_FAILED",
                "message": "요청 값이 올바르지 않습니다.",
                "data": [{"field": "name"}]
              }
            }
            """, JsonCompareMode.STRICT);
    }

    @Covers("10:AC-13")
    @Test
    void 응답의_Map에서도_값이_없는_항목은_내보내지_않는다() {
        mvcTester.get().uri("/v1/samples/map").assertThat().bodyJson().isEqualTo("""
            {"result": "SUCCESS", "data": {"name": "콩이"}, "error": null}
            """, JsonCompareMode.STRICT);
    }

    @Covers("10:AC-13")
    @Test
    void 오류의_부가_정보에_담은_Map에서도_값이_없는_항목은_내보내지_않는다() {
        mvcTester.get().uri("/v1/samples/error-map").assertThat().bodyJson().isEqualTo("""
            {
              "result": "ERROR",
              "data": null,
              "error": {
                "status": 409,
                "code": "DEFAULT_CONFLICT",
                "message": "요청이 현재 상태와 충돌합니다.",
                "data": {"name": "콩이"}
              }
            }
            """, JsonCompareMode.STRICT);
    }

    @Covers("10:AC-14")
    @ParameterizedTest
    @CsvSource({
        "2026-11-21T08:00:00.999999999, 2026-11-21T08:00:00",
        "2026-11-21T08:00:00, 2026-11-21T08:00:00",
        "2026-11-21T00:00, 2026-11-21T00:00:00"})
    void 응답의_시각은_초까지만_내보낸다(String time, String expected) {
        mvcTester.get()
            .uri("/v1/samples/time?at={at}", time)
            .assertThat()
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .extractingPath("$.data.at")
            .isEqualTo(expected);
    }

    @Covers("10:AC-15")
    @Test
    void 오프셋이_없는_본문의_시각은_적힌_그대로_받는다() {
        mvcTester.post()
            .uri("/v1/samples/time")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"at": "2026-11-21T08:30:15"}
                """)
            .assertThat()
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .extractingPath("$.data.at")
            .isEqualTo("2026-11-21T08:30:15");
    }

    @Covers("10:AC-16")
    @ParameterizedTest
    @ValueSource(strings = {"2026-11-21T08:00:00Z", "2026-11-21T08:00:00+09:00", "2026-11-21T08:00:00+00:00"})
    void 오프셋이_붙은_본문의_시각은_거절된다(String time) {
        mvcTester.post()
            .uri("/v1/samples/time")
            .contentType(MediaType.APPLICATION_JSON)
            .content("""
                {"at": "%s"}
                """.formatted(time))
            .assertThat()
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .extractingPath("$.error.code")
            .isEqualTo("DEFAULT_MALFORMED_REQUEST");
    }

    @RestController
    static class SampleController {

        @GetMapping("/samples")
        ApiResponse<Sample> find() {
            return ApiResponse.success(new Sample("콩이", null, List.of(new Sample("보리", null, null))));
        }

        @GetMapping("/samples/map")
        ApiResponse<Map<String, String>> findMap() {
            return ApiResponse.success(mapWithNull());
        }

        @GetMapping("/samples/error-map")
        ApiResponse<Void> errorMap() {
            return ApiResponse.error(ErrorCode.DEFAULT_CONFLICT, mapWithNull());
        }

        private static Map<String, String> mapWithNull() {
            Map<String, String> sample = new HashMap<>();
            sample.put("name", "콩이");
            sample.put("memo", null);

            return sample;
        }

        @GetMapping("/samples/no-reason")
        ApiResponse<Void> noReason() {
            throw CustomException.validation("name", null);
        }

        @GetMapping("/samples/time")
        ApiResponse<SampleTime> findTime(@RequestParam LocalDateTime at) {
            return ApiResponse.success(new SampleTime(at));
        }

        @PostMapping("/samples/time")
        ApiResponse<SampleTime> createTime(@RequestBody SampleTime request) {
            return ApiResponse.success(request);
        }

    }

    record Sample(
        String name,
        String memo,
        List<Sample> children
    ) {
    }

    record SampleTime(LocalDateTime at) {
    }

}
