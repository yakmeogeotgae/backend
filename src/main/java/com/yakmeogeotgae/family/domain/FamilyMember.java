package com.yakmeogeotgae.family.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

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

    /** 차단된 회원은 구성원이 아니다. */
    @Column(nullable = false)
    private boolean banned;

    @Column(nullable = false)
    private boolean removalNoticePending;

    public static FamilyMember join(Long familyId, Long memberId) {
        FamilyMember familyMember = new FamilyMember();

        familyMember.familyId = requireNonNull(familyId, "familyId");
        familyMember.memberId = requireNonNull(memberId, "memberId");

        return familyMember;
    }

    public void remove(LocalDateTime now) {
        delete(now);
        this.banned = true;
        this.removalNoticePending = true;
    }

    public void rejoin() {
        validateNotBanned();

        restore();
        this.removalNoticePending = false;
    }

    public void unban() {
        this.banned = false;
    }

    public void confirmRemovalNotice() {
        this.removalNoticePending = false;
    }

    public void validateNotBanned() {
        if (banned) {
            throw new CustomException(ErrorCode.FAMILY_BANNED);
        }
    }

}
