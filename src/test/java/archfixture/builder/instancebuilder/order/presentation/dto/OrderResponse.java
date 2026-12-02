package archfixture.builder.instancebuilder.order.presentation.dto;

public record OrderResponse(String name) {

    private OrderResponse builder() {
        return this;
    }

}
