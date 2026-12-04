package archfixture.implementname.repositorycall.order.implement;

import archfixture.implementname.repositorycall.order.infrastructure.OrderRepository;

public class OrderReader {

    private final OrderRepository orderRepository;

    public OrderReader(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    public Object findForCancel(Long id) {
        return orderRepository.findForUpdateById(id);
    }

}
