package com.yakmeogeotgae.medication.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.medication.application.MedicineService;
import com.yakmeogeotgae.medication.domain.DoseUnit;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.input.NewMedicine;
import com.yakmeogeotgae.medication.input.UpdateMedicine;
import com.yakmeogeotgae.medication.presentation.dto.MedicineRegisterRequest;
import com.yakmeogeotgae.medication.presentation.dto.MedicineUpdateRequest;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

@ControllerSliceTest(MedicineController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class MedicineControllerTest {

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private MedicineService medicineService;

    @Covers("121:AC-1")
    @Test
    void 약을_등록하면_경로의_가족과_보낸_값을_넘기고_등록한_약이_돌아온다() {
        given(medicineService.registerMedicine(7L, 3L, NewMedicine.of("아포퀠 5.4mg", DoseUnit.TABLET, "밥 먹고 먹이기")))
            .willReturn(medicine(1L, "아포퀠 5.4mg", DoseUnit.TABLET, "밥 먹고 먹이기"));

        var request = new MedicineRegisterRequest("아포퀠 5.4mg", DoseUnit.TABLET, "밥 먹고 먹이기");

        assertThat(register(objectMapper.writeValueAsString(request)))
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("아포퀠 5.4mg"))
            .hasPathSatisfying("$.data.unit", v -> v.assertThat().isEqualTo("TABLET"))
            .hasPathSatisfying("$.data.memo", v -> v.assertThat().isEqualTo("밥 먹고 먹이기"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("121:AC-2")
    @Test
    void 메모_없이_약을_등록하면_응답에_메모가_없다() {
        given(medicineService.registerMedicine(7L, 3L, NewMedicine.of("아포퀠", DoseUnit.TABLET, null)))
            .willReturn(medicine(1L, "아포퀠", DoseUnit.TABLET, null));

        assertThat(register("{\"name\": \"아포퀠\", \"unit\": \"TABLET\"}"))
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("1"))
            .doesNotHavePath("$.data.memo");
    }

    @Covers("121:AC-7")
    @Test
    void 단위가_정한_값이_아닌_등록은_단위를_알려_주고_거절한다() {
        MvcTestResult result = register("{\"name\": \"아포퀠\", \"unit\": \"GRAM\"}");

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"))
            .hasPathSatisfying("$.error.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.error.data[0].field", v -> v.assertThat().isEqualTo("unit"))
            .hasPathSatisfying("$.error.data[0].reason", v -> v.assertThat().asString().isNotBlank());
        verifyNoInteractions(medicineService);
    }

    @Covers("121:AC-8")
    @Test
    void 같은_이름의_약이_있으면_이름이_겹친다고_거절한다() {
        given(medicineService.registerMedicine(7L, 3L, NewMedicine.of("아포퀠", DoseUnit.TABLET, null)))
            .willThrow(new CustomException(ErrorCode.MEDICINE_NAME_DUPLICATED));

        var request = new MedicineRegisterRequest("아포퀠", DoseUnit.TABLET, null);

        assertThat(register(objectMapper.writeValueAsString(request)))
            .apply(print())
            .hasStatus(HttpStatus.CONFLICT)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("ERROR"))
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("MEDICINE_NAME_DUPLICATED"))
            .hasPathSatisfying("$.error.message", v -> v.assertThat().isEqualTo("같은 이름의 약이 이미 있습니다."));
    }

    @Covers("122:AC-1")
    @Test
    void 약_목록을_보면_경로의_가족의_약이_돌아오고_메모가_없는_약에는_메모가_없다() {
        given(medicineService.findMedicines(7L, 3L)).willReturn(
            List.of(
                medicine(1L, "아포퀠 5.4mg", DoseUnit.TABLET, "밥 먹고 먹이기"),
                medicine(2L, "심장약", DoseUnit.ML, null)
            )
        );

        assertThat(findMedicines())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(2))
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data[0].name", v -> v.assertThat().isEqualTo("아포퀠 5.4mg"))
            .hasPathSatisfying("$.data[0].unit", v -> v.assertThat().isEqualTo("TABLET"))
            .hasPathSatisfying("$.data[0].memo", v -> v.assertThat().isEqualTo("밥 먹고 먹이기"))
            .hasPathSatisfying("$.data[1].id", v -> v.assertThat().isEqualTo("2"))
            .hasPathSatisfying("$.data[1].name", v -> v.assertThat().isEqualTo("심장약"))
            .hasPathSatisfying("$.data[1].unit", v -> v.assertThat().isEqualTo("ML"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull())
            .doesNotHavePath("$.data[1].memo");
    }

    @Covers("122:AC-2")
    @Test
    void 약이_없는_가족의_약_목록을_보면_빈_목록이_돌아온다() {
        given(medicineService.findMedicines(7L, 3L)).willReturn(List.of());

        assertThat(findMedicines())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .extractingPath("$.data")
            .asArray()
            .isEmpty();
    }

    private MvcTestResult findMedicines() {
        return mvcTester.get()
            .uri("/v1/families/3/medicines")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();
    }

    @Covers("129:AC-1")
    @Test
    void 약을_수정하면_경로의_가족과_약과_보낸_값을_넘기고_수정한_약이_돌아온다() {
        given(medicineService.updateMedicine(7L, 3L, UpdateMedicine.of(1L, "심장약", DoseUnit.ML, "밥 먹고 먹이기")))
            .willReturn(medicine(1L, "심장약", DoseUnit.ML, "밥 먹고 먹이기"));

        var request = new MedicineUpdateRequest("심장약", DoseUnit.ML, "밥 먹고 먹이기");

        assertThat(update(objectMapper.writeValueAsString(request)))
            .apply(print())
            .hasStatusOk()
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("심장약"))
            .hasPathSatisfying("$.data.unit", v -> v.assertThat().isEqualTo("ML"))
            .hasPathSatisfying("$.data.memo", v -> v.assertThat().isEqualTo("밥 먹고 먹이기"));
    }

    @Covers("129:AC-2")
    @Test
    void 메모_없이_약을_수정하면_메모를_비워_넘기고_응답에_메모가_없다() {
        given(medicineService.updateMedicine(7L, 3L, UpdateMedicine.of(1L, "심장약", DoseUnit.TABLET, null)))
            .willReturn(medicine(1L, "심장약", DoseUnit.TABLET, null));

        assertThat(update("{\"name\": \"심장약\", \"unit\": \"TABLET\"}"))
            .apply(print())
            .hasStatusOk()
            .bodyJson()
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("1"))
            .doesNotHavePath("$.data.memo");
    }

    @Covers("129:AC-7")
    @Test
    void 단위_없는_수정은_단위를_알려_주고_거절한다() {
        MvcTestResult result = update("{\"name\": \"심장약\"}");

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"))
            .hasPathSatisfying("$.error.data[0].field", v -> v.assertThat().isEqualTo("unit"));
        verifyNoInteractions(medicineService);
    }

    @Covers("129:AC-4")
    @Test
    void 처방한_적이_있는_약의_이름이나_단위를_바꾸면_바꿀_수_없다고_거절한다() {
        given(medicineService.updateMedicine(7L, 3L, UpdateMedicine.of(1L, "신장약", DoseUnit.TABLET, null)))
            .willThrow(new CustomException(ErrorCode.MEDICINE_ALREADY_PRESCRIBED));

        var request = new MedicineUpdateRequest("신장약", DoseUnit.TABLET, null);

        assertThat(update(objectMapper.writeValueAsString(request)))
            .apply(print())
            .hasStatus(HttpStatus.CONFLICT)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("MEDICINE_ALREADY_PRESCRIBED"))
            .hasPathSatisfying(
                "$.error.message",
                v -> v.assertThat().isEqualTo("처방한 적이 있는 약은 삭제하거나 이름과 단위를 바꿀 수 없습니다.")
            );
    }

    @Covers("130:AC-1")
    @Test
    void 약을_삭제하면_경로의_가족과_약을_넘긴다() {
        assertThat(
            mvcTester.delete()
                .uri("/v1/families/3/medicines/1")
                .with(accessTokenOf(tokenIssuer, 7L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull());
        verify(medicineService).deleteMedicine(7L, 3L, 1L);
    }

    private MvcTestResult update(String body) {
        return mvcTester.put()
            .uri("/v1/families/3/medicines/1")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private MvcTestResult register(String body) {
        return mvcTester.post()
            .uri("/v1/families/3/medicines")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private Medicine medicine(Long id, String name, DoseUnit unit, String memo) {
        return MedicineFixture.medicine()
            .id(id)
            .familyId(3L)
            .name(name)
            .unit(unit)
            .memo(memo)
            .create();
    }

}
