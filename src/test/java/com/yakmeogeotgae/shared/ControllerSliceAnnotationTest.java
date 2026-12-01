package com.yakmeogeotgae.shared;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

/** 표현 계층 테스트의 어노테이션이 웹 계층을 띄우는지 확인한다. */
@ControllerSliceTest
class ControllerSliceAnnotationTest {

    private final MockMvcTester mockMvc;

    ControllerSliceAnnotationTest(MockMvcTester mockMvc) {
        this.mockMvc = mockMvc;
    }

    @Covers("AC-8")
    @Test
    void 없는_경로를_요청하면_찾을_수_없다고_응답한다() {
        assertThat(mockMvc.get().uri("/v1/unknown")).hasStatus(404);
    }

}
