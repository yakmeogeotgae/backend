package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DoseReader {

    private final DoseRepository doseRepository;

    public List<Dose> findScheduledOn(List<Long> prescriptionIds, LocalDate date) {
        return doseRepository.findScheduledBetween(
            prescriptionIds,
            date.atStartOfDay(),
            date.plusDays(1).atStartOfDay(),
            EntityStatus.ACTIVE
        );
    }

}
