package com.yakmeogeotgae.shared;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 테스트가 확인하는 요구의 ID를 적는다. spec의 수용 기준은 {@code 티켓번호:AC-번호}(예: {@code 15:AC-3}), 도메인의 규칙은 {@code R-MEMBER-2}처럼 쓴다. 구조 검사가
 * 값을 읽어 확인하려고
 * 클래스 파일에 남긴다.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
public @interface Covers {

    String[] value();

}
