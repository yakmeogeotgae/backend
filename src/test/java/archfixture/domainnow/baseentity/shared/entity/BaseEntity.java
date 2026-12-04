package archfixture.domainnow.baseentity.shared.entity;

import java.time.LocalDateTime;

public class BaseEntity {

    public LocalDateTime read() {
        return LocalDateTime.now();
    }

}
