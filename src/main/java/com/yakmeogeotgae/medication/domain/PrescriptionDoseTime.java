package com.yakmeogeotgae.medication.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 처방의 복용 시각 하나. 한 처방에 같은 시각이 없다(R-MED-5). 처방은 연관관계 없이 ID로 가리킨다. */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"prescription_id", "dose_time"}))
public class PrescriptionDoseTime extends BaseEntity {

    @Column(nullable = false)
    private Long prescriptionId;

    @Embedded
    private DoseTime doseTime;

    public static PrescriptionDoseTime of(Long prescriptionId, DoseTime doseTime) {
        PrescriptionDoseTime prescriptionDoseTime = new PrescriptionDoseTime();

        prescriptionDoseTime.prescriptionId = requireNonNull(prescriptionId, "prescriptionId");
        prescriptionDoseTime.doseTime = requireNonNull(doseTime, "doseTime");

        return prescriptionDoseTime;
    }

}
