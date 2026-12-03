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

/**
 * 인증이 필요한 경로에 인증 없이 온 요청을 401로 거절한다. 응답은 전역 예외 처리기가 쓰므로 다른 오류와 같은 모양이고, 401을 쓰는 곳은 여기 하나다.
 */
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
