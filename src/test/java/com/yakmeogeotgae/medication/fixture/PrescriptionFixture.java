package com.yakmeogeotgae.medication.fixture;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.domain.RepeatType;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

public final class PrescriptionFixture {

    private Long id;
    private Long petId = 1L;
    private Long medicineId = 1L;
    private RepeatRule repeatRule = new RepeatRule(RepeatType.DAILY, null, null, null, null);
    private LocalDate startDate = LocalDate.now();
    private LocalDate endDate;
    private LocalDateTime endedAt;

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

    public PrescriptionFixture startDate(LocalDate startDate) {
        this.startDate = startDate;
        return this;
    }

    public PrescriptionFixture endDate(LocalDate endDate) {
        this.endDate = endDate;
        return this;
    }

    public PrescriptionFixture ended() {
        this.endedAt = LocalDateTime.of(2026, 12, 1, 9, 0);
        return this;
    }

    /** 걸 때의 검사를 지나도록 복용 시각 하나를 넘긴다. */
    public Prescription create() {
        Prescription prescription = Prescription.prescribe(
            petId,
            medicineId,
            repeatRule,
            List.of(new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)),
            startDate,
            endDate,
            startDate
        );

        if (endedAt != null) {
            prescription.end(endedAt);
        }
        if (id != null) {
            ReflectionTestUtils.setField(prescription, "id", id);
        }

        return prescription;
    }

    public static Prescription savePrescription(
        PrescriptionRepository prescriptionRepository,
        Long petId,
        Long medicineId
    ) {
        return prescriptionRepository.saveAndFlush(
            prescription()
                .petId(petId)
                .medicineId(medicineId)
                .create()
        );
    }

    public static void saveDoseTimes(
        PrescriptionDoseTimeRepository prescriptionDoseTimeRepository,
        Long prescriptionId,
        DoseTime... doseTimes
    ) {
        prescriptionDoseTimeRepository.saveAllAndFlush(
            Stream.of(doseTimes)
                .map(doseTime -> PrescriptionDoseTime.create(prescriptionId, doseTime))
                .toList()
        );
    }

    /** 생성 시각은 저장할 때 자동으로 채워져, 지난 때에 생긴 복용 시각은 저장한 뒤 SQL로 바꿔 만든다. */
    public static void changeDoseTimesCreatedAt(
        JdbcTemplate jdbcTemplate,
        Long prescriptionId,
        LocalDateTime createdAt
    ) {
        jdbcTemplate.update(
            "UPDATE prescription_dose_time SET created_at = ? WHERE prescription_id = ?",
            createdAt,
            prescriptionId
        );
    }

}
