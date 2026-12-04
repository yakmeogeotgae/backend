package archfixture.domainnow.instant.order.domain;

import java.time.Instant;

public class Violator {

    public Instant read() {
        return Instant.now();
    }

}
