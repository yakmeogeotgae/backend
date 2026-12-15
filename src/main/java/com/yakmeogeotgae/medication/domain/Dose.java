package com.yakmeogeotgae.medication.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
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

    private static final Duration RECORD_OPENS_BEFORE = Duration.ofHours(1);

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

    /** 기록이 없는 복용에만 묻는다. */
    public boolean isPendingAt(LocalDateTime now) {
        return progressStatusAt(now, null) == DoseProgressStatus.PENDING;
    }

    /** 기록이 없으면 {@code recordType}은 null이다. */
    public DoseProgressStatus progressStatusAt(LocalDateTime now, DoseRecordType recordType) {
        requireNonNull(now, "now");

        if (recordType == DoseRecordType.GIVEN) {
            return DoseProgressStatus.GIVEN;
        }

        if (recordType == DoseRecordType.SKIPPED) {
            return DoseProgressStatus.SKIPPED;
        }

        LocalDateTime missedAt = scheduledAt.plus(MISSED_AFTER);

        if (now.truncatedTo(ChronoUnit.MINUTES).isBefore(missedAt)) {
            return DoseProgressStatus.PENDING;
        }

        return DoseProgressStatus.MISSED;
    }

    public DoseRecord record(Long recorderId, DoseRecordType type, String reason, LocalDateTime now) {
        requireNonNull(now, "now");

        validateRecordable(type, now);

        return DoseRecord.record(getId(), recorderId, type, reason, now);
    }

    /** 마감의 거절이 남의 기록의 거절보다 먼저다. */
    public void cancelRecord(DoseRecord doseRecord, Long memberId, LocalDateTime now) {
        requireNonNull(doseRecord, "doseRecord");
        requireNonNull(now, "now");

        validateNotClosed(now);
        doseRecord.cancel(memberId, now);
    }

    private void validateRecordable(DoseRecordType type, LocalDateTime now) {
        LocalDateTime dayStart = scheduledAt.toLocalDate().atStartOfDay();

        if (now.isBefore(recordOpensAt(type, dayStart))) {
            throw new CustomException(ErrorCode.DOSE_RECORD_NOT_OPEN);
        }

        validateNotClosed(now);
    }

    private void validateNotClosed(LocalDateTime now) {
        LocalDateTime nextDayStart = scheduledAt.toLocalDate()
            .plusDays(1)
            .atStartOfDay();

        if (!now.isBefore(nextDayStart)) {
            throw new CustomException(ErrorCode.DOSE_RECORD_CLOSED);
        }
    }

    /** 먹임은 예정 시각 1시간 전이 앞날이어도 예정한 날의 0시부터 연다. */
    private LocalDateTime recordOpensAt(DoseRecordType type, LocalDateTime dayStart) {
        if (type == DoseRecordType.SKIPPED) {
            return dayStart;
        }

        LocalDateTime earliestOpen = scheduledAt.minus(RECORD_OPENS_BEFORE);

        return earliestOpen.isBefore(dayStart) ? dayStart : earliestOpen;
    }

}
