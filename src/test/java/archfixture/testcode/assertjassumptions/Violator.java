package archfixture.testcode.assertjassumptions;

import org.assertj.core.api.Assumptions;

public class Violator {

    void skipped(boolean ready) {
        Assumptions.assumeThat(ready)
            .isTrue();
    }

}
