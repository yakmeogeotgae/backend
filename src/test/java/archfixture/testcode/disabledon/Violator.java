package archfixture.testcode.disabledon;

import org.junit.jupiter.api.condition.DisabledOnOs;
import org.junit.jupiter.api.condition.OS;

public class Violator {

    @DisabledOnOs(OS.LINUX)
    void skipped() {
    }

}
