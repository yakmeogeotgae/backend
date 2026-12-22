package com.yakmeogeotgae.medication.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 한 처방에 삭제되지 않은 같은 시각이 없다. DB에서는 마이그레이션의 부분 유일 인덱스가 지킨다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
public class PrescriptionDoseTime extends BaseEntity {

    @Column(nullable = false)
    private Long prescriptionId;

    @Embedded
    private DoseTime doseTime;

    public static PrescriptionDoseTime create(Long prescriptionId, DoseTime doseTime) {
        PrescriptionDoseTime prescriptionDoseTime = new PrescriptionDoseTime();

        prescriptionDoseTime.prescriptionId = requireNonNull(prescriptionId, "prescriptionId");
        prescriptionDoseTime.doseTime = requireNonNull(doseTime, "doseTime");

        return prescriptionDoseTime;
    }

    public boolean isCreatedBefore(LocalDateTime dateTime) {
        return getCreatedAt().isBefore(dateTime);
    }

}
