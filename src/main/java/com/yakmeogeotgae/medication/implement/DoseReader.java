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

    /** 처방 여럿의 그날 복용을 찾는다. 그날 0시부터 다음 날 0시 전까지가 예정 시각이다. 예정 시각이 이른 것부터, 같으면 먼저 만든 것부터 있다. */
    public List<Dose> findScheduledOn(List<Long> prescriptionIds, LocalDate date) {
        return doseRepository.findScheduledBetween(
            prescriptionIds,
            date.atStartOfDay(),
            date.plusDays(1).atStartOfDay(),
            EntityStatus.ACTIVE
        );
    }

}
