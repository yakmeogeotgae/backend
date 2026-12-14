package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoseRepository extends JpaRepository<Dose, Long> {

    List<Dose> findAllByPrescriptionIdInAndScheduledAtGreaterThanEqualAndScheduledAtLessThanAndStatus(
        List<Long> prescriptionIds,
        LocalDateTime from,
        LocalDateTime until,
        EntityStatus status
    );

    List<Dose> findAllByPrescriptionIdInAndStatus(List<Long> prescriptionIds, EntityStatus status);

}
