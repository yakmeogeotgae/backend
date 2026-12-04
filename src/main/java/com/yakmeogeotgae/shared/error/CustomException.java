package com.yakmeogeotgae.shared.error;

import java.util.List;
import lombok.Getter;
import org.jspecify.annotations.Nullable;

@Getter
public class CustomException extends RuntimeException {

    private final ErrorCode errorCode;
    private final List<FieldViolation> errors;
    /** 오류 응답의 {@code error.data}에 담는 부가 정보. 없으면 null이다. */
    private final @Nullable Object data;

    public CustomException(ErrorCode errorCode) {
        super(errorCode.getMessage());
        this.errorCode = errorCode;
        this.errors = List.of();
        this.data = null;
    }

    public CustomException(ErrorCode errorCode, Throwable cause) {
        super(errorCode.getMessage(), cause);
        this.errorCode = errorCode;
        this.errors = List.of();
        this.data = null;
    }

    private CustomException(ErrorCode errorCode, List<FieldViolation> errors) {
        super(errors.getFirst().reason());
        this.errorCode = errorCode;
        this.errors = errors;
        this.data = errors;
    }

    private CustomException(ErrorCode errorCode, String message, Object data) {
        super(message);
        this.errorCode = errorCode;
        this.errors = List.of();
        this.data = data;
    }

    public static CustomException validation(String field, String reason) {
        return new CustomException(
            ErrorCode.DEFAULT_VALIDATION_FAILED,
            List.of(new FieldViolation(field, reason))
        );
    }

    public static CustomException withData(ErrorCode errorCode, Object data) {
        return new CustomException(errorCode, errorCode.getMessage(), data);
    }

}
