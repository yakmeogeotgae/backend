package com.yakmeogeotgae.auth.presentation.security;

import com.yakmeogeotgae.auth.implement.TokenVerifier;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

/**
 * 공개한 경로가 아니면 액세스 토큰을 요구한다. 공개 경로는 가입, 로그인, 토큰 재발급, 로그아웃, API 문서다. 세션은 쓰지 않는다. 필터는 빈으로 등록하지 않고 여기서 만든다. 빈이면 서블릿 컨테이너가
 * 보안 필터 체인 밖에서 한 번 더 실행한다.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String SIGN_UP_PATH = "/v1/members";
    private static final String LOGIN_PATH = "/v1/auth/login";
    private static final String REISSUE_PATH = "/v1/auth/reissue";
    private static final String LOGOUT_PATH = "/v1/auth/logout";
    private static final String[] API_DOCS_PATHS = {"/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
        "/webjars/**"};

    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        TokenVerifier tokenVerifier,
        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver
    ) {
        // 토큰으로만 인증한다. 세션과 폼 로그인, 기본 인증, CSRF는 쓰지 않는다.
        http
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        // 공개 경로 말고는 인증을 요구한다.
        http.authorizeHttpRequests(auth -> {
            auth.requestMatchers(HttpMethod.POST, SIGN_UP_PATH).permitAll();
            auth.requestMatchers(HttpMethod.POST, LOGIN_PATH).permitAll();
            auth.requestMatchers(HttpMethod.POST, REISSUE_PATH).permitAll();
            auth.requestMatchers(HttpMethod.POST, LOGOUT_PATH).permitAll();
            auth.requestMatchers(API_DOCS_PATHS).permitAll();
            auth.anyRequest().authenticated();
        });

        // 토큰이 맞으면 인증 정보를 둔다. 거절은 위의 경로 규칙이 한다.
        http.addFilterBefore(
            new AccessTokenAuthenticationFilter(tokenVerifier),
            UsernamePasswordAuthenticationFilter.class
        );

        // 인증 없이 인증이 필요한 경로에 오면 401을 쓴다.
        http.exceptionHandling(
            handling -> handling
                .authenticationEntryPoint(new JsonAuthenticationEntryPoint(handlerExceptionResolver))
        );

        return http.build();
    }

}
