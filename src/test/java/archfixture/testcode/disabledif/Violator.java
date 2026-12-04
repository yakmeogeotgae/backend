package archfixture.testcode.disabledif;

import org.junit.jupiter.api.condition.DisabledIfSystemProperty;

public class Violator {

    @DisabledIfSystemProperty(named = "order", matches = "skip")
    void skipped() {
    }

}
