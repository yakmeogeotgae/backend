package com.yakmeogeotgae.family.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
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
        validate(memberId);

        Family family = new Family();

        family.name = requireNonNull(name, "name");
        family.leaderId = memberId;

        return family;
    }

    public boolean isLeader(Long memberId) {
        return leaderId.equals(memberId);
    }

    private static void validate(Long memberId) {
        requireNonNull(memberId, "memberId");
    }

}
