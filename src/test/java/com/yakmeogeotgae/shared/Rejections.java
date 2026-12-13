package com.yakmeogeotgae.shared;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** 거절을 확인하는 도우미. */
public final class Rejections {

    private Rejections() {
    }

    public static void assertRejected(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call).satisfies(thrown -> assertRejected(thrown, errorCode));
    }

    public static void assertRejected(Throwable thrown, ErrorCode errorCode) {
        assertThat(thrown).isInstanceOfSatisfying(
            CustomException.class,
            e -> assertThat(e.getErrorCode()).isEqualTo(errorCode)
        );
    }

    /** 도메인 객체가 그 필드의 입력 검증 오류로 거절한다. */
    public static void assertRejectedField(ThrowingCallable call, String field) {
        assertThatThrownBy(call).isInstanceOfSatisfying(CustomException.class, e -> {
            assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
            assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly(field);
            assertThat(e.getErrors().getFirst().reason()).isNotBlank();
        });
    }

    /** 요청이 그 필드의 검증 오류로 거절되고, 응용 계층의 대역은 불리지 않는다. */
    public static void assertRejectedField(MvcTestResult result, String field, Object service) {
        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"))
            .hasPathSatisfying("$.error.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.error.data[0].field", v -> v.assertThat().isEqualTo(field))
            .hasPathSatisfying("$.error.data[0].reason", v -> v.assertThat().asString().isNotBlank());
        verifyNoInteractions(service);
    }

}
