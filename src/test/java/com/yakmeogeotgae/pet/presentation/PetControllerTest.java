package com.yakmeogeotgae.pet.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.pet.application.PetService;
import com.yakmeogeotgae.pet.application.dto.NewPet;
import com.yakmeogeotgae.pet.application.dto.UpdatePet;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetIcon;
import com.yakmeogeotgae.pet.domain.PetType;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.presentation.dto.PetRegisterRequest;
import com.yakmeogeotgae.pet.presentation.dto.PetSendToStarRequest;
import com.yakmeogeotgae.pet.presentation.dto.PetUpdateRequest;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import tools.jackson.databind.ObjectMapper;

@ControllerSliceTest(PetController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class PetControllerTest {

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private PetService petService;

    @Covers("107:AC-1")
    @Test
    void 반려동물을_등록하면_경로의_가족과_보낸_값을_넘기고_등록한_반려동물이_돌아온다() {
        given(petService.registerPet(7L, NewPet.of(3L, PetType.DOG, "보리", PetIcon.ICON_1)))
            .willReturn(pet(1L, PetType.DOG, "보리", PetIcon.ICON_1));

        var request = new PetRegisterRequest(PetType.DOG, "보리", PetIcon.ICON_1);

        MvcTestResult result = register(objectMapper.writeValueAsString(request));

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data.type", v -> v.assertThat().isEqualTo("DOG"))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("보리"))
            .hasPathSatisfying("$.data.icon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("107:AC-3")
    @Test
    void 이름이_31자인_반려동물_등록은_서비스를_부르지_않고_거절한다() {
        MvcTestResult result = register(
            "{\"type\": \"DOG\", \"name\": \"" + "가".repeat(31) + "\", \"icon\": \"ICON_1\"}"
        );

        assertRejected(result, "name");
    }

    @Covers("107:AC-4")
    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '\'', value = {
        "{\"type\": \"BIRD\", \"name\": \"보리\", \"icon\": \"ICON_1\"}; type",
        "{\"type\": \"DOG\", \"name\": \"보리\", \"icon\": \"ICON_9\"}; icon"})
    void 종류나_아이콘이_준비된_값이_아닌_등록은_어긋난_필드를_알려_주고_거절한다(String body, String field) {
        MvcTestResult result = register(body);

        assertRejected(result, field);
    }

    @Covers("107:AC-5")
    @Test
    void 같은_이름의_반려동물이_있으면_이름이_겹친다고_거절한다() {
        given(petService.registerPet(7L, NewPet.of(3L, PetType.DOG, "보리", PetIcon.ICON_1)))
            .willThrow(new CustomException(ErrorCode.PET_NAME_DUPLICATED));

        var request = new PetRegisterRequest(PetType.DOG, "보리", PetIcon.ICON_1);

        assertThat(register(objectMapper.writeValueAsString(request)))
            .apply(print())
            .hasStatus(HttpStatus.CONFLICT)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("ERROR"))
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("PET_NAME_DUPLICATED"))
            .hasPathSatisfying("$.error.message", v -> v.assertThat().isEqualTo("같은 이름의 반려동물이 이미 있습니다."));
    }

    @Covers("107:AC-7")
    @Test
    void 반려동물_목록은_경로의_가족과_토큰의_회원을_넘기고_반려동물마다_종류와_이름과_아이콘이_돌아온다() {
        given(petService.findPets(7L, 3L)).willReturn(
            List.of(
                pet(1L, PetType.DOG, "보리", PetIcon.ICON_1),
                pet(2L, PetType.CAT, "나비", PetIcon.ICON_2)
            )
        );

        assertThat(findPets())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(2))
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data[0].type", v -> v.assertThat().isEqualTo("DOG"))
            .hasPathSatisfying("$.data[0].name", v -> v.assertThat().isEqualTo("보리"))
            .hasPathSatisfying("$.data[0].icon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.data[1].id", v -> v.assertThat().isEqualTo("2"))
            .hasPathSatisfying("$.data[1].type", v -> v.assertThat().isEqualTo("CAT"))
            .hasPathSatisfying("$.data[1].name", v -> v.assertThat().isEqualTo("나비"))
            .hasPathSatisfying("$.data[1].icon", v -> v.assertThat().isEqualTo("ICON_2"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("107:AC-8")
    @Test
    void 반려동물이_없는_가족의_목록은_빈_목록이_돌아온다() {
        given(petService.findPets(7L, 3L)).willReturn(List.of());

        assertThat(findPets())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(0))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("108:AC-1")
    @Test
    void 반려동물의_정보를_수정하면_경로의_가족과_반려동물과_보낸_값을_넘기고_수정한_반려동물이_돌아온다() {
        given(petService.updatePet(7L, UpdatePet.of(3L, 1L, PetType.CAT, "나비", PetIcon.ICON_2)))
            .willReturn(pet(1L, PetType.CAT, "나비", PetIcon.ICON_2));

        var request = new PetUpdateRequest(PetType.CAT, "나비", PetIcon.ICON_2);

        assertThat(update(objectMapper.writeValueAsString(request)))
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data.type", v -> v.assertThat().isEqualTo("CAT"))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("나비"))
            .hasPathSatisfying("$.data.icon", v -> v.assertThat().isEqualTo("ICON_2"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("108:AC-3")
    @Test
    void 이름이_31자인_정보_수정은_서비스를_부르지_않고_거절한다() {
        MvcTestResult result = update(
            "{\"type\": \"DOG\", \"name\": \"" + "가".repeat(31) + "\", \"icon\": \"ICON_1\"}"
        );

        assertRejected(result, "name");
    }

    @Covers("108:AC-3")
    @ParameterizedTest
    @CsvSource(delimiter = ';', quoteCharacter = '\'', value = {
        "{\"type\": \"BIRD\", \"name\": \"보리\", \"icon\": \"ICON_1\"}; type",
        "{\"type\": \"DOG\", \"name\": \"보리\", \"icon\": \"ICON_9\"}; icon"})
    void 종류나_아이콘이_준비된_값이_아닌_정보_수정은_어긋난_필드를_알려_주고_거절한다(String body, String field) {
        MvcTestResult result = update(body);

        assertRejected(result, field);
    }

    @Covers("108:AC-5")
    @Test
    void 반려동물을_삭제하면_토큰의_회원과_경로의_가족과_반려동물을_넘기고_데이터_없이_성공한다() {
        assertThat(
            mvcTester.delete()
                .uri("/v1/families/3/pets/1")
                .with(accessTokenOf(tokenIssuer, 7L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(petService).deletePet(7L, 3L, 1L);
    }

    @Covers("109:AC-1")
    @Test
    void 반려동물을_별로_보내면_토큰의_회원과_경로의_가족과_보낸_반려동물을_넘기고_별로_보낸_반려동물이_돌아온다() {
        given(petService.sendPetToStar(7L, 3L, 1L)).willReturn(pet(1L, PetType.DOG, "보리", PetIcon.ICON_1));

        var request = new PetSendToStarRequest(1L);

        assertThat(
            mvcTester.post()
                .uri("/v1/families/3/star-pets")
                .with(accessTokenOf(tokenIssuer, 7L))
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(request))
        )
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data.type", v -> v.assertThat().isEqualTo("DOG"))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("보리"))
            .hasPathSatisfying("$.data.icon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("109:AC-2")
    @Test
    void 별로_보낸_반려동물_목록은_토큰의_회원과_경로의_가족을_넘기고_반려동물마다_종류와_이름과_아이콘이_돌아온다() {
        given(petService.findStarPets(7L, 3L)).willReturn(List.of(pet(1L, PetType.DOG, "보리", PetIcon.ICON_1)));

        assertThat(
            mvcTester.get()
                .uri("/v1/families/3/star-pets")
                .with(accessTokenOf(tokenIssuer, 7L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data[0].type", v -> v.assertThat().isEqualTo("DOG"))
            .hasPathSatisfying("$.data[0].name", v -> v.assertThat().isEqualTo("보리"))
            .hasPathSatisfying("$.data[0].icon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("109:AC-4")
    @Test
    void 별로_보낸_반려동물을_되돌리면_토큰의_회원과_경로의_가족과_반려동물을_넘기고_데이터_없이_성공한다() {
        assertThat(
            mvcTester.delete()
                .uri("/v1/families/3/star-pets/1")
                .with(accessTokenOf(tokenIssuer, 7L))
        )
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(petService).bringPetBack(7L, 3L, 1L);
    }

    private MvcTestResult update(String body) {
        return mvcTester.patch()
            .uri("/v1/families/3/pets/1")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private MvcTestResult register(String body) {
        return mvcTester.post()
            .uri("/v1/families/3/pets")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private MvcTestResult findPets() {
        return mvcTester.get()
            .uri("/v1/families/3/pets")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();
    }

    private void assertRejected(MvcTestResult result, String field) {
        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"))
            .hasPathSatisfying("$.error.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.error.data[0].field", v -> v.assertThat().isEqualTo(field))
            .hasPathSatisfying("$.error.data[0].reason", v -> v.assertThat().asString().isNotBlank());
        verifyNoInteractions(petService);
    }

    private Pet pet(Long id, PetType type, String name, PetIcon icon) {
        return PetFixture.pet()
            .id(id)
            .familyId(3L)
            .type(type)
            .name(name)
            .icon(icon)
            .create();
    }

}
