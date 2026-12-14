package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseProgressStatus;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.implement.dto.DoseRecordSummary;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class DoseManager {

    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;
    private final PrescriptionReader prescriptionReader;
    private final DoseReader doseReader;

    @Transactional
    public void scheduleToday() {
        LocalDate today = LocalDate.now();
        List<Long> prescriptionIds = prescriptionReader.findDoseDay(today)
            .stream()
            .map(Prescription::getId)
            .toList();
        List<Dose> doses = newDoses(prescriptionIds, today);

        doseRepository.saveAll(doses);
    }

    @Transactional
    public void scheduleRestOfToday(Prescription prescription, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        if (!prescription.isDoseDay(today)) {
            return;
        }

        List<Dose> doses = newDoses(List.of(prescription.getId()), today)
            .stream()
            .filter(dose -> dose.isScheduledAfter(now))
            .toList();

        doseRepository.saveAll(doses);
    }

    /** 기간의 거절이 중복의 거절보다 먼저다. */
    public void record(Dose dose, Long recorderId, DoseRecordType type, String reason, LocalDateTime now) {
        DoseRecord doseRecord = dose.record(recorderId, type, reason, now);

        if (doseReader.existsRecord(dose.getId())) {
            DoseRecordSummary first = doseReader.findRecordSummary(dose.getId());
            throw CustomException.withData(ErrorCode.DOSE_ALREADY_RECORDED, first);
        }

        doseRecordRepository.save(doseRecord);
    }

    /** 놓침인 복용과 기록이 있는 복용은 남는다. */
    @Transactional
    public void deletePending(List<Long> prescriptionIds, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        // 놓침은 예정 시각에서 1시간 뒤라, 자정 직후에는 어제의 복용도 아직 먹이지 않은 것이 있다.
        List<Dose> doses = doseRepository.findScheduledBetween(
            prescriptionIds,
            today.minusDays(1).atStartOfDay(),
            today.plusDays(1).atStartOfDay(),
            EntityStatus.ACTIVE
        );
        List<Long> doseIds = doses.stream()
            .map(Dose::getId)
            .toList();
        Set<Long> recordedDoseIds = doseRecordRepository.findAllByDoseIdInAndStatus(doseIds, EntityStatus.ACTIVE)
            .stream()
            .map(DoseRecord::getDoseId)
            .collect(Collectors.toSet());

        doses.stream()
            .filter(dose -> !recordedDoseIds.contains(dose.getId()))
            .filter(dose -> dose.progressStatusAt(now, null) == DoseProgressStatus.PENDING)
            .forEach(dose -> dose.delete(now));
    }

    private List<Dose> newDoses(List<Long> prescriptionIds, LocalDate date) {
        Set<DoseKey> scheduled = findScheduled(prescriptionIds, date);

        return prescriptionReader.findPrescriptionDoseTimes(prescriptionIds)
            .stream()
            .map(doseTime -> Dose.schedule(doseTime.getPrescriptionId(), date, doseTime.getDoseTime()))
            .filter(dose -> !scheduled.contains(DoseKey.from(dose)))
            .toList();
    }

    private Set<DoseKey> findScheduled(List<Long> prescriptionIds, LocalDate date) {
        return doseRepository
            .findScheduledBetween(
                prescriptionIds,
                date.atStartOfDay(),
                date.plusDays(1).atStartOfDay(),
                EntityStatus.ACTIVE
            )
            .stream()
            .map(DoseKey::from)
            .collect(Collectors.toSet());
    }

    private record DoseKey(
        Long prescriptionId,
        LocalDateTime scheduledAt
    ) {

        private static DoseKey from(Dose dose) {
            return new DoseKey(dose.getPrescriptionId(), dose.getScheduledAt());
        }

    }

}
