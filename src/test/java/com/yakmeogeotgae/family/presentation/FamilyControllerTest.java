package com.yakmeogeotgae.family.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.family.application.FamilyService;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.dto.command.NewFamily;
import com.yakmeogeotgae.family.dto.request.FamilyCreateRequest;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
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

@ControllerSliceTest(FamilyController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class FamilyControllerTest {

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private FamilyService familyService;

    @Covers({"58:AC-1", "159:AC-2"})
    @Test
    void 가족을_만들면_보낸_이름을_넘기고_만든_가족이_가족장_표시와_함께_돌아온다() {
        given(familyService.createFamily(7L, NewFamily.from("우리 가족")))
            .willReturn(family(1L, "우리 가족", 7L));

        var request = new FamilyCreateRequest("우리 가족");

        MvcTestResult result = create(objectMapper.writeValueAsString(request));

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data.leader", v -> v.assertThat().isEqualTo(true))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers({"58:AC-8", "159:AC-2"})
    @Test
    void 내_가족_목록은_토큰의_회원의_가족과_가족마다_가족장인지가_돌아온다() {
        given(familyService.findFamilies(7L))
            .willReturn(List.of(family(1L, "우리 가족", 7L), family(2L, "본가", 8L)));

        assertThat(findFamilies())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(2))
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.data[0].name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data[0].leader", v -> v.assertThat().isEqualTo(true))
            .hasPathSatisfying("$.data[1].id", v -> v.assertThat().isEqualTo(2))
            .hasPathSatisfying("$.data[1].name", v -> v.assertThat().isEqualTo("본가"))
            .hasPathSatisfying("$.data[1].leader", v -> v.assertThat().isEqualTo(false))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    private MvcTestResult create(String body) {
        return mvcTester.post()
            .uri("/api/v1/families")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private MvcTestResult findFamilies() {
        return mvcTester.get()
            .uri("/api/v1/families")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();
    }

    private Family family(Long id, String name, Long leaderId) {
        return FamilyFixture.family()
            .id(id)
            .name(name)
            .leaderId(leaderId)
            .create();
    }

}
