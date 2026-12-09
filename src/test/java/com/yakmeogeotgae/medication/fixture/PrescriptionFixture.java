package com.yakmeogeotgae.medication.fixture;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.domain.RepeatType;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.springframework.test.util.ReflectionTestUtils;

public final class PrescriptionFixture {

    private Long id;
    private Long petId = 1L;
    private Long medicineId = 1L;
    private RepeatRule repeatRule = new RepeatRule(RepeatType.DAILY, null, null, null);
    private List<DoseTime> doseTimes = List.of(new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE));
    private LocalDate startDate = LocalDate.now();
    private LocalDate endDate;

    private PrescriptionFixture() {
    }

    public static PrescriptionFixture prescription() {
        return new PrescriptionFixture();
    }

    /** 저장하지 않고 id가 있는 처방이 필요할 때 쓴다. 저장할 처방에는 쓰지 않는다. */
    public PrescriptionFixture id(Long id) {
        this.id = id;
        return this;
    }

    public PrescriptionFixture petId(Long petId) {
        this.petId = petId;
        return this;
    }

    public PrescriptionFixture medicineId(Long medicineId) {
        this.medicineId = medicineId;
        return this;
    }

    public PrescriptionFixture repeatRule(RepeatRule repeatRule) {
        this.repeatRule = repeatRule;
        return this;
    }

    public PrescriptionFixture doseTimes(List<DoseTime> doseTimes) {
        this.doseTimes = doseTimes;
        return this;
    }

    public PrescriptionFixture startDate(LocalDate startDate) {
        this.startDate = startDate;
        return this;
    }

    public PrescriptionFixture endDate(LocalDate endDate) {
        this.endDate = endDate;
        return this;
    }

    public Prescription create() {
        Prescription prescription = Prescription.prescribe(
            petId,
            medicineId,
            repeatRule,
            doseTimes,
            startDate,
            endDate,
            startDate
        );

        if (id != null) {
            ReflectionTestUtils.setField(prescription, "id", id);
        }

        return prescription;
    }

}
