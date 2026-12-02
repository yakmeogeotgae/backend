package archfixture.allowed.order.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record OrderCreateRequest(
    @Schema(description = "이름", example = "홍길동")
    String name
) {

    public record Item(
        @Schema(description = "품목 이름", example = "사료")
        String name
    ) {

    }

}
