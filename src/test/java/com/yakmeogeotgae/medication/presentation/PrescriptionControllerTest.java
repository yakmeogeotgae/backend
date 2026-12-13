package com.yakmeogeotgae.medication.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.THURSDAY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.medication.application.PrescriptionService;
import com.yakmeogeotgae.medication.application.dto.PrescriptionWithDoseTimes;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.input.NewPrescription;
import com.yakmeogeotgae.medication.input.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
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

    @Covers("123:AC-1")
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
            PrescriptionWithDoseTimes.of(
                PrescriptionFixture.prescription()
                    .id(10L)
                    .petId(5L)
                    .medicineId(3L)
                    .repeatRule(new RepeatRule(RepeatType.WEEKDAYS, List.of(MONDAY, THURSDAY), null, null))
                    .startDate(START_DATE)
                    .endDate(LocalDate.of(2026, 12, 31))
                    .create(),
                List.of(
                    new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE),
                    new DoseTime(LocalTime.of(20, 0), new BigDecimal("0.5"))
                )
            )
        );

        assertThat(prescribe("""
            {
              "medicineId": "3",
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
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("10"))
            .hasPathSatisfying("$.data.petId", v -> v.assertThat().isEqualTo("5"))
            .hasPathSatisfying("$.data.medicineId", v -> v.assertThat().isEqualTo("3"))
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

    @Covers({"123:AC-2", "123:AC-8"})
    @Test
    void 며칠마다의_처방을_끝나는_날_없이_걸면_응답에_날수만_있고_요일과_날짜와_끝나는_날이_없다() {
        given(prescriptionService.prescribe(anyLong(), anyLong(), anyLong(), any())).willReturn(
            PrescriptionWithDoseTimes.of(
                PrescriptionFixture.prescription()
                    .id(10L)
                    .repeatRule(new RepeatRule(RepeatType.EVERY_N_DAYS, null, 3, null))
                    .startDate(START_DATE)
                    .create(),
                List.of(new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE))
            )
        );

        assertThat(prescribe("""
            {
              "medicineId": "3",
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
            .doesNotHavePath("$.data.weekdays")
            .doesNotHavePath("$.data.dayOfMonth")
            .doesNotHavePath("$.data.endDate");
    }

    @Covers("123:AC-10")
    @Test
    void 반려동물에게_같은_약의_진행_중인_처방이_있으면_이미_있다고_거절한다() {
        given(prescriptionService.prescribe(anyLong(), anyLong(), anyLong(), any()))
            .willThrow(new CustomException(ErrorCode.PRESCRIPTION_ALREADY_ACTIVE));

        assertThat(prescribe(dailyBody()))
            .apply(print())
            .hasStatus(HttpStatus.CONFLICT)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("ERROR"))
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("PRESCRIPTION_ALREADY_ACTIVE"))
            .hasPathSatisfying(
                "$.error.message",
                v -> v.assertThat().isEqualTo("이 반려동물에게 같은 약의 처방이 이미 있습니다.")
            );
    }

    @Covers("123:AC-15")
    @Test
    void 반복_방식이_정한_값이_아닌_처방은_반복_방식을_알려_주고_거절한다() {
        assertRejectedWithField(dailyBody().replace("\"DAILY\"", "\"YEARLY\""), "repeatType");
    }

    @Covers("123:AC-15")
    @Test
    void 요일이_정한_값이_아닌_처방은_요일을_알려_주고_거절한다() {
        var body = dailyBody().replace("\"DAILY\"", "\"WEEKDAYS\", \"weekdays\": [\"MON\"]");

        assertRejectedWithField(body, "weekdays");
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
            { "prescriptionId": "10" }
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
        assertRejectedWithField(endPrescription("{}"), "prescriptionId");
    }

    private void assertRejectedWithField(String body, String field) {
        assertRejectedWithField(prescribe(body), field);
    }

    private void assertRejectedWithField(MvcTestResult result, String field) {
        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"))
            .hasPathSatisfying("$.error.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.error.data[0].field", v -> v.assertThat().isEqualTo(field))
            .hasPathSatisfying("$.error.data[0].reason", v -> v.assertThat().asString().isNotBlank());
        verifyNoInteractions(prescriptionService);
    }

    private String dailyBody() {
        return """
            {
              "medicineId": "3",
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
