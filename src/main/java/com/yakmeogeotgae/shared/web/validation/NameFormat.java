package com.yakmeogeotgae.shared.web.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 이름의 길이와 문자를 도메인의 이름 값 객체와 같은 기준으로 요청 단계에서 미리 확인한다. 값이 없는 것은 `@NotNull`이 맡는다. */
@Documented
@Constraint(validatedBy = NameFormatValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface NameFormat {

    String message() default "이름이 규칙에 맞지 않습니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

    /** 거절하는 이유에 쓰는 대상의 이름. 이유의 조사가 "은"이라 받침으로 끝나야 한다. */
    String subject();

    /** 공백을 정리한 뒤의 최대 글자 수. */
    int max();

}
