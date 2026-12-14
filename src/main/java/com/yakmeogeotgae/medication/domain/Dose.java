package com.yakmeogeotgae.medication.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 한 처방의 같은 예정 시각에 삭제되지 않은 복용은 하나다. DB에서는 마이그레이션의 부분 유일 인덱스가 지킨다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Dose extends BaseEntity {

    /** 분 단위로 보아 예정 시각에서 1시간 0분까지는 아직 먹이지 않은 것이라 1분을 더한다. */
    private static final Duration MISSED_AFTER = Duration.ofHours(1)
        .plusMinutes(1);

    @Column(nullable = false)
    private Long prescriptionId;

    @Column(nullable = false)
    private LocalDateTime scheduledAt;

    /** 복용을 만든 때의 처방의 양. */
    @Column(nullable = false, precision = 4, scale = DoseTime.AMOUNT_SCALE)
    private BigDecimal amount;

    public static Dose schedule(Long prescriptionId, LocalDate date, DoseTime doseTime) {
        requireNonNull(date, "date");
        requireNonNull(doseTime, "doseTime");

        Dose dose = new Dose();

        dose.prescriptionId = requireNonNull(prescriptionId, "prescriptionId");
        dose.scheduledAt = date.atTime(doseTime.time());
        dose.amount = doseTime.amount();

        return dose;
    }

    public boolean isScheduledAfter(LocalDateTime time) {
        requireNonNull(time, "time");

        return scheduledAt.isAfter(time);
    }

    public DoseProgressStatus progressStatusAt(LocalDateTime now) {
        requireNonNull(now, "now");

        LocalDateTime missedAt = scheduledAt.plus(MISSED_AFTER);

        if (now.truncatedTo(ChronoUnit.MINUTES).isBefore(missedAt)) {
            return DoseProgressStatus.PENDING;
        }

        return DoseProgressStatus.MISSED;
    }

}
