package archfixture.requestdomainnested.order.presentation.dto;

import archfixture.requestdomainnested.order.domain.Order;

public record OrderCreateRequest(String name) {

    public record Item(Order order) {

    }

}
