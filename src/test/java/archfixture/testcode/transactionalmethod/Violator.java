package archfixture.testcode.transactionalmethod;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.annotation.Transactional;

public abstract class Violator {

    @Transactional
    @Test
    void saves() {
    }

}
