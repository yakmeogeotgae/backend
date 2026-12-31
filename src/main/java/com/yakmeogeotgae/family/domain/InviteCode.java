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

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class InviteCode extends BaseEntity {

    private static final Duration LIFETIME = Duration.ofHours(24);

    @Column(nullable = false, unique = true)
    private Long familyId;

    @Column(nullable = false, unique = true, length = 6)
    private String code;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    public static InviteCode issue(Long familyId, String code, LocalDateTime now) {
        InviteCode inviteCode = new InviteCode();

        inviteCode.familyId = requireNonNull(familyId, "familyId");
        inviteCode.code = requireNonNull(code, "code");
        inviteCode.expiresAt = requireNonNull(now, "now").plus(LIFETIME);

        return inviteCode;
    }

    public static String normalize(String entered) {
        return entered.toUpperCase(Locale.ROOT);
    }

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
