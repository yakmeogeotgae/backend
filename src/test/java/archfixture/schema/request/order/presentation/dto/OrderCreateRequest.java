package archfixture.schema.request.order.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;

public record OrderCreateRequest(
    @Schema(description = "상품 id", example = "1")
    Long productId,

    int quantity
) {

}
