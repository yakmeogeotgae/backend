package archfixture.allowed.order.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewOrderLine(String name) {

    public static NewOrderLine from(String name) {
        return NewOrderLine.builder()
            .name(name)
            .build();
    }

}
