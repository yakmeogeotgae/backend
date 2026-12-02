package archfixture.covers.nonnumeric;

import com.yakmeogeotgae.shared.Covers;

class Violator {

    @Covers("x:AC-3")
    void ticketNumberIsNotANumber() {
    }

}
