package com.yakmeogeotgae.shared.logging;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.shared.ControllerSliceTest;
import com.yakmeogeotgae.shared.response.ApiResponse;
import java.util.List;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.MDC;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@ExtendWith(OutputCaptureExtension.class)
@ControllerSliceTest(MdcFilterTest.SampleController.class)
@Import(MdcFilterTest.SampleController.class)
@RequiredArgsConstructor
class MdcFilterTest {

    /** 추적 id는 앱 이름과 스레드 이름의 다음 칸에 보인다. */
    private static final Pattern SAMPLE_LOG = Pattern
        .compile("--- \\[[^\\[\\]]*] \\[[^\\[\\]]*] \\[([^\\[\\]]+)] \\S+ +: \\[SampleController]");

    private final MockMvcTester mvcTester;

    @Test
    void 요청_하나가_남긴_로그에는_같은_추적_id가_보인다(CapturedOutput output) {
        mvcTester.get().uri("/api/v1/samples/logs").exchange();

        var traceIds = traceIdsIn(output);
        assertThat(traceIds).hasSize(2).doesNotContain("SYSTEM");
        assertThat(traceIds.getFirst()).isEqualTo(traceIds.getLast());
    }

    @Test
    void 같은_스레드가_차례로_처리한_두_요청의_추적_id는_다르고_스레드에_남지_않는다(CapturedOutput output) {
        mvcTester.get().uri("/api/v1/samples/logs").exchange();
        mvcTester.get().uri("/api/v1/samples/logs").exchange();

        assertThat(traceIdsIn(output).stream().distinct()).hasSize(2);
        assertThat(MDC.get("traceId")).isNull();
    }

    @Test
    void 요청을_처리하며_넣고_지우지_않은_값도_스레드에_남지_않는다() {
        mvcTester.get().uri("/api/v1/samples/mdc").exchange();

        assertThat(MDC.get("leftover")).isNull();
    }

    private static List<String> traceIdsIn(CapturedOutput output) {
        return SAMPLE_LOG.matcher(output.getOut())
            .results()
            .map(result -> result.group(1))
            .toList();
    }

    @Slf4j
    @RestController
    @RequestMapping("/api/v1")
    static class SampleController {

        @GetMapping("/samples/logs")
        ApiResponse<Void> writeLogs() {
            log.info("[SampleController] 시작");
            log.info("[SampleController] 끝");

            return ApiResponse.success();
        }

        @GetMapping("/samples/mdc")
        ApiResponse<Void> leaveMdc() {
            MDC.put("leftover", "value");

            return ApiResponse.success();
        }

    }

}
