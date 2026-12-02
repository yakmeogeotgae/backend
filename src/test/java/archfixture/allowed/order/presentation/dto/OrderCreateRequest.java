package archfixture.allowed.order.presentation.dto;

public record OrderCreateRequest(String name) {

    public record Item(String name) {

    }

}
