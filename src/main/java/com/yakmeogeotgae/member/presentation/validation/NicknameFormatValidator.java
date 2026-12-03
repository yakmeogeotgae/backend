package com.yakmeogeotgae.member.presentation.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/** 규칙은 `policy/member.md`의 MEM-7(길이)과 MEM-8(문자)이다. 도메인의 `Nickname`과 같은 기준이라 둘이 함께 바뀐다. */
public class NicknameFormatValidator implements ConstraintValidator<NicknameFormat, String> {

    private static final int MAX_LENGTH = 30;
    private static final Pattern ALLOWED = Pattern.compile("[가-힣A-Za-z0-9]+( [가-힣A-Za-z0-9]+)*");
    private static final Pattern SPACES = Pattern.compile(" +");
    private static final Pattern EDGE_SPACE = Pattern.compile("^ | $");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }

        String normalized = EDGE_SPACE.matcher(SPACES.matcher(value).replaceAll(" ")).replaceAll("");

        if (normalized.isEmpty() || normalized.codePointCount(0, normalized.length()) > MAX_LENGTH) {
            return reject(context, "닉네임은 공백을 뺀 1자 이상 30자 이하여야 합니다.");
        }
        if (!ALLOWED.matcher(normalized).matches()) {
            return reject(context, "닉네임에는 한글, 영문, 숫자와 글자 사이의 띄어쓰기만 쓸 수 있습니다.");
        }

        return true;
    }

    private boolean reject(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();

        return false;
    }

}
