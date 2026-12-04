package archfixture.testcode.enabledon;

import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

public class Violator {

    @EnabledOnOs(OS.LINUX)
    void skipped() {
    }

}
