package archfixture.docsannotation.notag.order.presentation;

import io.swagger.v3.oas.annotations.Operation;

public abstract class OrderControllerDocs {

    @Operation(summary = "주문")
    public abstract void create();

}
