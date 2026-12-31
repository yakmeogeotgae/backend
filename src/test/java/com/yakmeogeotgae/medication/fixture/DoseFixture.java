package com.yakmeogeotgae.medication.fixture;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.springframework.test.util.ReflectionTestUtils;

public final class DoseFixture {

    private Long id;
    private Long prescriptionId = 1L;
    private LocalDateTime scheduledAt = LocalDateTime.of(2026, 12, 14, 8, 0);
    private BigDecimal amount = BigDecimal.ONE;

    private DoseFixture() {
    }

    public static DoseFixture dose() {
        return new DoseFixture();
    }

    /** 저장하지 않고 id가 있는 복용이 필요할 때 쓴다. 저장할 복용에는 쓰지 않는다. */
    public DoseFixture id(Long id) {
        this.id = id;
        return this;
    }

    public DoseFixture prescriptionId(Long prescriptionId) {
        this.prescriptionId = prescriptionId;
        return this;
    }

    public DoseFixture scheduledAt(LocalDateTime scheduledAt) {
        this.scheduledAt = scheduledAt;
        return this;
    }

    public DoseFixture amount(BigDecimal amount) {
        this.amount = amount;
        return this;
    }

    public Dose create() {
        Dose dose = Dose.schedule(
            prescriptionId,
            scheduledAt.toLocalDate(),
            new DoseTime(scheduledAt.toLocalTime(), amount)
        );

        if (id != null) {
            ReflectionTestUtils.setField(dose, "id", id);
        }

        return dose;
    }

    /** 예정 시각에 먹임을 기록한다. */
    public static DoseRecord saveRecord(DoseRecordRepository doseRecordRepository, Dose dose, Long recorderId) {
        return doseRecordRepository
            .saveAndFlush(dose.record(recorderId, DoseRecordType.GIVEN, null, dose.getScheduledAt()));
    }

    /** 예정 시각에 건너뛴다. */
    public static DoseRecord saveSkip(
        DoseRecordRepository doseRecordRepository,
        Dose dose,
        Long recorderId,
        String reason
    ) {
        return doseRecordRepository.saveAndFlush(
            dose.record(recorderId, DoseRecordType.SKIPPED, reason, dose.getScheduledAt())
        );
    }

    public static Dose saveDose(DoseRepository doseRepository, Long prescriptionId, LocalDateTime scheduledAt) {
        return doseRepository.saveAndFlush(
            dose()
                .prescriptionId(prescriptionId)
                .scheduledAt(scheduledAt)
                .create()
        );
    }

}
