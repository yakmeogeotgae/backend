package com.yakmeogeotgae.family.infrastructure;

import com.yakmeogeotgae.family.domain.InviteAttemptLimit;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InviteAttemptLimitRepository extends JpaRepository<InviteAttemptLimit, Long> {

    Optional<InviteAttemptLimit> findByMemberIdAndStatus(Long memberId, EntityStatus status);

}
