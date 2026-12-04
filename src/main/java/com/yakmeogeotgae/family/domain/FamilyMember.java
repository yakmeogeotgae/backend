package com.yakmeogeotgae.family.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 가족에 속한 회원. 회원 한 명은 한 가족에 한 번만 있다(R-FAMILY-2). 가족과 회원은 연관관계 없이 ID로 가리킨다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"family_id",
    "member_id"}), indexes = @Index(columnList = "member_id"))
public class FamilyMember extends BaseEntity {

    @Column(nullable = false)
    private Long familyId;

    @Column(nullable = false)
    private Long memberId;

    public static FamilyMember join(Long familyId, Long memberId) {
        FamilyMember familyMember = new FamilyMember();

        familyMember.familyId = requireNonNull(familyId, "familyId");
        familyMember.memberId = requireNonNull(memberId, "memberId");

        return familyMember;
    }

}
