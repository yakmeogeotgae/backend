package com.yakmeogeotgae.shared;

import com.yakmeogeotgae.shared.response.ApiResponse;
import tools.jackson.databind.ObjectMapper;

/** 응답 본문의 {@code data}를 응답 DTO로 읽는다. 다음 단계에 쓸 값을 꺼낼 때 쓴다. */
public final class ResponseData {

    private ResponseData() {
    }

    public static <T> T dataOf(ObjectMapper objectMapper, String body, Class<T> dataType) {
        ApiResponse<T> response = objectMapper.readValue(
            body,
            objectMapper.getTypeFactory().constructParametricType(ApiResponse.class, dataType)
        );

        return response.data();
    }

}
