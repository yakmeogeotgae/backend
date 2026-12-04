package archfixture.externalrecord.order.external;

import archfixture.externalrecord.order.implement.NotifiedOrder;
import archfixture.externalrecord.order.implement.OrderNotifier;

public class PushOrderNotifier implements OrderNotifier {

    @Override
    public NotifiedOrder notifyPlaced(Long orderId) {
        return new NotifiedOrder(orderId, "message-1");
    }

}
