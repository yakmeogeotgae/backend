package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface DoseRepository extends JpaRepository<Dose, Long> {

    @Query("""
        SELECT dose FROM Dose dose
        WHERE dose.prescriptionId IN :prescriptionIds
          AND dose.scheduledAt >= :from
          AND dose.scheduledAt < :until
          AND dose.status = :status
        ORDER BY dose.scheduledAt, dose.id
        """)
    List<Dose> findScheduledBetween(
        List<Long> prescriptionIds,
        LocalDateTime from,
        LocalDateTime until,
        EntityStatus status
    );

    List<Dose> findAllByPrescriptionIdInAndStatus(List<Long> prescriptionIds, EntityStatus status);

}
