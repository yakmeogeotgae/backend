package archfixture.allowed.order.implement;

import archfixture.allowed.order.domain.Order;
import archfixture.allowed.order.infrastructure.OrderRepository;

public class OrderReader {

    OrderRepository field0;
    Order field1;

    public Order find(Long orderId) {
        return field1;
    }

    public Order findForCancel(Long orderId) {
        return field1;
    }

    public boolean existsByName(String name) {
        return false;
    }

    public long countByOwner(Long ownerId) {
        return 0;
    }

}
