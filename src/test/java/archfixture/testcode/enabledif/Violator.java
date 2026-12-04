package archfixture.testcode.enabledif;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

public class Violator {

    @EnabledIfEnvironmentVariable(named = "ORDER", matches = "run")
    void skipped() {
    }

}
