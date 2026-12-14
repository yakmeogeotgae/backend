package com.yakmeogeotgae.medication.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class DoseReaderTest {

    private static final LocalDate DATE = LocalDate.of(2026, 12, 14);

    private final DoseReader doseReader;
    private final DoseRepository doseRepository;

    @Covers("163:AC-2")
    @Test
    void 그날의_복용을_찾으면_그날_0시부터_다음_날_0시_전까지의_복용만_있다() {
        var midnight = DoseFixture.saveDose(doseRepository, 10L, DATE.atStartOfDay());
        var lastMinute = DoseFixture.saveDose(doseRepository, 10L, DATE.atTime(23, 59));
        DoseFixture.saveDose(doseRepository, 10L, DATE.minusDays(1).atTime(23, 59));
        DoseFixture.saveDose(doseRepository, 10L, DATE.plusDays(1).atStartOfDay());

        var doses = doseReader.findScheduledOn(List.of(10L), DATE);

        assertThat(doses).extracting(Dose::getId)
            .containsExactlyInAnyOrder(midnight.getId(), lastMinute.getId());
    }

    @Covers("163:AC-1")
    @Test
    void 처방_여럿의_그날_복용을_찾으면_예정_시각이_이른_것부터_같은_시각은_먼저_만든_것부터_있고_다른_처방의_복용은_없다() {
        var evening = DoseFixture.saveDose(doseRepository, 10L, DATE.atTime(20, 0));
        var morning = DoseFixture.saveDose(doseRepository, 20L, DATE.atTime(8, 0));
        var sameMorning = DoseFixture.saveDose(doseRepository, 10L, DATE.atTime(8, 0));
        DoseFixture.saveDose(doseRepository, 30L, DATE.atTime(7, 0));

        var doses = doseReader.findScheduledOn(List.of(10L, 20L), DATE);

        assertThat(doses).extracting(Dose::getId)
            .containsExactly(morning.getId(), sameMorning.getId(), evening.getId());
    }

}
