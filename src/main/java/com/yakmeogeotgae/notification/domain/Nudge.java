package com.yakmeogeotgae.notification.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 받는 사람은 {@link NudgeReceiver}가 가진다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Nudge extends BaseEntity {

    /** 한 구성원이 한 가족에서 잔소리를 받는 간격. */
    private static final Duration RECEIVE_INTERVAL = Duration.ofMinutes(10);

    @Column(nullable = false)
    private Long familyId;

    @Column(nullable = false)
    private Long doseId;

    @Column(nullable = false)
    private Long senderId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private NudgePhrase phrase;

    @Column(nullable = false)
    private LocalDateTime sentAt;

    /** 복용의 예정 시각과 받는 사람은 검사만 하고 갖지 않는다. */
    public static Nudge send(
        Long familyId,
        Long doseId,
        LocalDateTime scheduledAt,
        Long senderId,
        List<Long> receiverIds,
        NudgePhrase phrase,
        LocalDateTime now
    ) {
        requireNonNull(scheduledAt, "scheduledAt");
        requireNonNull(senderId, "senderId");
        requireNonNull(receiverIds, "receiverIds");
        requireNonNull(now, "now");
        validate(scheduledAt, senderId, receiverIds, now);

        Nudge nudge = new Nudge();

        nudge.familyId = requireNonNull(familyId, "familyId");
        nudge.doseId = requireNonNull(doseId, "doseId");
        nudge.senderId = senderId;
        nudge.phrase = requireNonNull(phrase, "phrase");
        nudge.sentAt = now;

        return nudge;
    }

    /** 이 시각보다 뒤에 잔소리를 받은 구성원은 아직 대기 중이다. */
    public static LocalDateTime waitingStartAt(LocalDateTime now) {
        return now.minus(RECEIVE_INTERVAL);
    }

    /** 받은 사람에게 같은 가족에서 다시 보낼 수 있는 시각. */
    public LocalDateTime availableAt() {
        return sentAt.plus(RECEIVE_INTERVAL);
    }

    private static void validate(
        LocalDateTime scheduledAt,
        Long senderId,
        List<Long> receiverIds,
        LocalDateTime now
    ) {
        if (now.isBefore(scheduledAt)) {
            throw new CustomException(ErrorCode.NUDGE_NOT_OPEN);
        }

        LocalDateTime nextDayStart = scheduledAt.toLocalDate()
            .plusDays(1)
            .atStartOfDay();
        if (!now.isBefore(nextDayStart)) {
            throw new CustomException(ErrorCode.NUDGE_CLOSED);
        }

        if (receiverIds.contains(senderId)) {
            throw CustomException.validation("receiverIds", "자신에게는 잔소리를 보낼 수 없습니다.");
        }
    }

}
