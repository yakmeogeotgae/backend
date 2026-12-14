package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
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
        Map<Long, List<DoseTime>> doseTimes = prescriptionReader.findDoseTimesByPrescription(prescriptionIds);
        Map<Long, Set<LocalDateTime>> scheduledTimes = findScheduledTimes(prescriptionIds, today);

        List<Dose> doses = prescriptionIds.stream()
            .flatMap(
                prescriptionId -> doseTimes.getOrDefault(prescriptionId, List.of())
                    .stream()
                    .map(doseTime -> Dose.schedule(prescriptionId, today, doseTime))
            )
            .filter(
                dose -> !scheduledTimes.getOrDefault(dose.getPrescriptionId(), Set.of()).contains(dose.getScheduledAt())
            )
            .toList();

        doseRepository.saveAll(doses);
    }

    /** 처방마다 그날의 복용이 이미 있는 예정 시각을 모은다. */
    private Map<Long, Set<LocalDateTime>> findScheduledTimes(List<Long> prescriptionIds, LocalDate date) {
        return doseRepository
            .findAllByPrescriptionIdInAndScheduledAtGreaterThanEqualAndScheduledAtLessThanAndStatus(
                prescriptionIds,
                date.atStartOfDay(),
                date.plusDays(1).atStartOfDay(),
                EntityStatus.ACTIVE
            )
            .stream()
            .collect(
                Collectors
                    .groupingBy(Dose::getPrescriptionId, Collectors.mapping(Dose::getScheduledAt, Collectors.toSet()))
            );
    }

}
