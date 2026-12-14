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

/**
 * 처방에 따라 예정 시각에 먹이는 한 번. 처방은 연관관계 없이 ID로 가리킨다. 한 처방의 같은 예정 시각에 삭제되지 않은 복용은 하나다(R-MED-26). DB에서는 마이그레이션의 부분
 * 유일 인덱스가 지킨다.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Dose extends BaseEntity {

    /** 예정 시각에서 이만큼 지나면 놓침이다(DOSE-5). */
    private static final Duration MISSED_AFTER = Duration.ofHours(1)
        .plusMinutes(1);

    @Column(nullable = false)
    private Long prescriptionId;

    @Column(nullable = false)
    private LocalDateTime scheduledAt;

    /** 복용을 만든 때의 처방의 양. */
    @Column(nullable = false, precision = 4, scale = DoseTime.AMOUNT_SCALE)
    private BigDecimal amount;

    /** 그날의 복용 시각에 먹일 복용을 만든다. */
    public static Dose schedule(Long prescriptionId, LocalDate date, DoseTime doseTime) {
        requireNonNull(date, "date");
        requireNonNull(doseTime, "doseTime");

        Dose dose = new Dose();

        dose.prescriptionId = requireNonNull(prescriptionId, "prescriptionId");
        dose.scheduledAt = date.atTime(doseTime.time());
        dose.amount = doseTime.amount();

        return dose;
    }

    /** 예정 시각이 그 시각보다 뒤인지 답한다. 처방을 건 시점의 앞에는 복용이 생기지 않는다(R-MED-7). */
    public boolean isScheduledAfter(LocalDateTime time) {
        requireNonNull(time, "time");

        return scheduledAt.isAfter(time);
    }

    /** 지금 시각의 상태. 분 단위로 보아 예정 시각에서 1시간 0분까지는 아직 먹이지 않음이고, 1시간 1분부터 놓침이다(R-MED-16, DOSE-5). */
    public DoseProgressStatus progressStatusAt(LocalDateTime now) {
        requireNonNull(now, "now");

        LocalDateTime missedAt = scheduledAt.plus(MISSED_AFTER);

        if (now.truncatedTo(ChronoUnit.MINUTES).isBefore(missedAt)) {
            return DoseProgressStatus.PENDING;
        }

        return DoseProgressStatus.MISSED;
    }

}
