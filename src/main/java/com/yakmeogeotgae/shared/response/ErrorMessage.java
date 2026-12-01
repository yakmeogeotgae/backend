package com.yakmeogeotgae.shared.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.yakmeogeotgae.shared.error.ErrorCode;

/**
 * 오류 응답의 {@code error}. {@code data}에는 입력 검증 실패의 필드별 사유 목록 같은 부가 정보가 담기고, 없으면 null이다.
 */
// content의 기본값은 ALWAYS라, 두면 data에 담은 Map의 null 항목이 나간다.
@JsonInclude(value = JsonInclude.Include.ALWAYS, content = JsonInclude.Include.USE_DEFAULTS)
public record ErrorMessage(
    int status,
    String code,
    String message,
    Object data
) {

    public ErrorMessage(ErrorCode errorCode) {
        this(errorCode, null);
    }

    public ErrorMessage(ErrorCode errorCode, Object data) {
        this(errorCode.getStatus().value(), errorCode.name(), errorCode.getMessage(), data);
    }

}
