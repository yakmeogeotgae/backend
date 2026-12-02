package archfixture.allowed.order.domain;

import jakarta.persistence.Embeddable;

@Embeddable
public record Price(int amount) {

}
