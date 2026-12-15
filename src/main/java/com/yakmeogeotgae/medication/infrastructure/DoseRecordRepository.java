package com.yakmeogeotgae.medication.infrastructure;

import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DoseRecordRepository extends JpaRepository<DoseRecord, Long> {

    boolean existsByDoseIdAndStatus(Long doseId, EntityStatus status);

    Optional<DoseRecord> findByDoseIdAndStatus(Long doseId, EntityStatus status);

    List<DoseRecord> findAllByDoseIdInAndStatus(Collection<Long> doseIds, EntityStatus status);

}
