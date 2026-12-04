package archfixture.allowed.order.application.dto;

import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record NewOrder(NewOrderLine line) {

    public static NewOrder from(NewOrderLine line) {
        return NewOrder.builder()
            .line(line)
            .build();
    }

}
