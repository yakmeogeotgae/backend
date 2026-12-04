package archfixture.allowed.order.presentation.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record OrderResponse(
    @Schema(description = "품목")
    Item item
) {

    public static OrderResponse from(Item item) {
        return OrderResponse.builder()
            .item(item)
            .build();
    }

    @Builder(access = AccessLevel.PRIVATE)
    public record Item(
        @Schema(description = "품목 이름", example = "사료")
        String name
    ) {

        public static Item from(String name) {
            return Item.builder()
                .name(name)
                .build();
        }

    }

}
