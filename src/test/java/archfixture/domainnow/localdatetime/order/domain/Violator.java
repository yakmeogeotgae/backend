package archfixture.domainnow.localdatetime.order.domain;

import java.time.LocalDateTime;

public class Violator {

    public LocalDateTime read() {
        return LocalDateTime.now();
    }

}
