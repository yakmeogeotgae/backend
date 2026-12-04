package com.yakmeogeotgae.family.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.family.application.FamilyService;
import com.yakmeogeotgae.family.application.dto.RenameFamily;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.presentation.dto.FamilyRenameRequest;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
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
import tools.jackson.databind.ObjectMapper;

@ControllerSliceTest(FamilyController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class FamilyControllerManageTest {

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private FamilyService familyService;

    @Covers("64:AC-1")
    @Test
    void 가족_이름을_바꾸면_경로의_가족과_보낸_이름을_넘기고_바꾼_가족이_돌아온다() {
        var renamed = FamilyFixture.family()
            .id(1L)
            .name("본가")
            .leaderId(7L)
            .create();
        given(familyService.renameFamily(7L, RenameFamily.of(1L, "본가"))).willReturn(renamed);

        var request = new FamilyRenameRequest("본가");

        MvcTestResult result = rename(objectMapper.writeValueAsString(request));

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("본가"))
            .hasPathSatisfying("$.data.leader", v -> v.assertThat().isEqualTo(true))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("64:AC-2")
    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\": null}"})
    void 이름이_없는_가족_이름_변경은_서비스를_부르지_않고_거절한다(String body) {
        MvcTestResult result = rename(body);

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("DEFAULT_VALIDATION_FAILED"))
            .hasPathSatisfying("$.error.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.error.data[0].field", v -> v.assertThat().isEqualTo("name"))
            .hasPathSatisfying("$.error.data[0].reason", v -> v.assertThat().asString().isNotBlank());
        verifyNoInteractions(familyService);
    }

    @Covers("64:AC-5")
    @Test
    void 가족을_삭제하면_경로의_가족과_토큰의_회원을_넘기고_데이터_없이_성공한다() {
        MvcTestResult result = mvcTester.delete()
            .uri("/v1/families/1")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
        verify(familyService).deleteFamily(7L, 1L);
    }

    private MvcTestResult rename(String body) {
        return mvcTester.patch()
            .uri("/v1/families/1")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

}
