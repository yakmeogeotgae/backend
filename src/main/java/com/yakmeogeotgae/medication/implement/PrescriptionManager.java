package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.medication.input.NewPrescription;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PrescriptionManager {

    private final PrescriptionRepository prescriptionRepository;

    /** 반려동물에게 약을 건다. 그 반려동물에게 같은 약의 처방이 있으면 거절한다(R-MED-6). */
    public Prescription prescribe(Long petId, Long medicineId, NewPrescription newPrescription) {
        RepeatRule repeatRule = new RepeatRule(
            newPrescription.repeatType(),
            newPrescription.weekdays(),
            newPrescription.intervalDays(),
            newPrescription.dayOfMonth()
        );
        List<DoseTime> doseTimes = newPrescription.doseTimes()
            .stream()
            .map(doseTime -> new DoseTime(doseTime.time(), doseTime.amount()))
            .toList();

        if (prescriptionRepository.existsByPetIdAndMedicineIdAndStatus(petId, medicineId, EntityStatus.ACTIVE)) {
            throw new CustomException(ErrorCode.PRESCRIPTION_ALREADY_ACTIVE);
        }

        return prescriptionRepository.save(
            Prescription.prescribe(
                petId,
                medicineId,
                repeatRule,
                doseTimes,
                newPrescription.startDate(),
                newPrescription.endDate(),
                LocalDate.now()
            )
        );
    }

}
