package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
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
    private final PrescriptionReader prescriptionReader;

    /** 오늘이 먹이는 날인 진행 중인 처방의 복용 시각마다 오늘의 복용을 만든다. 이미 있는 복용은 다시 만들지 않는다(R-MED-26). */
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

    /** 처방의 오늘 복용 가운데 그 시각 뒤의 것을 만든다. 처방을 걸거나 다시 활성화할 때 부른다(R-MED-7, R-MED-26). */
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

    /** 처방의 복용 시각마다 그날의 복용을 만든다. 이미 있는 복용은 뺀다(R-MED-26). */
    private List<Dose> newDoses(List<Long> prescriptionIds, LocalDate date) {
        Set<DoseKey> scheduled = findScheduled(prescriptionIds, date);

        return prescriptionReader.findPrescriptionDoseTimes(prescriptionIds)
            .stream()
            .map(doseTime -> Dose.schedule(doseTime.getPrescriptionId(), date, doseTime.getDoseTime()))
            .filter(dose -> !scheduled.contains(DoseKey.from(dose)))
            .toList();
    }

    /** 그날의 복용 가운데 이미 있는 것을 찾는다. */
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

    /** 복용을 구별하는 값. 한 처방의 같은 예정 시각에는 복용이 하나다(R-MED-26). */
    private record DoseKey(
        Long prescriptionId,
        LocalDateTime scheduledAt
    ) {

        private static DoseKey from(Dose dose) {
            return new DoseKey(dose.getPrescriptionId(), dose.getScheduledAt());
        }

    }

}
