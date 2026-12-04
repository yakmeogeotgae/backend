package archfixture.domainnow.clock.order.domain;

import java.time.Clock;
import java.time.LocalDateTime;

public class Violator {

    public LocalDateTime read(Clock clock) {
        return LocalDateTime.now(clock);
    }

}
