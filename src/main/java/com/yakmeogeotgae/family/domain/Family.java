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

    /** 내보낼 수 있는 대상인지 확인한다. 가족장은 구성원이어야 해 내보내지 못한다(R-FAMILY-1). */
    public void validateRemovable(Long memberId) {
        if (isLeader(memberId)) {
            throw new CustomException(ErrorCode.DEFAULT_CONFLICT);
        }
    }

}
