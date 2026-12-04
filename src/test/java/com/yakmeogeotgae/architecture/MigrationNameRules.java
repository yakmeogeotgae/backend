package com.yakmeogeotgae.architecture;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 마이그레이션 파일 이름이 ADR-0013의 형식인지 검사한다. 형식에 맞지 않는 이름마다 문장 하나를 돌려준다. */
final class MigrationNameRules {

    /** 일시 버전을 쓰기 전에 만든 순번 파일이다. 새 순번은 받지 않는다. */
    private static final Pattern SEQUENCE = Pattern.compile("V[1-7]__.+\\.sql");
    private static final Pattern TIMESTAMP = Pattern.compile("V(\\d{12})__.+\\.sql");
    private static final DateTimeFormatter VERSION = DateTimeFormatter.ofPattern("uuuuMMddHHmm")
        .withResolverStyle(ResolverStyle.STRICT);

    private MigrationNameRules() {
    }

    static List<String> violations(List<String> names) {
        return names.stream()
            .filter(name -> !valid(name))
            .map(name -> "마이그레이션 파일 이름이 V{yyyyMMddHHmm}__설명.sql 형식이 아니다: " + name)
            .toList();
    }

    private static boolean valid(String name) {
        if (SEQUENCE.matcher(name).matches()) {
            return true;
        }
        Matcher timestamp = TIMESTAMP.matcher(name);
        return timestamp.matches() && isDateTime(timestamp.group(1));
    }

    private static boolean isDateTime(String version) {
        try {
            LocalDateTime.parse(version, VERSION);
            return true;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

}
