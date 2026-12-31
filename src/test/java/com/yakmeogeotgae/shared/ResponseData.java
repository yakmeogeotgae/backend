package com.yakmeogeotgae.shared;

import com.yakmeogeotgae.shared.response.ApiResponse;
import tools.jackson.databind.ObjectMapper;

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
