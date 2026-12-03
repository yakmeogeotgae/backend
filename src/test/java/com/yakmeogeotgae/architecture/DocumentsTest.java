package com.yakmeogeotgae.architecture;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** 이 저장소의 문서에 어긋남이 없는지 확인한다. */
class DocumentsTest {

    @Covers("39:AC-11")
    @Test
    void 저장소의_문서는_가리키는_말과_상태가_어긋나지_않는다() {
        assertThat(DocumentRules.violations(Path.of("").toAbsolutePath())).isEmpty();
    }

}
