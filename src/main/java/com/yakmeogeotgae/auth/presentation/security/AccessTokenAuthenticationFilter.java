package com.yakmeogeotgae.auth.presentation.security;

import com.yakmeogeotgae.auth.dto.result.AccessTokenSubject;
import com.yakmeogeotgae.auth.implement.TokenVerifier;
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

/** 토큰이 없거나 유효하지 않아도 거절하지 않고 넘긴다. 거절은 {@link SecurityConfig}의 경로 규칙이 하므로, 공개 경로는 토큰이 잘못돼도 막히지 않는다. */
@Slf4j
@RequiredArgsConstructor
public class AccessTokenAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final TokenVerifier tokenVerifier;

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
            AccessTokenSubject subject = tokenVerifier.verifyAccessToken(token);
            UsernamePasswordAuthenticationToken authentication = UsernamePasswordAuthenticationToken
                .authenticated(subject.memberId(), null, List.of());
            authentication.setDetails(subject.refreshTokenId());

            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (CustomException e) {
            log.info("[AccessTokenAuthenticationFilter] 액세스 토큰 거절 - path={}", path);
        }
    }

}
