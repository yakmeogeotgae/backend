package archfixture.requestdomainenum.order.presentation.dto;

import archfixture.requestdomainenum.order.domain.OrderStatus;

public record OrderCreateRequest(OrderStatus status) {

}
