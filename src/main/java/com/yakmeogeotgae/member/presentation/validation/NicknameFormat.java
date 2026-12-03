package com.yakmeogeotgae.member.presentation.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 닉네임의 길이와 문자를 도메인(`Nickname`)과 같은 기준으로 요청 단계에서 미리 확인한다. 값이 없는 것은 `@NotNull`이 맡는다. */
@Documented
@Constraint(validatedBy = NicknameFormatValidator.class)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.METHOD, ElementType.TYPE_USE})
@Retention(RetentionPolicy.RUNTIME)
public @interface NicknameFormat {

    String message() default "닉네임이 규칙에 맞지 않습니다.";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};

}
