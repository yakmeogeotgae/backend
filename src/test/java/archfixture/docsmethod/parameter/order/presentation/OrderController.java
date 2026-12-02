package archfixture.docsmethod.parameter.order.presentation;

import org.springframework.web.bind.annotation.PostMapping;

public class OrderController extends OrderControllerDocs {

    @Override
    public void create(Long orderId) {
    }

    @PostMapping
    public void create(String orderId) {
    }

}
