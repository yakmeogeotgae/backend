package archfixture.controllerswagger.parameterlevel.order.presentation;

import io.swagger.v3.oas.annotations.Parameter;

public class OrderController {

    public void find(@Parameter(description = "주문 id") Long orderId) {
    }

}
