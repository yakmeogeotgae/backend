package com.yakmeogeotgae.medication.domain;

import static com.yakmeogeotgae.medication.domain.DoseProgressStatus.GIVEN;
import static com.yakmeogeotgae.medication.domain.DoseProgressStatus.MISSED;
import static com.yakmeogeotgae.medication.domain.DoseProgressStatus.PENDING;
import static com.yakmeogeotgae.medication.domain.DoseProgressStatus.SKIPPED;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.Covers;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class DoseMarkTest {

    @Covers({"168:AC-3", "168:AC-4", "R-MED-28"})
    @ParameterizedTest
    @MethodSource
    void 복용에_놓침이_하나라도_있으면_놓침이고_모두_먹임이나_건너뜀이면_완료다(List<DoseProgressStatus> statuses, DoseMark expected) {
        var mark = DoseMark.from(statuses);

        assertThat(mark).contains(expected);
    }

    static Stream<Arguments> 복용에_놓침이_하나라도_있으면_놓침이고_모두_먹임이나_건너뜀이면_완료다() {
        return Stream.of(
            Arguments.of(List.of(GIVEN, SKIPPED, PENDING, MISSED), DoseMark.MISSED),
            Arguments.of(List.of(GIVEN, SKIPPED), DoseMark.COMPLETED)
        );
    }

    @Covers({"168:AC-5", "168:AC-6", "R-MED-28"})
    @ParameterizedTest
    @MethodSource
    void 놓침_없이_아직_먹이지_않음이_남았거나_복용이_없으면_표시가_없다(List<DoseProgressStatus> statuses) {
        var mark = DoseMark.from(statuses);

        assertThat(mark).isEmpty();
    }

    static Stream<Arguments> 놓침_없이_아직_먹이지_않음이_남았거나_복용이_없으면_표시가_없다() {
        return Stream.of(
            Arguments.of(List.of(GIVEN, SKIPPED, PENDING)),
            Arguments.of(List.of())
        );
    }

}
