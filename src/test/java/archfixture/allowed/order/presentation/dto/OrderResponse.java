package archfixture.allowed.order.presentation.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record OrderResponse(Item item) {

    public static OrderResponse from(Item item) {
        return OrderResponse.builder().item(item).build();
    }

    @Builder(access = AccessLevel.PRIVATE)
    public record Item(String name) {

        public static Item from(String name) {
            return Item.builder().name(name).build();
        }

    }

}
