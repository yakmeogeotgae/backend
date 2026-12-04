package com.yakmeogeotgae.member.infrastructure;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import jakarta.persistence.LockModeType;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface MemberRepository extends JpaRepository<Member, Long> {

    Optional<Member> findByIdAndStatus(Long id, EntityStatus status);

    List<Member> findAllByIdInAndStatus(Collection<Long> ids, EntityStatus status);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Member> findForUpdateByIdAndStatus(Long id, EntityStatus status);

}
