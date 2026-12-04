package archfixture.domainnow.localdate.order.domain;

import java.time.LocalDate;

public class Violator {

    public LocalDate read() {
        return LocalDate.now();
    }

}
