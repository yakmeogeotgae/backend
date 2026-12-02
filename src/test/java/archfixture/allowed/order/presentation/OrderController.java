package archfixture.allowed.order.presentation;

import archfixture.allowed.order.application.OrderService;
import archfixture.allowed.order.domain.Order;
import archfixture.allowed.order.implement.OrderReader;
import archfixture.allowed.order.infrastructure.OrderRepository;
import org.springframework.web.bind.annotation.GetMapping;

public class OrderController extends OrderControllerDocs {

    OrderService field0;
    OrderReader field1;
    OrderRepository field2;
    Order field3;

    @Override
    @GetMapping
    public void findOrder(Long orderId) {
    }

}
