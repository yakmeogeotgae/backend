package archfixture.builder.nested.order.presentation.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record OrderResponse(Item item) {

    public record Item(String name) {

    }

}
