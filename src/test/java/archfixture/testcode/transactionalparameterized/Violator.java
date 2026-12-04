package archfixture.testcode.transactionalparameterized;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.transaction.annotation.Transactional;

public abstract class Violator {

    @Transactional
    @ParameterizedTest
    @ValueSource(ints = 1)
    void saves(int count) {
    }

}
