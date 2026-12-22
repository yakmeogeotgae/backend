package com.yakmeogeotgae.notification.infrastructure;

import com.yakmeogeotgae.notification.domain.NudgeReceiver;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NudgeReceiverRepository extends JpaRepository<NudgeReceiver, Long> {

    @Modifying
    @Query("""
        DELETE FROM NudgeReceiver nudgeReceiver
        WHERE nudgeReceiver.nudgeId IN (
              SELECT nudge.id FROM Nudge nudge
              WHERE nudge.familyId = :familyId
          )
        """)
    void deleteAllByFamilyId(Long familyId);

}
