package archfixture.testcode.springdisabledif;

import org.springframework.test.context.junit.jupiter.DisabledIf;

public class Violator {

    @DisabledIf("true")
    void skipped() {
    }

}
