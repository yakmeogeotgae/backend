package com.yakmeogeotgae.family.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Locale;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 가족에 참여할 때 쓰는 코드. 가족 하나에 많아야 하나이고(R-FAMILY-4), 서로 다른 가족의 코드는 같지 않다(R-FAMILY-9). 다시 발급하면 같은 초대 코드의 코드와 만료
 * 시각이 바뀐다. 가족은 연관관계 없이 ID로 가리킨다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class InviteCode extends BaseEntity {

    private static final Duration LIFETIME = Duration.ofHours(24);

    @Column(nullable = false, unique = true)
    private Long familyId;

    @Column(nullable = false, unique = true, length = 6)
    private String code;

    /** 이 시각부터 쓸 수 없다(R-FAMILY-5). */
    @Column(nullable = false)
    private LocalDateTime expiresAt;

    public static InviteCode issue(Long familyId, String code, LocalDateTime now) {
        InviteCode inviteCode = new InviteCode();

        inviteCode.familyId = requireNonNull(familyId, "familyId");
        inviteCode.code = requireNonNull(code, "code");
        inviteCode.expiresAt = requireNonNull(now, "now").plus(LIFETIME);

        return inviteCode;
    }

    /** 입력한 코드를 저장한 코드의 모양으로 바꾼다. 입력은 대문자와 소문자를 구분하지 않는다. */
    public static String normalize(String entered) {
        return entered.toUpperCase(Locale.ROOT);
    }

    /** 이전 코드는 남지 않는다. */
    public void reissue(String code, LocalDateTime now) {
        requireNonNull(code, "code");
        requireNonNull(now, "now");

        this.code = code;
        this.expiresAt = now.plus(LIFETIME);
    }

    public boolean isUsable(LocalDateTime now) {
        return now.isBefore(expiresAt);
    }

}
