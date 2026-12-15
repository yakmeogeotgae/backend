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

/** 필터는 빈으로 등록하지 않고 여기서 만든다. 빈이면 서블릿 컨테이너가 보안 필터 체인 밖에서 한 번 더 실행한다. */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String SIGN_UP_PATH = "/v1/members";
    private static final String LOGIN_PATH = "/v1/auth/login";
    private static final String REISSUE_PATH = "/v1/auth/reissue";
    private static final String LOGOUT_PATH = "/v1/auth/logout";
    private static final String DEVICE_TOKEN_PATH = "/v1/device-token";
    private static final String[] API_DOCS_PATHS = {"/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html",
        "/webjars/**"};

    @Bean
    SecurityFilterChain securityFilterChain(
        HttpSecurity http,
        TokenVerifier tokenVerifier,
        @Qualifier("handlerExceptionResolver") HandlerExceptionResolver handlerExceptionResolver
    ) {
        // 토큰으로만 인증해 CSRF 방어를 끈다.
        http
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .logout(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        http.authorizeHttpRequests(auth -> {
            auth.requestMatchers(HttpMethod.POST, SIGN_UP_PATH).permitAll();
            auth.requestMatchers(HttpMethod.POST, LOGIN_PATH).permitAll();
            auth.requestMatchers(HttpMethod.POST, REISSUE_PATH).permitAll();
            auth.requestMatchers(HttpMethod.POST, LOGOUT_PATH).permitAll();
            auth.requestMatchers(HttpMethod.PUT, DEVICE_TOKEN_PATH).permitAll();
            auth.requestMatchers(API_DOCS_PATHS).permitAll();
            auth.anyRequest().authenticated();
        });

        http.addFilterBefore(
            new AccessTokenAuthenticationFilter(tokenVerifier),
            UsernamePasswordAuthenticationFilter.class
        );

        http.exceptionHandling(
            handling -> handling
                .authenticationEntryPoint(new JsonAuthenticationEntryPoint(handlerExceptionResolver))
        );

        return http.build();
    }

}
