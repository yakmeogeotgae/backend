package archfixture.externalport.order.external;

import archfixture.externalport.order.domain.Order;
import archfixture.externalport.order.implement.OrderNotifier;

public class PushOrderNotifier implements OrderNotifier {

    Order lastOrder;

    @Override
    public void notifyPlaced(Long orderId) {
    }

}
