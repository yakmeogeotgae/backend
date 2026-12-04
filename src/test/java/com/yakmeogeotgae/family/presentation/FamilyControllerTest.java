package com.yakmeogeotgae.family.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.family.application.FamilyService;
import com.yakmeogeotgae.family.application.dto.FamilyWithMembers;
import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.presentation.dto.FamilyCreateRequest;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import java.util.List;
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
class FamilyControllerTest {

    private final MockMvcTester mvcTester;
    private final ObjectMapper objectMapper;
    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private FamilyService familyService;

    @Covers("58:AC-1")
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
            .hasPathSatisfying("$.data.id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data.name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data.leader", v -> v.assertThat().isEqualTo(true))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("58:AC-3")
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 이름이_0자나_31자인_가족_만들기는_서비스를_부르지_않고_거절한다(String name) {
        MvcTestResult result = create("{\"name\": \"%s\"}".formatted(name));

        assertRejected(result);
    }

    @Covers("58:AC-4")
    @Test
    void 이름에_받지_않는_문자가_있는_가족_만들기는_서비스를_부르지_않고_거절한다() {
        MvcTestResult result = create("{\"name\": \"우리집!\"}");

        assertRejected(result);
    }

    @Covers("58:AC-5")
    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"name\": null}"})
    void 이름이_없거나_null인_가족_만들기는_서비스를_부르지_않고_거절한다(String body) {
        MvcTestResult result = create(body);

        assertRejected(result);
    }

    @Covers("58:AC-8")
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
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo("1"))
            .hasPathSatisfying("$.data[0].name", v -> v.assertThat().isEqualTo("우리 가족"))
            .hasPathSatisfying("$.data[0].leader", v -> v.assertThat().isEqualTo(true))
            .hasPathSatisfying("$.data[1].id", v -> v.assertThat().isEqualTo("2"))
            .hasPathSatisfying("$.data[1].name", v -> v.assertThat().isEqualTo("본가"))
            .hasPathSatisfying("$.data[1].leader", v -> v.assertThat().isEqualTo(false))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("58:AC-10")
    @Test
    void 속한_가족이_없으면_빈_목록이_돌아온다() {
        given(familyService.findFamilies(7L)).willReturn(List.of());

        assertThat(findFamilies())
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().asArray().isEmpty())
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    @Covers("59:AC-1")
    @Test
    void 구성원_목록은_경로의_가족과_토큰의_회원을_넘기고_구성원마다_닉네임과_프로필_아이콘과_가족장인지가_돌아온다() {
        Family family = family(3L, "우리 가족", 7L);
        var members = List.of(
            member(7L, "콩이 누나", ProfileIcon.ICON_1),
            member(8L, "콩이 형", ProfileIcon.ICON_2)
        );
        given(familyService.findMembers(7L, 3L)).willReturn(FamilyWithMembers.of(family, members));

        MvcTestResult result = mvcTester.get()
            .uri("/v1/families/3/members")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();

        assertThat(result)
            .apply(print())
            .hasStatus(HttpStatus.OK)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data.length()", v -> v.assertThat().isEqualTo(2))
            .hasPathSatisfying("$.data[0].id", v -> v.assertThat().isEqualTo("7"))
            .hasPathSatisfying("$.data[0].nickname", v -> v.assertThat().isEqualTo("콩이 누나"))
            .hasPathSatisfying("$.data[0].profileIcon", v -> v.assertThat().isEqualTo("ICON_1"))
            .hasPathSatisfying("$.data[0].leader", v -> v.assertThat().isEqualTo(true))
            .hasPathSatisfying("$.data[1].id", v -> v.assertThat().isEqualTo("8"))
            .hasPathSatisfying("$.data[1].nickname", v -> v.assertThat().isEqualTo("콩이 형"))
            .hasPathSatisfying("$.data[1].profileIcon", v -> v.assertThat().isEqualTo("ICON_2"))
            .hasPathSatisfying("$.data[1].leader", v -> v.assertThat().isEqualTo(false))
            .hasPathSatisfying("$.error", v -> v.assertThat().isNull());
    }

    private MvcTestResult create(String body) {
        return mvcTester.post()
            .uri("/v1/families")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

    private MvcTestResult findFamilies() {
        return mvcTester.get()
            .uri("/v1/families")
            .with(accessTokenOf(tokenIssuer, 7L))
            .exchange();
    }

    private void assertRejected(MvcTestResult result) {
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

    private Member member(Long id, String nickname, ProfileIcon profileIcon) {
        return MemberFixture.member()
            .id(id)
            .nickname(nickname)
            .profileIcon(profileIcon)
            .create();
    }

    private Family family(Long id, String name, Long leaderId) {
        return FamilyFixture.family()
            .id(id)
            .name(name)
            .leaderId(leaderId)
            .create();
    }

}
