package com.yakmeogeotgae.medication.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.THURSDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.medication.application.PrescriptionService;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.dto.command.NewPrescription;
import com.yakmeogeotgae.medication.dto.command.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.medication.dto.command.UpdatePrescription;
import com.yakmeogeotgae.medication.dto.result.PrescriptionWithMedicine;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@ControllerSliceTest(PrescriptionController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class PrescriptionControllerTest {

    private static final LocalDate START_DATE = LocalDate.of(2026, 12, 8);

    private final MockMvcTester mvcTester;

    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private PrescriptionService prescriptionService;

    @Covers({"123:AC-1", "124:AC-6"})
    @Test
    void 처방을_걸면_경로의_가족과_반려동물과_보낸_값을_넘기고_건_처방이_돌아온다() {
        var newPrescription = NewPrescription.of(
            3L,
            RepeatType.WEEKDAYS,
            List.of(MONDAY, THURSDAY),
            null,
            null,
            List.of(
                NewDoseTime.of(LocalTime.of(8, 0), new BigDecimal("1")),
                NewDoseTime.of(LocalTime.of(20, 0), new BigDecimal("0.5"))
            ),
            START_DATE,
            LocalDate.of(2026, 12, 31)
        );
        given(prescriptionService.prescribe(7L, 1L, 5L, newPrescription)).willReturn(
            PrescriptionWithMedicine.of(
                PrescriptionFixture.prescription()
                    .id(10L)
                    .petId(5L)
                    .medicineId(3L)
                    .repeatRule(new RepeatRule(RepeatType.WEEKDAYS, List.of(MONDAY, THURSDAY), null, null, null))
                    .startDate(START_DATE)
                    .endDate(LocalDate.of(2026, 12, 31))
                    .create(),
                medicine(),
                List.of(
                    new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE),
                    new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"))
                )
            )
        );

        assertThat(prescribe("""
            {
              "medicineId": 3,
              "repeatType": "WEEKDAYS",
              "weekdays": ["MONDAY", "THURSDAY"],
              "doseTimes": [
                { "time": "08:00", "amount": 1 },
                { "time": "20:00", "amount": 0.5 }
              ],
              "startDate": "2026-12-08",
              "endDate": "2026-12-31"
            }
            """))
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo(10))
            .hasPathSatisfying("$.data.petId", v -> v.assertThat().isEqualTo(5))
            .hasPathSatisfying("$.data.medicineId", v -> v.assertThat().isEqualTo(3))
            .hasPathSatisfying("$.data.medicineName", v -> v.assertThat().isEqualTo("심장약"))
            .hasPathSatisfying("$.data.unit", v -> v.assertThat().isEqualTo("ML"))
            .hasPathSatisfying("$.data.progressStatus", v -> v.assertThat().isEqualTo("ACTIVE"))
            .hasPathSatisfying("$.data.repeatType", v -> v.assertThat().isEqualTo("WEEKDAYS"))
            .hasPathSatisfying("$.data.weekdays", v -> v.assertThat().isEqualTo(List.of("MONDAY", "THURSDAY")))
            .hasPathSatisfying("$.data.doseTimes[0].time", v -> v.assertThat().isEqualTo("08:00"))
            .hasPathSatisfying("$.data.doseTimes[0].amount", v -> v.assertThat().isEqualTo(1.0))
            .hasPathSatisfying("$.data.doseTimes[1].time", v -> v.assertThat().isEqualTo("20:00"))
            .hasPathSatisfying("$.data.doseTimes[1].amount", v -> v.assertThat().isEqualTo(0.5))
            .hasPathSatisfying("$.data.startDate", v -> v.assertThat().isEqualTo("2026-12-08"))
            .hasPathSatisfying("$.data.endDate", v -> v.assertThat().isEqualTo("2026-12-31"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers({"123:AC-2", "123:AC-8", "125:AC-16"})
    @Test
    void 며칠마다의_처방을_끝나는_날_없이_걸면_응답에_날수만_있고_요일과_날짜와_끝나는_날이_없다() {
        given(prescriptionService.prescribe(anyLong(), anyLong(), anyLong(), any())).willReturn(
            PrescriptionWithMedicine.of(
                PrescriptionFixture.prescription()
                    .id(10L)
                    .repeatRule(new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, START_DATE, null))
                    .startDate(START_DATE)
                    .create(),
                medicine(),
                List.of(new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE))
            )
        );

        assertThat(prescribe("""
            {
              "medicineId": 3,
              "repeatType": "EVERY_N_DAYS",
              "intervalDays": 3,
              "doseTimes": [{ "time": "08:00", "amount": 1 }],
              "startDate": "2026-12-08"
            }
            """))
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.data.intervalDays", v -> v.assertThat().isEqualTo(3))
            .hasPathSatisfying("$.data.intervalStartDate", v -> v.assertThat().isEqualTo("2026-12-08"))
            .doesNotHavePath("$.data.weekdays")
            .doesNotHavePath("$.data.dayOfMonth")
            .doesNotHavePath("$.data.endDate");
    }

    @Covers("123:AC-15")
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        "YEARLY"                        | repeatType
        "WEEKDAYS", "weekdays": ["MON"] | weekdays
        """)
    void 정한_값이_아닌_반복_방식이나_요일로_처방을_걸면_그_필드를_알려_주고_거절한다(String repeat, String field) {
        var body = dailyBody().replace("\"DAILY\"", repeat);

        assertRejectedField(prescribe(body), field, prescriptionService);
    }

    @Covers({"124:AC-6", "125:AC-1", "125:AC-4"})
    @Test
    void 처방을_수정하면_경로의_처방과_보낸_값을_넘기고_수정한_처방이_기준일과_함께_돌아온다() {
        var updatePrescription = UpdatePrescription.of(
            10L,
            RepeatType.EVERY_N_DAYS,
            null,
            3,
            null,
            LocalDate.of(2026, 12, 15),
            List.of(
                NewDoseTime.of(LocalTime.of(9, 0), new BigDecimal("0.5")),
                NewDoseTime.of(LocalTime.of(20, 0), new BigDecimal("1"))
            ),
            LocalDate.of(2026, 12, 31)
        );
        given(prescriptionService.updatePrescription(7L, 1L, 5L, updatePrescription)).willReturn(
            PrescriptionWithMedicine.of(
                PrescriptionFixture.prescription()
                    .id(10L)
                    .petId(5L)
                    .medicineId(3L)
                    .repeatRule(
                        new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, LocalDate.of(2026, 12, 15), null)
                    )
                    .startDate(START_DATE)
                    .endDate(LocalDate.of(2026, 12, 31))
                    .create(),
                medicine(),
                List.of(
                    new DoseTime(LocalTime.of(9, 0), new BigDecimal("0.5")),
                    new DoseTime(LocalTime.of(20, 0), BigDecimal.ONE)
                )
            )
        );

        assertThat(update("""
            {
              "repeatType": "EVERY_N_DAYS",
              "intervalDays": 3,
              "nextDoseDate": "2026-12-15",
              "doseTimes": [
                { "time": "09:00", "amount": 0.5 },
                { "time": "20:00", "amount": 1 }
              ],
              "endDate": "2026-12-31"
            }
            """))
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo(10))
            .hasPathSatisfying("$.data.petId", v -> v.assertThat().isEqualTo(5))
            .hasPathSatisfying("$.data.medicineId", v -> v.assertThat().isEqualTo(3))
            .hasPathSatisfying("$.data.medicineName", v -> v.assertThat().isEqualTo("심장약"))
            .hasPathSatisfying("$.data.unit", v -> v.assertThat().isEqualTo("ML"))
            .hasPathSatisfying("$.data.progressStatus", v -> v.assertThat().isEqualTo("ACTIVE"))
            .hasPathSatisfying("$.data.repeatType", v -> v.assertThat().isEqualTo("EVERY_N_DAYS"))
            .hasPathSatisfying("$.data.intervalDays", v -> v.assertThat().isEqualTo(3))
            .hasPathSatisfying("$.data.intervalStartDate", v -> v.assertThat().isEqualTo("2026-12-15"))
            .hasPathSatisfying("$.data.doseTimes[0].time", v -> v.assertThat().isEqualTo("09:00"))
            .hasPathSatisfying("$.data.doseTimes[0].amount", v -> v.assertThat().isEqualTo(0.5))
            .hasPathSatisfying("$.data.doseTimes[1].time", v -> v.assertThat().isEqualTo("20:00"))
            .hasPathSatisfying("$.data.startDate", v -> v.assertThat().isEqualTo("2026-12-08"))
            .hasPathSatisfying("$.data.endDate", v -> v.assertThat().isEqualTo("2026-12-31"));
    }

    @Covers("125:AC-7")
    @Test
    void 요일과_날짜를_보내_수정하면_그대로_넘긴다() {
        var updatePrescription = UpdatePrescription.of(
            10L,
            RepeatType.WEEKDAYS,
            List.of(MONDAY, THURSDAY),
            null,
            15,
            null,
            List.of(NewDoseTime.of(LocalTime.of(8, 0), new BigDecimal("1"))),
            null
        );
        given(prescriptionService.updatePrescription(7L, 1L, 5L, updatePrescription)).willReturn(
            PrescriptionWithMedicine.of(
                PrescriptionFixture.prescription()
                    .id(10L)
                    .create(),
                medicine(),
                List.of(new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE))
            )
        );

        assertThat(update("""
            {
              "repeatType": "WEEKDAYS",
              "weekdays": ["MONDAY", "THURSDAY"],
              "dayOfMonth": 15,
              "doseTimes": [{ "time": "08:00", "amount": 1 }]
            }
            """))
            .apply(print())
            .hasStatus(HttpStatus.OK);
    }

    @Covers({"125:AC-7", "125:AC-11"})
    @ParameterizedTest
    @ValueSource(strings = {"", ", \"endDate\": null"})
    void 끝나는_날을_빼거나_null로_수정하면_응답에_끝나는_날이_없고_그_방식이_쓰는_값만_있다(String endDate) {
        var updatePrescription = UpdatePrescription.of(
            10L,
            RepeatType.DAILY,
            null,
            null,
            null,
            null,
            List.of(NewDoseTime.of(LocalTime.of(8, 0), new BigDecimal("1"))),
            null
        );
        given(prescriptionService.updatePrescription(7L, 1L, 5L, updatePrescription)).willReturn(
            PrescriptionWithMedicine.of(
                PrescriptionFixture.prescription()
                    .id(10L)
                    .create(),
                medicine(),
                List.of(new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE))
            )
        );

        assertThat(update("""
            {
              "repeatType": "DAILY",
              "doseTimes": [{ "time": "08:00", "amount": 1 }]%s
            }
            """.formatted(endDate)))
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .doesNotHavePath("$.data.weekdays")
            .doesNotHavePath("$.data.intervalDays")
            .doesNotHavePath("$.data.intervalStartDate")
            .doesNotHavePath("$.data.dayOfMonth")
            .doesNotHavePath("$.data.endDate");
    }

    @Covers("125:AC-15")
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        "repeatType": "YEARLY"                        | repeatType
        "repeatType": "WEEKDAYS", "weekdays": ["MON"] | weekdays
        """)
    void 정한_값이_아닌_반복_방식이나_요일로_수정하면_그_필드를_알려_주고_거절한다(String repeat, String field) {
        var body = """
            {
              %s,
              "doseTimes": [{ "time": "08:00", "amount": 1 }]
            }
            """.formatted(repeat);

        assertRejectedField(update(body), field, prescriptionService);
    }

    private Medicine medicine() {
        return MedicineFixture.medicine()
            .id(3L)
            .name("심장약")
            .unit(DoseUnit.ML)
            .create();
    }

    private MvcTestResult update(String body) {
        return mvcTester.put()
            .uri("/v1/families/1/pets/5/prescriptions/10")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    @Covers("124:AC-1")
    @Test
    void 처방_목록을_보면_경로의_가족과_반려동물을_넘기고_처방마다_상태와_약이_돌아온다() {
        given(prescriptionService.findPrescriptions(7L, 1L, 5L)).willReturn(
            List.of(
                PrescriptionWithMedicine.of(
                    PrescriptionFixture.prescription()
                        .id(10L)
                        .create(),
                    medicine(),
                    List.of(new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE))
                ),
                PrescriptionWithMedicine.of(
                    PrescriptionFixture.prescription()
                        .id(8L)
                        .ended()
                        .create(),
                    medicine(),
                    List.of(new DoseTime(LocalTime.of(9, 0), BigDecimal.ONE))
                )
            )
        );

        assertThat(
            mvcTester.get()
                .uri("/v1/families/1/pets/5/prescriptions")
                .with(accessTokenOf(tokenIssuer, 7L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(2))
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo(10))
            .hasPathSatisfying("$.data[0].progressStatus", v -> v.assertThat().isEqualTo("ACTIVE"))
            .hasPathSatisfying("$.data[0].medicineName", v -> v.assertThat().isEqualTo("심장약"))
            .hasPathSatisfying("$.data[0].doseTimes[0].time", v -> v.assertThat().isEqualTo("08:00"))
            .hasPathSatisfying("$.data[1].id", v -> v.assertThat().isEqualTo(8))
            .hasPathSatisfying("$.data[1].progressStatus", v -> v.assertThat().isEqualTo("ENDED"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("128:AC-1")
    @Test
    void 처방을_삭제하면_경로의_가족과_반려동물과_처방을_넘기고_빈_데이터가_돌아온다() {
        MvcTestResult result = mvcTester.delete()
            .uri("/v1/families/1/pets/5/prescriptions/10")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(prescriptionService).deletePrescription(7L, 1L, 5L, 10L);
    }

    @Covers("126:AC-1")
    @Test
    void 처방을_종료하면_경로의_가족과_반려동물과_보낸_처방을_넘기고_데이터_없이_성공한다() {
        assertThat(endPrescription("""
            { "prescriptionId": 10 }
            """))
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(prescriptionService).endPrescription(7L, 1L, 5L, 10L);
    }

    @Covers("126:AC-7")
    @Test
    void 처방_id_없이_종료하면_처방_id를_알려_주고_거절한다() {
        assertRejectedField(endPrescription("{}"), "prescriptionId", prescriptionService);
    }

    @Covers("127:AC-1")
    @Test
    void 처방을_다시_활성화하면_경로의_가족과_반려동물과_처방을_넘기고_빈_데이터가_돌아온다() {
        MvcTestResult result = mvcTester.delete()
            .uri("/v1/families/1/pets/5/ended-prescriptions/10")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(prescriptionService).reactivatePrescription(7L, 1L, 5L, 10L);
    }

    private String dailyBody() {
        return """
            {
              "medicineId": 3,
              "repeatType": "DAILY",
              "doseTimes": [{ "time": "08:00", "amount": 1 }],
              "startDate": "2026-12-08"
            }
            """;
    }

    private MvcTestResult endPrescription(String body) {
        return mvcTester.post()
            .uri("/v1/families/1/pets/5/ended-prescriptions")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private MvcTestResult prescribe(String body) {
        return mvcTester.post()
            .uri("/v1/families/1/pets/5/prescriptions")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

}
