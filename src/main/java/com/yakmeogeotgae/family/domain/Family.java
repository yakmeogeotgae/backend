package com.yakmeogeotgae.family.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Family extends BaseEntity {

    @Embedded
    private FamilyName name;

    @Column(nullable = false)
    private Long leaderId;

    public static Family create(FamilyName name, Long memberId) {
        Family family = new Family();

        family.name = requireNonNull(name, "name");
        family.leaderId = requireNonNull(memberId, "memberId");

        return family;
    }

    public boolean isLeader(Long memberId) {
        return leaderId.equals(memberId);
    }

    public void validateLeader(Long memberId) {
        if (!isLeader(memberId)) {
            throw new CustomException(ErrorCode.DEFAULT_FORBIDDEN);
        }
    }

    public void rename(FamilyName name) {
        this.name = requireNonNull(name, "name");
    }

    public void delete(List<FamilyMember> members, LocalDateTime now) {
        if (!members.stream().allMatch(member -> isLeader(member.getMemberId()))) {
            throw new CustomException(ErrorCode.FAMILY_HAS_OTHER_MEMBERS);
        }

        delete(now);
        members.forEach(member -> member.delete(now));
    }

    /**
     * @param nextLeaderId
     *            다음 가족장의 회원 ID. 고르지 않았으면 {@code null}이다.
     * @param members
     *            이 가족의 구성원 전부. 탈퇴하는 구성원도 담는다.
     */
    public void leave(Long memberId, Long nextLeaderId, List<FamilyMember> members, LocalDateTime now) {
        List<Long> otherMemberIds = members.stream()
            .map(FamilyMember::getMemberId)
            .filter(id -> !id.equals(memberId))
            .toList();

        if (otherMemberIds.isEmpty()) {
            delete(now);
        } else if (isLeader(memberId)) {
            handOver(nextLeaderId, otherMemberIds);
        }
        members.stream()
            .filter(member -> member.getMemberId().equals(memberId))
            .forEach(member -> member.delete(now));
    }

    private void handOver(Long nextLeaderId, List<Long> candidateIds) {
        if (!candidateIds.contains(nextLeaderId)) {
            throw new CustomException(ErrorCode.FAMILY_NEXT_LEADER_REQUIRED);
        }

        this.leaderId = nextLeaderId;
    }

    /** 가족장은 구성원이어야 해 내보내지 못한다. */
    public void validateRemovable(Long memberId) {
        if (isLeader(memberId)) {
            throw new CustomException(ErrorCode.DEFAULT_CONFLICT);
        }
    }

}
