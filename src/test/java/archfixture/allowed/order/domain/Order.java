package archfixture.allowed.order.domain;

import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;

@Entity
public class Order {

    @Embedded
    private Price price;

    protected Order() {
    }

    public static Order place(Price price) {
        Order order = new Order();

        order.price = price;

        return order;
    }

}
