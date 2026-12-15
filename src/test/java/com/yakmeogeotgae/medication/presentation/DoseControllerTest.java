package com.yakmeogeotgae.medication.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.medication.application.DoseService;
import com.yakmeogeotgae.medication.domain.DoseMark;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.dto.command.NewDoseRecord;
import com.yakmeogeotgae.medication.dto.query.FindDose;
import com.yakmeogeotgae.medication.dto.query.FindDoseMark;
import com.yakmeogeotgae.medication.dto.result.DailyDoseMark;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary.Recorder;
import com.yakmeogeotgae.medication.dto.result.DoseWithRecord;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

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
            DoseWithRecord.of(List.of(dose), List.of(pet), List.of(prescription), List.of(medicine), Map.of(), now)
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

    @Covers({"164:AC-8", "166:AC-9"})
    @Test
    void 먹임을_기록한_복용을_목록에서_보면_먹임과_누른_사람의_회원_id가_있는_기록이_돌아오고_기록이_없는_복용에는_기록이_없다() {
        var pet = PetFixture.pet()
            .id(7L)
            .create();
        var prescription = PrescriptionFixture.prescription()
            .id(10L)
            .petId(7L)
            .medicineId(3L)
            .create();
        var medicine = MedicineFixture.medicine()
            .id(3L)
            .create();
        var recorded = DoseFixture.dose()
            .id(101L)
            .prescriptionId(10L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 8, 0))
            .create();
        var notRecorded = DoseFixture.dose()
            .id(102L)
            .prescriptionId(10L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 20, 0))
            .create();
        var record = new DoseRecordSummary(
            DoseRecordType.GIVEN,
            new Recorder(5L, "아빠", ProfileIcon.ICON_1),
            LocalDateTime.of(2026, 12, 14, 7, 55),
            null
        );
        given(doseService.findDoses(5L, 1L, FindDose.of(null, null))).willReturn(
            DoseWithRecord.of(
                List.of(recorded, notRecorded),
                List.of(pet),
                List.of(prescription),
                List.of(medicine),
                Map.of(101L, record),
                LocalDateTime.of(2026, 12, 14, 10, 0)
            )
        );

        assertThat(
            mvcTester.get()
                .uri("/v1/families/1/doses")
                .with(accessTokenOf(tokenIssuer, 5L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.data[0].progressStatus", v -> v.assertThat().isEqualTo("GIVEN"))
            .hasPathSatisfying("$.data[0].record.type", v -> v.assertThat().isEqualTo("GIVEN"))
            .hasPathSatisfying("$.data[0].record.recorder.memberId", v -> v.assertThat().isEqualTo(5))
            .hasPathSatisfying("$.data[0].record.recorder.nickname", v -> v.assertThat().isEqualTo("아빠"))
            .hasPathSatisfying("$.data[0].record.recorder.profileIcon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.data[0].record.recordedAt", v -> v.assertThat().isEqualTo("2026-12-14T07:55:00"))
            .hasPathSatisfying("$.data[1].progressStatus", v -> v.assertThat().isEqualTo("PENDING"))
            .doesNotHavePath("$.data[1].record");
    }

    @Covers({"164:AC-1", "166:AC-9"})
    @Test
    void 먹임을_기록하면_경로의_가족과_복용과_보낸_종류를_넘기고_누른_사람의_회원_id가_있는_만든_기록이_돌아온다() {
        given(doseService.recordDose(5L, 1L, 101L, NewDoseRecord.of(DoseRecordType.GIVEN, null))).willReturn(
            new DoseRecordSummary(
                DoseRecordType.GIVEN,
                new Recorder(5L, "아빠", ProfileIcon.ICON_1),
                LocalDateTime.of(2026, 12, 14, 7, 55),
                null
            )
        );

        assertThat(recordDose("""
            { "type": "GIVEN" }
            """))
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.type", v -> v.assertThat().isEqualTo("GIVEN"))
            .hasPathSatisfying("$.data.recorder.memberId", v -> v.assertThat().isEqualTo(5))
            .hasPathSatisfying("$.data.recorder.nickname", v -> v.assertThat().isEqualTo("아빠"))
            .hasPathSatisfying("$.data.recorder.profileIcon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.data.recordedAt", v -> v.assertThat().isEqualTo("2026-12-14T07:55:00"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers({"164:AC-6", "164:AC-10", "166:AC-9"})
    @Test
    void 탈퇴한_회원이_먼저_기록한_복용에_기록하면_먼저_한_기록을_회원_id_없는_탈퇴한_회원으로_알려_준다() {
        given(doseService.recordDose(5L, 1L, 101L, NewDoseRecord.of(DoseRecordType.GIVEN, null))).willThrow(
            CustomException.withData(
                ErrorCode.DOSE_ALREADY_RECORDED,
                new DoseRecordSummary(
                    DoseRecordType.GIVEN,
                    new Recorder(null, "탈퇴한 회원", null),
                    LocalDateTime.of(2026, 12, 14, 7, 50),
                    null
                )
            )
        );

        assertThat(recordDose("""
            { "type": "GIVEN" }
            """))
            .apply(print())
            .hasStatus(HttpStatus.CONFLICT)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DOSE_ALREADY_RECORDED"))
            .hasPathSatisfying("$.error.data.type", v -> v.assertThat().isEqualTo("GIVEN"))
            .hasPathSatisfying("$.error.data.recorder.nickname", v -> v.assertThat().isEqualTo("탈퇴한 회원"))
            .doesNotHavePath("$.error.data.recorder.memberId")
            .doesNotHavePath("$.error.data.recorder.profileIcon")
            .hasPathSatisfying("$.error.data.recordedAt", v -> v.assertThat().isEqualTo("2026-12-14T07:50:00"));
    }

    @Covers({"164:AC-13", "165:AC-9"})
    @ParameterizedTest
    @ValueSource(strings = {"{}", "{ \"type\": null }", "{ \"type\": \"SKIPPED\" }"})
    void 종류_없이_또는_먹임이_아닌_종류로_기록하면_종류를_알려_주고_거절한다(String body) {
        assertRejectedField(recordDose(body), "type", doseService);
    }

    @Covers("165:AC-7")
    @Test
    void 건너뛴_복용을_목록에서_보면_건너뜀과_사유가_있는_기록이_돌아온다() {
        var pet = PetFixture.pet()
            .id(7L)
            .create();
        var prescription = PrescriptionFixture.prescription()
            .id(10L)
            .petId(7L)
            .medicineId(3L)
            .create();
        var medicine = MedicineFixture.medicine()
            .id(3L)
            .create();
        var skipped = DoseFixture.dose()
            .id(102L)
            .prescriptionId(10L)
            .scheduledAt(LocalDateTime.of(2026, 12, 14, 20, 0))
            .create();
        var record = new DoseRecordSummary(
            DoseRecordType.SKIPPED,
            new Recorder(6L, "누나", ProfileIcon.ICON_2),
            LocalDateTime.of(2026, 12, 14, 14, 0),
            "병원에서 저녁 약은 먹이지 말라고 함"
        );
        given(doseService.findDoses(5L, 1L, FindDose.of(null, null))).willReturn(
            DoseWithRecord.of(
                List.of(skipped),
                List.of(pet),
                List.of(prescription),
                List.of(medicine),
                Map.of(102L, record),
                LocalDateTime.of(2026, 12, 14, 14, 0)
            )
        );

        assertThat(
            mvcTester.get()
                .uri("/v1/families/1/doses")
                .with(accessTokenOf(tokenIssuer, 5L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.data[0].progressStatus", v -> v.assertThat().isEqualTo("SKIPPED"))
            .hasPathSatisfying("$.data[0].record.type", v -> v.assertThat().isEqualTo("SKIPPED"))
            .hasPathSatisfying("$.data[0].record.recorder.nickname", v -> v.assertThat().isEqualTo("누나"))
            .hasPathSatisfying("$.data[0].record.recordedAt", v -> v.assertThat().isEqualTo("2026-12-14T14:00:00"))
            .hasPathSatisfying(
                "$.data[0].record.reason",
                v -> v.assertThat().isEqualTo("병원에서 저녁 약은 먹이지 말라고 함")
            );
    }

    @Covers({"165:AC-1", "165:AC-2"})
    @Test
    void 사유와_함께_건너뛰면_경로의_가족과_복용과_건너뛰기와_사유를_넘기고_사유가_있는_기록이_돌아온다() {
        given(
            doseService.recordDose(
                5L,
                1L,
                101L,
                NewDoseRecord.of(DoseRecordType.SKIPPED, "병원에서 저녁 약은 먹이지 말라고 함")
            )
        ).willReturn(
            new DoseRecordSummary(
                DoseRecordType.SKIPPED,
                new Recorder(6L, "누나", ProfileIcon.ICON_2),
                LocalDateTime.of(2026, 12, 14, 14, 0),
                "병원에서 저녁 약은 먹이지 말라고 함"
            )
        );

        assertThat(skipDose("""
            { "reason": "병원에서 저녁 약은 먹이지 말라고 함" }
            """))
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.type", v -> v.assertThat().isEqualTo("SKIPPED"))
            .hasPathSatisfying("$.data.recorder.nickname", v -> v.assertThat().isEqualTo("누나"))
            .hasPathSatisfying("$.data.recorder.profileIcon", v -> v.assertThat().isEqualTo("ICON_2"))
            .hasPathSatisfying("$.data.recordedAt", v -> v.assertThat().isEqualTo("2026-12-14T14:00:00"))
            .hasPathSatisfying("$.data.reason", v -> v.assertThat().isEqualTo("병원에서 저녁 약은 먹이지 말라고 함"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("165:AC-2")
    @Test
    void 사유_없이_건너뛰면_사유_없이_넘기고_사유가_없는_기록이_돌아온다() {
        given(doseService.recordDose(5L, 1L, 101L, NewDoseRecord.of(DoseRecordType.SKIPPED, null))).willReturn(
            new DoseRecordSummary(
                DoseRecordType.SKIPPED,
                new Recorder(6L, "누나", ProfileIcon.ICON_2),
                LocalDateTime.of(2026, 12, 14, 14, 0),
                null
            )
        );

        assertThat(skipDose("{}"))
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.data.type", v -> v.assertThat().isEqualTo("SKIPPED"))
            .doesNotHavePath("$.data.reason");
    }

    @Covers({"165:AC-6", "166:AC-9"})
    @Test
    void 건너뛴_복용을_다시_건너뛰면_먼저_한_건너뛰기를_누른_사람의_회원_id와_사유와_함께_알려_준다() {
        given(doseService.recordDose(5L, 1L, 101L, NewDoseRecord.of(DoseRecordType.SKIPPED, null))).willThrow(
            CustomException.withData(
                ErrorCode.DOSE_ALREADY_RECORDED,
                new DoseRecordSummary(
                    DoseRecordType.SKIPPED,
                    new Recorder(6L, "누나", ProfileIcon.ICON_2),
                    LocalDateTime.of(2026, 12, 14, 14, 0),
                    "병원에서 저녁 약은 먹이지 말라고 함"
                )
            )
        );

        assertThat(skipDose("{}"))
            .apply(print())
            .hasStatus(HttpStatus.CONFLICT)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DOSE_ALREADY_RECORDED"))
            .hasPathSatisfying("$.error.data.type", v -> v.assertThat().isEqualTo("SKIPPED"))
            .hasPathSatisfying("$.error.data.recorder.memberId", v -> v.assertThat().isEqualTo(6))
            .hasPathSatisfying(
                "$.error.data.reason",
                v -> v.assertThat().isEqualTo("병원에서 저녁 약은 먹이지 말라고 함")
            );
    }

    @Covers("166:AC-1")
    @Test
    void 기록을_취소하면_토큰의_회원과_경로의_가족과_복용을_넘기고_데이터_없이_성공한다() {
        assertThat(
            mvcTester.delete()
                .uri("/v1/families/1/doses/101/record")
                .with(accessTokenOf(tokenIssuer, 5L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(doseService).cancelDoseRecord(5L, 1L, 101L);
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

    @Covers("168:AC-1")
    @Test
    void 복용_달력을_보면_경로의_가족과_고른_반려동물과_달을_넘기고_날짜와_표시가_돌아온다() {
        given(doseService.findDoseMarks(5L, 1L, FindDoseMark.of(7L, YearMonth.of(2026, 12)))).willReturn(
            List.of(
                new DailyDoseMark(LocalDate.of(2026, 12, 1), DoseMark.COMPLETED),
                new DailyDoseMark(LocalDate.of(2026, 12, 2), DoseMark.MISSED)
            )
        );

        assertThat(
            mvcTester.get()
                .uri("/v1/families/1/dose-marks?month=2026-12&petId=7")
                .with(accessTokenOf(tokenIssuer, 5L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(2))
            .hasPathSatisfying("$.data[0].date", v -> v.assertThat().isEqualTo("2026-12-01"))
            .hasPathSatisfying("$.data[0].mark", v -> v.assertThat().isEqualTo("COMPLETED"))
            .hasPathSatisfying("$.data[1].mark", v -> v.assertThat().isEqualTo("MISSED"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers({"168:AC-2", "168:AC-7"})
    @Test
    void 달과_반려동물_없이_복용_달력을_보면_빈_조건을_넘기고_표시가_없으면_빈_목록이_돌아온다() {
        given(doseService.findDoseMarks(5L, 1L, FindDoseMark.of(null, null))).willReturn(List.of());

        assertThat(
            mvcTester.get()
                .uri("/v1/families/1/dose-marks")
                .with(accessTokenOf(tokenIssuer, 5L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.data", v -> v.assertThat().isEqualTo(List.of()));
    }

    private MvcTestResult skipDose(String body) {
        return mvcTester.post()
            .uri("/v1/families/1/doses/101/skip")
            .with(accessTokenOf(tokenIssuer, 5L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private MvcTestResult recordDose(String body) {
        return mvcTester.post()
            .uri("/v1/families/1/doses/101/record")
            .with(accessTokenOf(tokenIssuer, 5L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

}
