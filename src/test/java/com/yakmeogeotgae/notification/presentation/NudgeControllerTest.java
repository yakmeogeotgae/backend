package com.yakmeogeotgae.notification.presentation;

import static com.yakmeogeotgae.shared.BearerTokens.accessTokenOf;
import static com.yakmeogeotgae.shared.Rejections.assertRejectedField;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;

import com.yakmeogeotgae.auth.implement.TokenIssuer;
import com.yakmeogeotgae.notification.application.NudgeService;
import com.yakmeogeotgae.notification.domain.NudgePhrase;
import com.yakmeogeotgae.notification.dto.command.NewNudge;
import com.yakmeogeotgae.notification.dto.request.NudgeSendRequest;
import com.yakmeogeotgae.notification.dto.result.WaitingReceiver;
import com.yakmeogeotgae.shared.ControllerSliceSecurity;
import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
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

@ControllerSliceTest(NudgeController.class)
@Import(ControllerSliceSecurity.class)
@RequiredArgsConstructor
class NudgeControllerTest {

    private final MockMvcTester mvcTester;

    private final ObjectMapper objectMapper;

    private final TokenIssuer tokenIssuer;

    @MockitoBean
    private NudgeService nudgeService;

    @Covers("196:AC-1")
    @Test
    void 잔소리를_보내면_경로의_가족과_복용과_겹친_회원을_뺀_받는_사람들과_문구를_넘기고_데이터_없이_성공한다() {
        var request = new NudgeSendRequest(List.of(5L, 6L, 5L), NudgePhrase.TAKE_CARE);

        assertThat(sendNudge(objectMapper.writeValueAsString(request)))
            .apply(print())
            .hasStatus(HttpStatus.CREATED)
            .bodyJson()
            .hasPathSatisfying("$.result", v -> v.assertThat().isEqualTo("SUCCESS"))
            .hasPathSatisfying("$.data", v -> v.assertThat().isNull());
        verify(nudgeService).sendNudge(7L, 1L, 41L, NewNudge.of(List.of(5L, 6L), NudgePhrase.TAKE_CARE));
    }

    @Covers({"196:AC-15", "196:AC-23"})
    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
        { "phrase": "TAKE_CARE" }                       | receiverIds
        { "receiverIds": [], "phrase": "TAKE_CARE" }    | receiverIds
        { "receiverIds": [null], "phrase": "TAKE_CARE" } | receiverIds[0]
        { "receiverIds": [5] }                          | phrase
        { "receiverIds": [5], "phrase": "HURRY_UP" }    | phrase
        """)
    void 받는_사람이나_문구_없이_또는_정하지_않은_문구로_보내면_그_필드를_알려_주고_거절한다(String body, String field) {
        assertRejectedField(sendNudge(body), field, nudgeService);
    }

    @Covers("196:AC-17")
    @Test
    void 대기_중인_구성원에게_보내면_그_구성원과_다시_보낼_수_있는_시각을_알려_준다() {
        var father = new WaitingReceiver(5L, "아빠", LocalDateTime.of(2026, 12, 17, 8, 15));
        willThrow(CustomException.withData(ErrorCode.NUDGE_RECEIVER_WAITING, List.of(father)))
            .given(nudgeService)
            .sendNudge(7L, 1L, 41L, NewNudge.of(List.of(5L), NudgePhrase.TAKE_CARE));

        assertThat(sendNudge("{ \"receiverIds\": [5], \"phrase\": \"TAKE_CARE\" }"))
            .apply(print())
            .hasStatus(HttpStatus.TOO_MANY_REQUESTS)
            .bodyJson()
            .hasPathSatisfying("$.error.code", v -> v.assertThat().isEqualTo("NUDGE_RECEIVER_WAITING"))
            .hasPathSatisfying("$.error.data.length()", v -> v.assertThat().isEqualTo(1))
            .hasPathSatisfying("$.error.data[0].memberId", v -> v.assertThat().isEqualTo(5))
            .hasPathSatisfying("$.error.data[0].nickname", v -> v.assertThat().isEqualTo("아빠"))
            .hasPathSatisfying("$.error.data[0].availableAt", v -> v.assertThat().isEqualTo("2026-12-17T08:15:00"));
    }

    private MvcTestResult sendNudge(String body) {
        return mvcTester.post()
            .uri("/v1/families/1/doses/41/nudges")
            .with(accessTokenOf(tokenIssuer, 7L))
            .contentType(MediaType.APPLICATION_JSON)
            .content(body)
            .exchange();
    }

}
