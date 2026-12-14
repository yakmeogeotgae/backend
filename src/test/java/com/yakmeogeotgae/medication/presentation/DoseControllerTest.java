package com.yakmeogeotgae.medication.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.medication.application.DoseService;
import com.yakmeogeotgae.medication.application.dto.DoseDetail;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.input.FindDose;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

@ControllerSliceTest(DoseController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class DoseControllerTest {

    private final MockMvcTester mvcTester;

    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private DoseService doseService;

    @Covers("163:AC-1")
    @Test
    void 복용_목록을_보면_경로의_가족과_고른_반려동물과_날짜를_넘기고_복용마다_반려동물과_약과_상태가_돌아온다() {
        var pet = PetFixture.pet()
            .id(7L)
            .name("보리")
            .icon(PetIcon.ICON_1)
            .create();
        var prescription = PrescriptionFixture.prescription()
            .id(10L)
            .petId(7L)
            .medicineId(3L)
            .create();
        var medicine = MedicineFixture.medicine()
            .id(3L)
            .name("아포퀠 5.4mg")
            .unit(DoseUnit.TABLET)
            .create();
        var dose = DoseFixture.dose()
            .id(101L)
            .prescriptionId(10L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 8, 0))
            .amount(new BigDecimal("0.5"))
            .create();
        var now = LocalDateTime.of(2026, 12, 14, 10, 0);
        given(doseService.findDoses(5L, 1L, FindDose.of(7L, LocalDate.of(2026, 12, 14)))).willReturn(
            DoseDetail.of(List.of(dose), List.of(pet), List.of(prescription), List.of(medicine), now)
        );

        assertThat(
            mvcTester.get()
                .uri("/v1/families/1/doses?date=2026-12-14&petId=7")
                .with(accessTokenOf(tokenIssuer, 5L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo(101))
            .hasPathSatisfying("$.data[0].petId", v -> v.assertThat().isEqualTo(7))
            .hasPathSatisfying("$.data[0].petName", v -> v.assertThat().isEqualTo("보리"))
            .hasPathSatisfying("$.data[0].petIcon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.data[0].medicineId", v -> v.assertThat().isEqualTo(3))
            .hasPathSatisfying("$.data[0].medicineName", v -> v.assertThat().isEqualTo("아포퀠 5.4mg"))
            .hasPathSatisfying("$.data[0].unit", v -> v.assertThat().isEqualTo("TABLET"))
            .hasPathSatisfying("$.data[0].amount", v -> v.assertThat().isEqualTo(0.5))
            .hasPathSatisfying("$.data[0].scheduledAt", v -> v.assertThat().isEqualTo("2026-12-14T08:00:00"))
            .hasPathSatisfying("$.data[0].progressStatus", v -> v.assertThat().isEqualTo("MISSED"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers({"163:AC-1", "163:AC-11"})
    @Test
    void 날짜와_반려동물_없이_보면_빈_조건을_넘기고_복용이_없으면_빈_목록이_돌아온다() {
        given(doseService.findDoses(5L, 1L, FindDose.of(null, null))).willReturn(List.of());

        assertThat(
            mvcTester.get()
                .uri("/v1/families/1/doses")
                .with(accessTokenOf(tokenIssuer, 5L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isEqualTo(List.of()));
    }

}
