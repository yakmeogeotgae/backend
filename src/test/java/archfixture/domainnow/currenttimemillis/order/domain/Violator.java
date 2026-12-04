package archfixture.domainnow.currenttimemillis.order.domain;

public class Violator {

    public long read() {
        return System.currentTimeMillis();
    }

}
