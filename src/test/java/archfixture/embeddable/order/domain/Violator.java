package archfixture.embeddable.order.domain;

import jakarta.persistence.Embeddable;

@Embeddable
public class Violator {

    private String value;

    protected Violator() {
    }

}
