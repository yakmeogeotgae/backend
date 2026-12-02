package com.yakmeogeotgae.shared.web;

import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.response.ApiResponse;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@ControllerSliceTest(ApiResponseTest.SampleController.class)
@Import(ApiResponseTest.SampleController.class)
class ApiResponseTest {

    private final MockMvcTester mvcTester;

    ApiResponseTest(MockMvcTester mvcTester) {
        this.mvcTester = mvcTester;
    }

    @Covers("10:AC-1")
    @Test
    void 성공하면_결과의_값이_틀에_담겨_응답된다() {
        mvcTester.get().uri("/v1/samples/value").assertThat().hasStatus(HttpStatus.OK).bodyJson().isEqualTo("""
            {"result": "SUCCESS", "data": {"name": "콩이"}, "error": null}
            """, JsonCompareMode.STRICT);
    }

    @Covers("10:AC-1")
    @Test
    void 결과의_값이_없이_성공하면_data는_null이다() {
        mvcTester.get().uri("/v1/samples/empty").assertThat().hasStatus(HttpStatus.OK).bodyJson().isEqualTo("""
            {"result": "SUCCESS", "data": null, "error": null}
            """, JsonCompareMode.STRICT);
    }

    @Covers("10:AC-2")
    @Test
    void 공통_예외를_던지면_오류_코드의_상태와_틀로_응답된다() {
        mvcTester.get().uri("/v1/samples/conflict").assertThat().hasStatus(HttpStatus.CONFLICT).bodyJson().isEqualTo("""
            {
              "result": "ERROR",
              "data": null,
              "error": {
                "status": 409,
                "code": "DEFAULT_CONFLICT",
                "message": "요청이 현재 상태와 충돌합니다.",
                "data": null
              }
            }
            """, JsonCompareMode.STRICT);
    }

    @Covers("10:AC-4")
    @Test
    void 필드와_사유를_담은_검증_실패를_던지면_그_목록이_응답된다() {
        mvcTester.get()
            .uri("/v1/samples/invalid-field")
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
                    "data": [{"field": "name", "reason": "이름은 필수입니다."}]
                  }
                }
                """, JsonCompareMode.STRICT);
    }

    @RestController
    static class SampleController {

        @GetMapping("/samples/value")
        ApiResponse<Sample> value() {
            return ApiResponse.success(new Sample("콩이"));
        }

        @GetMapping("/samples/empty")
        ApiResponse<Void> empty() {
            return ApiResponse.success();
        }

        @GetMapping("/samples/conflict")
        ApiResponse<Void> conflict() {
            throw new CustomException(ErrorCode.DEFAULT_CONFLICT);
        }

        @GetMapping("/samples/invalid-field")
        ApiResponse<Void> invalidField() {
            throw CustomException.validation("name", "이름은 필수입니다.");
        }

    }

    record Sample(String name) {
    }

}
