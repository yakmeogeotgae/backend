package archfixture.testcode.assumptions;

import org.junit.jupiter.api.Assumptions;

public class Violator {

    void skipped(boolean ready) {
        Assumptions.assumeTrue(ready);
    }

}
