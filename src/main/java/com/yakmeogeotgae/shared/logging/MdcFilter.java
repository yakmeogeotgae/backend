package com.yakmeogeotgae.shared.logging;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.jspecify.annotations.NonNull;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** 인증을 거절한 로그에도 추적 id가 보이도록 가장 먼저 실행한다. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class MdcFilter extends OncePerRequestFilter {

    /** {@code application.yml}의 로그 형식이 같은 이름으로 읽는다. */
    private static final String TRACE_ID = "traceId";

    @Override
    protected void doFilterInternal(
        @NonNull HttpServletRequest request,
        @NonNull HttpServletResponse response,
        @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        MDC.put(TRACE_ID, generateTraceId());
        try {
            filterChain.doFilter(request, response);
        } finally {
            // 요청을 처리하며 넣은 다른 값도 남지 않게 모두 비운다.
            MDC.clear();
        }
    }

    /** 로그 한 줄이 길어지지 않게 UUID의 앞 16자만 쓴다. */
    private static String generateTraceId() {
        String traceId = UUID.randomUUID()
            .toString()
            .replace("-", "")
            .substring(0, 16);

        return traceId;
    }

}
