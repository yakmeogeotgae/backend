package com.yakmeogeotgae.shared.web;

import io.swagger.v3.oas.annotations.Parameter;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** {@code Long} 파라미터에 붙이면 요청의 액세스 토큰이 나온 로그인(리프레시 토큰)의 ID를 넣는다. */
@Parameter(hidden = true)
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface AuthRefreshTokenId {

}
