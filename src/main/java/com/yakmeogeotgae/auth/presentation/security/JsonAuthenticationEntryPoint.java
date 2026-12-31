package com.yakmeogeotgae.auth.presentation.security;

import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.NonNull;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.web.servlet.HandlerExceptionResolver;

/** 응답은 전역 예외 처리기가 쓰게 해 다른 오류와 모양을 같게 한다. */
@RequiredArgsConstructor
class JsonAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final HandlerExceptionResolver handlerExceptionResolver;

    @Override
    public void commence(
        @NonNull HttpServletRequest request,
        @NonNull HttpServletResponse response,
        @NonNull AuthenticationException authException
    ) {
        handlerExceptionResolver.resolveException(
            request,
            response,
            null,
            new CustomException(ErrorCode.DEFAULT_UNAUTHENTICATED)
        );
    }

}
