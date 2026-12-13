package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.FailedAttempt;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FailedAttemptRepository extends JpaRepository<FailedAttempt, Long> {

    List<FailedAttempt> findAllByInviteAttemptLimitIdAndStatus(Long inviteAttemptLimitId, EntityStatus status);

}
