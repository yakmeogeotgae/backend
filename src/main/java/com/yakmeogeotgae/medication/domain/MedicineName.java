package com.yakmeogeotgae.medication.domain;

import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.util.regex.Pattern;

@Embeddable
public record MedicineName(
    @Column(name = "name", nullable = false, length = MedicineName.MAX_LENGTH)
    String value
) {

    static final int MAX_LENGTH = 30;

    private static final String FIELD = "name";
    private static final Pattern CONTROL = Pattern.compile("\\p{Cc}");
    private static final Pattern SPACES = Pattern.compile(" +");

    public MedicineName {
        if (value == null) {
            throw CustomException.validation(FIELD, "약 이름은 비어 있을 수 없습니다.");
        }

        // strip()은 탭과 유니코드 공백도 지운다. 규칙의 공백은 ASCII 공백뿐이라 직접 지운다.
        value = trimSpaces(SPACES.matcher(value).replaceAll(" "));

        if (value.isEmpty() || value.codePointCount(0, value.length()) > MAX_LENGTH) {
            throw CustomException.validation(FIELD, "약 이름은 공백을 뺀 1자 이상 30자 이하여야 합니다.");
        }
        if (CONTROL.matcher(value).find()) {
            throw CustomException.validation(FIELD, "약 이름에는 줄바꿈이나 탭 같은 제어 문자를 쓸 수 없습니다.");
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
