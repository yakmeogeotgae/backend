package archfixture.domainnow.methodreference.order.domain;

import java.time.LocalDateTime;
import java.util.function.Supplier;

public class Violator {

    public Supplier<LocalDateTime> read() {
        return LocalDateTime::now;
    }

}
