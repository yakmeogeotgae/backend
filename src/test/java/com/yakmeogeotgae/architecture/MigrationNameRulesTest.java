package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** 마이그레이션 파일 이름이 순번(V1~V7) 또는 일시 버전의 형식인지 확인한다. */
class MigrationNameRulesTest {

    @Covers("70:AC-1")
    @ParameterizedTest
    @ValueSource(strings = {
        "V1__create_base_tables.sql",
        "V7__allow_member_without_profile.sql",
        "V202612041520__add_family_code.sql",
        "V202602282359__가족_코드.sql"})
    void 순번_V1부터_V7과_일시_버전의_이름은_통과한다(String name) {
        assertThat(MigrationNameRules.violations(List.of(name))).isEmpty();
    }

    @Covers("70:AC-2")
    @ParameterizedTest
    @ValueSource(strings = {
        "V8__a.sql",
        "V0__a.sql",
        "V20261204__a.sql",
        "V2026120415200__a.sql",
        "V202613011200__a.sql",
        "V202602301200__a.sql",
        "V202612042400__a.sql",
        "V202612041200_a.sql",
        "V202612041200__.sql",
        "V202612041200__a.txt",
        "R__a.sql"})
    void 형식에_맞지_않는_이름이면_그_이름을_알린다(String name) {
        assertThat(MigrationNameRules.violations(List.of("V1__create_base_tables.sql", name))).singleElement()
            .asString()
            .contains(name);
    }

    @Covers("70:AC-1")
    @Test
    void 이_저장소의_마이그레이션_파일은_형식에_맞는다() throws IOException {
        List<String> names;
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/db/migration"))) {
            // 운영체제가 만드는 숨김 파일(.DS_Store 등)은 Git에 올라가지 않고 Flyway도 읽지 않는다.
            names = files.map(file -> file.getFileName().toString())
                .filter(name -> !name.startsWith("."))
                .toList();
        }

        assertThat(names).isNotEmpty();
        assertThat(MigrationNameRules.violations(names)).isEmpty();
    }

}
