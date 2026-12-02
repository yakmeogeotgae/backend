package archfixture.schema.nested.order.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record OrderResponse(
    @Schema(description = "주문 id", example = "1")
    Long id,

    ReceiverResponse receiver
) {

    public record ReceiverResponse(
        @Schema(description = "받는 사람 이름", example = "홍길동")
        String name,

        String phone
    ) {

    }

}
