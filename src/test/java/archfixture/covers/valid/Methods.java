package archfixture.covers.valid;

import com.yakmeogeotgae.shared.Covers;

class Methods {

    @Covers("99:AC-1")
    void specCriterion() {
    }

    @Covers({"99:AC-1", "R-SAMPLE-1"})
    void specCriterionAndRule() {
    }

    @Covers({"99:AC-2", "98:AC-1"})
    void criteriaOfTwoSpecs() {
    }

    void withoutCovers() {
    }

}
