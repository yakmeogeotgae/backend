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

/** 반려동물을 함께 돌보는 회원의 모임. 가족장은 한 명이고 구성원이다(R-FAMILY-1). 구성원은 {@link FamilyMember}로 따로 저장한다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Family extends BaseEntity {

    @Embedded
    private FamilyName name;

    /** 가족장의 회원 ID. */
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

    public void rename(FamilyName name) {
        this.name = requireNonNull(name, "name");
    }

    /** 가족과 구성원을 삭제한다. 구성원에 가족장이 아닌 회원이 있으면 거절한다(R-FAMILY-7). */
    public void delete(List<FamilyMember> members, LocalDateTime now) {
        if (!members.stream().allMatch(member -> isLeader(member.getMemberId()))) {
            throw new CustomException(ErrorCode.FAMILY_HAS_OTHER_MEMBERS);
        }

        delete(now);
        members.forEach(member -> member.delete(now));
    }

    /**
     * 탈퇴하는 구성원을 뺀다. 차단과 내보내짐 안내는 남기지 않는다. 혼자인 가족은 삭제한다(R-FAMILY-7). 다른 구성원이 있는 가족의 가족장은 그중 한 명을 다음 가족장으로
     * 받아야 하고, 아니면 거절한다(R-FAMILY-1). 다음 가족장이 필요 없으면 받은 값을 쓰지 않는다.
     *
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

    /** 내보낼 수 있는 대상인지 확인한다. 가족장은 구성원이어야 해 내보내지 못한다(R-FAMILY-1). */
    public void validateRemovable(Long memberId) {
        if (isLeader(memberId)) {
            throw new CustomException(ErrorCode.DEFAULT_CONFLICT);
        }
    }

}
