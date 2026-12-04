package archfixture.externalrecord.order.implement;

public interface OrderNotifier {

    NotifiedOrder notifyPlaced(Long orderId);

}
