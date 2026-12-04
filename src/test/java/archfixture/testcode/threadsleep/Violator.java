package archfixture.testcode.threadsleep;

public class Violator {

    void pause() throws InterruptedException {
        Thread.sleep(100);
    }

}
