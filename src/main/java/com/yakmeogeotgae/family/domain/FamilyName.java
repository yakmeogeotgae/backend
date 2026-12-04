package com.yakmeogeotgae.family.domain;

import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.regex.Pattern;

/** 가족에 붙이는 이름. 규칙은 {@code policy/family.md}의 FAM-10이고, 문자의 규칙은 {@code policy/member.md}의 MEM-8이다. */
@Embeddable
public record FamilyName(
    @Column(name = "name", nullable = false, length = FamilyName.MAX_LENGTH)
    String value
) {

    static final int MAX_LENGTH = 30;

    private static final String FIELD = "name";
    // 글자 사이의 띄어쓰기는 ASCII 공백 하나다. 앞뒤와 연속한 공백은 만들기 전에 정리한다.
    private static final Pattern ALLOWED = Pattern.compile("[가-힣A-Za-z0-9]+( [가-힣A-Za-z0-9]+)*");
    private static final Pattern SPACES = Pattern.compile(" +");

    public FamilyName {
        if (value == null) {
            throw CustomException.validation(FIELD, "가족 이름은 비어 있을 수 없습니다.");
        }

        // strip()은 탭과 유니코드 공백도 지운다. 규칙의 공백은 ASCII 공백뿐이라 직접 지운다.
        value = trimSpaces(SPACES.matcher(value).replaceAll(" "));

        if (value.isEmpty() || value.codePointCount(0, value.length()) > MAX_LENGTH) {
            throw CustomException.validation(FIELD, "가족 이름은 공백을 뺀 1자 이상 30자 이하여야 합니다.");
        }
        if (!ALLOWED.matcher(value).matches()) {
            throw CustomException.validation(FIELD, "가족 이름에는 한글, 영문, 숫자와 글자 사이의 띄어쓰기만 쓸 수 있습니다.");
        }
    }

    private static String trimSpaces(String text) {
        int start = 0;
        int end = text.length();

        while (start < end && text.charAt(start) == ' ') {
            start++;
        }
        while (end > start && text.charAt(end - 1) == ' ') {
            end--;
        }

        return text.substring(start, end);
    }

}
