package com.yakmeogeotgae.medication.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import com.yakmeogeotgae.shared.error.CustomException;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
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

    @Getter(AccessLevel.NONE)
    @ElementCollection
    @CollectionTable(name = "prescription_dose_time", joinColumns = @JoinColumn(name = "prescription_id"))
    private List<DoseTime> doseTimes = new ArrayList<>();

    @Column(nullable = false)
    private LocalDate startDate;

    /** 계속 먹이는 약이면 null이다(RX-5). */
    private LocalDate endDate;

    /**
     * 반려동물에게 약을 건다. 복용 시각은 하나 이상이고 같은 시각이 없다(R-MED-5). 시작일은 오늘보다 앞이 아니고(R-MED-19), 끝나는 날은 시작일보다 앞이 아니다
     * (R-MED-20).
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
        prescription.doseTimes = new ArrayList<>(doseTimes);
        prescription.startDate = startDate;
        prescription.endDate = endDate;

        return prescription;
    }

    /** 복용 시각을 이른 시각부터 돌려준다. */
    public List<DoseTime> getDoseTimes() {
        return doseTimes.stream()
            .sorted(Comparator.comparing(DoseTime::time))
            .toList();
    }

    private static void validate(List<DoseTime> doseTimes, LocalDate startDate, LocalDate endDate, LocalDate today) {
        if (doseTimes.isEmpty()) {
            throw CustomException.validation("doseTimes", "복용 시각은 하나 이상이어야 합니다.");
        }
        if (doseTimes.stream().map(DoseTime::time).distinct().count() != doseTimes.size()) {
            throw CustomException.validation("doseTimes", "한 처방에 같은 복용 시각을 두 번 넣을 수 없습니다.");
        }
        if (startDate.isBefore(today)) {
            throw CustomException.validation("startDate", "시작일은 오늘이나 그 뒤여야 합니다.");
        }
        if (endDate != null && endDate.isBefore(startDate)) {
            throw CustomException.validation("endDate", "끝나는 날은 시작일이나 그 뒤여야 합니다.");
        }
    }

}
