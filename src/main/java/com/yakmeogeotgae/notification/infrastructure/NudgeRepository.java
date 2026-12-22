package com.yakmeogeotgae.notification.infrastructure;

import com.yakmeogeotgae.notification.domain.Nudge;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface NudgeRepository extends JpaRepository<Nudge, Long> {

    @Query("""
        SELECT nudge AS nudge, member AS receiver FROM Nudge nudge
        JOIN NudgeReceiver nudgeReceiver ON nudgeReceiver.nudgeId = nudge.id
        JOIN Member member ON member.id = nudgeReceiver.memberId
        WHERE nudge.familyId = :familyId
          AND nudge.sentAt > :time
          AND nudgeReceiver.memberId IN :receiverIds
          AND nudge.status = :status
          AND nudgeReceiver.status = :status
          AND member.status = :status
        ORDER BY member.id
        """)
    List<NudgeWithReceiver> findSentAfter(
        Long familyId,
        List<Long> receiverIds,
        LocalDateTime time,
        EntityStatus status
    );

    @Modifying
    @Query("""
        DELETE FROM Nudge nudge
        WHERE nudge.familyId = :familyId
        """)
    void deleteAllByFamilyId(Long familyId);

}
