package com.yakmeogeotgae.medication.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 반려동물에게 건 약. 반려동물과 약은 연관관계 없이 ID로만 가리킨다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class Prescription extends BaseEntity {

    @Column(nullable = false)
    private Long petId;

    @Column(nullable = false)
    private Long medicineId;

    @Embedded
    private RepeatRule repeatRule;

    @Column(nullable = false)
    private LocalDate startDate;

    /** 계속 먹이는 약이면 null이다(RX-5). */
    private LocalDate endDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PrescriptionProgressStatus progressStatus;

    /** 종료하지 않은 처방이면 null이다. */
    private LocalDateTime endedAt;

    /**
     * 반려동물에게 약을 건다. 복용 시각은 하나 이상이고 같은 시각이 없다(R-MED-5). 시작일은 오늘보다 앞이 아니고(R-MED-19), 끝나는 날은 시작일보다 앞이 아니다
     * (R-MED-20). 복용 시각은 검사만 하고 갖지 않는다. 복용 시각은 {@link PrescriptionDoseTime}이 가진다.
     */
    public static Prescription prescribe(
        Long petId,
        Long medicineId,
        RepeatRule repeatRule,
        List<DoseTime> doseTimes,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate today
    ) {
        requireNonNull(doseTimes, "doseTimes");
        requireNonNull(startDate, "startDate");
        requireNonNull(today, "today");
        validate(doseTimes, startDate, endDate, today);

        Prescription prescription = new Prescription();

        prescription.petId = requireNonNull(petId, "petId");
        prescription.medicineId = requireNonNull(medicineId, "medicineId");
        prescription.repeatRule = requireNonNull(repeatRule, "repeatRule");
        prescription.startDate = startDate;
        prescription.endDate = endDate;
        prescription.progressStatus = PrescriptionProgressStatus.ACTIVE;

        return prescription;
    }

    /**
     * 반복 일정, 끝나는 날을 바꾼다. 반려동물, 약, 시작일은 바꾸지 않는다. 복용 시각은 하나 이상이고 같은 시각이 없다(R-MED-5). 끝나는 날은 오늘보다 앞이 아니고(R-MED-22)
     * 시작일보다 앞이 아니다(R-MED-20). 며칠마다의 기준일은 오늘보다 뒤다(R-MED-23). 복용 시각은 검사만 하고 갖지 않는다.
     */
    public void update(RepeatRule repeatRule, List<DoseTime> doseTimes, LocalDate endDate, LocalDate today) {
        requireNonNull(repeatRule, "repeatRule");
        requireNonNull(doseTimes, "doseTimes");
        requireNonNull(today, "today");
        validateUpdate(repeatRule, doseTimes, endDate, today);

        this.repeatRule = repeatRule;
        this.endDate = endDate;
    }

    /** 처방을 종료한다. 처방과 걸 때 정한 값은 남는다(R-MED-9). */
    public void end(LocalDateTime now) {
        requireNonNull(now, "now");

        this.progressStatus = PrescriptionProgressStatus.ENDED;
        this.endedAt = now;
    }

    /** 종료한 처방을 다시 활성화한다. 다음 날부터 새로 시작해, 시작일과 며칠마다의 기준일이 다음 날이고 그보다 앞인 끝나는 날은 남지 않는다(R-MED-25). */
    public void reactivate(LocalDate today) {
        requireNonNull(today, "today");
        LocalDate newStartDate = today.plusDays(1);

        this.progressStatus = PrescriptionProgressStatus.ACTIVE;
        this.endedAt = null;
        this.startDate = newStartDate;
        if (endDate != null && endDate.isBefore(newStartDate)) {
            this.endDate = null;
        }
        this.repeatRule = repeatRule.countingFrom(newStartDate);
    }

    /** 그날이 먹이는 날인지 답한다. 시작일과 끝나는 날 안이고 반복 일정에 맞는 날이다(R-MED-26). */
    public boolean isDoseDay(LocalDate date) {
        boolean beforeStart = date.isBefore(startDate);
        boolean afterEnd = endDate != null && date.isAfter(endDate);

        return !beforeStart && !afterEnd && repeatRule.includes(date);
    }

    private static void validate(List<DoseTime> doseTimes, LocalDate startDate, LocalDate endDate, LocalDate today) {
        validateDoseTimes(doseTimes);
        if (startDate.isBefore(today)) {
            throw CustomException.validation("startDate", "시작일은 오늘이나 그 뒤여야 합니다.");
        }
        validateEndDateFrom(startDate, endDate);
    }

    private void validateUpdate(RepeatRule repeatRule, List<DoseTime> doseTimes, LocalDate endDate, LocalDate today) {
        validateDoseTimes(doseTimes);
        if (endDate != null && endDate.isBefore(today)) {
            throw CustomException.validation("endDate", "끝나는 날은 오늘이나 그 뒤여야 합니다.");
        }
        validateEndDateFrom(startDate, endDate);
        if (repeatRule.countsFromOnOrBefore(today)) {
            throw CustomException.validation("nextDoseDate", "다음에 먹일 날은 내일이나 그 뒤여야 합니다.");
        }
    }

    private static void validateDoseTimes(List<DoseTime> doseTimes) {
        if (doseTimes.isEmpty()) {
            throw CustomException.validation("doseTimes", "복용 시각은 하나 이상이어야 합니다.");
        }
        if (doseTimes.stream().map(DoseTime::time).distinct().count() != doseTimes.size()) {
            throw CustomException.validation("doseTimes", "한 처방에 같은 복용 시각을 두 번 넣을 수 없습니다.");
        }
    }

    private static void validateEndDateFrom(LocalDate startDate, LocalDate endDate) {
        if (endDate != null && endDate.isBefore(startDate)) {
            throw CustomException.validation("endDate", "끝나는 날은 시작일이나 그 뒤여야 합니다.");
        }
    }

}
