package archfixture.allowed.order.presentation;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "Order", description = "주문")
public abstract class OrderControllerDocs {

    @Operation(summary = "주문 조회", description = "주문 하나를 조회한다. 없으면 ORDER_NOT_FOUND(404)다.")
    public abstract void findOrder(Long orderId);

}
