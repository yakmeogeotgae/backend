package com.yakmeogeotgae.shared.web.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

/**
 * 규칙은 `policy/family.md`의 FAM-10, `policy/pet.md`의 PET-8과 `policy/member.md`의 MEM-7, MEM-8이다. 도메인의 이름 값 객체와 같은 기준이라 함께
 * 바뀐다.
 */
public class NameFormatValidator implements ConstraintValidator<NameFormat, String> {

    private static final Pattern ALLOWED = Pattern.compile("[가-힣A-Za-z0-9]+( [가-힣A-Za-z0-9]+)*");
    private static final Pattern SPACES = Pattern.compile(" +");
    private static final Pattern EDGE_SPACE = Pattern.compile("^ | $");

    private String subject;
    private int max;

    @Override
    public void initialize(NameFormat annotation) {
        subject = annotation.subject();
        max = annotation.max();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) {
            return true;
        }

        String normalized = EDGE_SPACE.matcher(SPACES.matcher(value).replaceAll(" ")).replaceAll("");

        if (normalized.isEmpty() || normalized.codePointCount(0, normalized.length()) > max) {
            return reject(context, "%s은 공백을 뺀 1자 이상 %d자 이하여야 합니다.".formatted(subject, max));
        }
        if (!ALLOWED.matcher(normalized).matches()) {
            return reject(context, "%s에는 한글, 영문, 숫자와 글자 사이의 띄어쓰기만 쓸 수 있습니다.".formatted(subject));
        }

        return true;
    }

    private boolean reject(ConstraintValidatorContext context, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addConstraintViolation();

        return false;
    }

}
