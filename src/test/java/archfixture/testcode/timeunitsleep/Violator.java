package archfixture.testcode.timeunitsleep;

import java.util.concurrent.TimeUnit;

public class Violator {

    void pause() throws InterruptedException {
        TimeUnit.SECONDS.sleep(1);
    }

}
