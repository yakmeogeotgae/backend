package archfixture.docsmethod.name.order.presentation;

import org.springframework.web.bind.annotation.PostMapping;

public class OrderController extends OrderControllerDocs {

    @Override
    public void create(Long orderId) {
    }

    @PostMapping
    public void make(Long orderId) {
    }

}
