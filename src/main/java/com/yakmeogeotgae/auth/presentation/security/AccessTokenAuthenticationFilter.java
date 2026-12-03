package com.yakmeogeotgae.auth.presentation.security;

import com.yakmeogeotgae.auth.implement.AccessTokenVerifier;
import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * {@code Authorization: Bearer} 헤더의 액세스 토큰이 유효하면 그 회원의 ID를 인증 정보로 둔다. 응답은 쓰지 않는다. 토큰이 없거나 유효하지 않으면 인증 정보를
 * 두지 않고 다음으로 넘기고, 인증이 필요한 경로인지는 {@link SecurityConfig}가 판단한다. 그래서 공개 경로는 토큰이 없거나 잘못돼도 막히지 않는다.
 */
@Slf4j
@RequiredArgsConstructor
public class AccessTokenAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AccessTokenVerifier accessTokenVerifier;

    @Override
    protected void doFilterInternal(
        HttpServletRequest request,
        @NonNull HttpServletResponse response,
        @NonNull FilterChain filterChain
    ) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        if (header != null && header.startsWith(BEARER_PREFIX)) {
            authenticate(header.substring(BEARER_PREFIX.length()), request.getRequestURI());
        }

        filterChain.doFilter(request, response);
    }

    private void authenticate(String token, String path) {
        try {
            Long memberId = accessTokenVerifier.verify(token);

            SecurityContextHolder.getContext()
                .setAuthentication(UsernamePasswordAuthenticationToken.authenticated(memberId, null, List.of()));
        } catch (CustomException e) {
            // 토큰은 남기지 않는다. 경로만 남긴다.
            log.info("[AccessTokenAuthenticationFilter] 액세스 토큰 거절 - path={}", path);
        }
    }

}
