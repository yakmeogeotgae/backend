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

    /** 차단된 회원의 기록인지. 차단된 회원은 구성원이 아니다(R-FAMILY-3). */
    @Column(nullable = false)
    private boolean banned;

    /** 내보내진 회원이 확인하지 않은 내보내짐 안내가 있는지(R-FAMILY-10). */
    @Column(nullable = false)
    private boolean removalNoticePending;

    public static FamilyMember join(Long familyId, Long memberId) {
        FamilyMember familyMember = new FamilyMember();

        familyMember.familyId = requireNonNull(familyId, "familyId");
        familyMember.memberId = requireNonNull(memberId, "memberId");

        return familyMember;
    }

    /** 가족에서 내보낸다. 기록은 삭제 상태로 남고, 회원은 차단되며 내보내짐 안내가 생긴다. */
    public void remove(LocalDateTime now) {
        delete(now);
        this.banned = true;
        this.removalNoticePending = true;
    }

    /** 이 가족에 다시 참여한다. 차단된 기록은 거절한다(R-FAMILY-3). 내보낸 기록은 되살리고 내보내짐 안내를 없앤다(R-FAMILY-10). */
    public void rejoin() {
        validateNotBanned();

        restore();
        this.removalNoticePending = false;
    }

    /** 차단을 푼다. 구성원이 되지는 않고, 확인하지 않은 내보내짐 안내는 남는다. */
    public void unban() {
        this.banned = false;
    }

    /** 내보내진 회원이 안내를 확인한다. 차단은 남는다. */
    public void confirmRemovalNotice() {
        this.removalNoticePending = false;
    }

    /** 차단된 회원은 이 가족에 참여하지 못한다(R-FAMILY-3). */
    public void validateNotBanned() {
        if (banned) {
            throw new CustomException(ErrorCode.FAMILY_BANNED);
        }
    }

}
