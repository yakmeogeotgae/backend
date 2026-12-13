package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.medication.input.NewPrescription;
import com.yakmeogeotgae.pet.domain.PetDeleted;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class PrescriptionManager {

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;

    /** 반려동물에게 약을 건다. 그 반려동물에게 같은 약의 처방이 있으면 거절한다(R-MED-6). 처방과 복용 시각을 함께 저장한다. */
    @Transactional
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

        Prescription prescription = prescriptionRepository.save(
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
        prescriptionDoseTimeRepository.saveAll(
            doseTimes.stream()
                .map(doseTime -> PrescriptionDoseTime.of(prescription.getId(), doseTime))
                .toList()
        );

        return prescription;
    }

    /** 삭제한 반려동물의 처방과 복용 시각을 함께 삭제한다. */
    @EventListener
    @Transactional
    public void deleteAllOfPet(PetDeleted petDeleted) {
        List<Prescription> prescriptions = prescriptionRepository.findAllByPetIdAndStatus(
            petDeleted.petId(),
            EntityStatus.ACTIVE
        );
        List<Long> prescriptionIds = prescriptions.stream()
            .map(Prescription::getId)
            .toList();
        List<PrescriptionDoseTime> doseTimes = prescriptionDoseTimeRepository.findAllByPrescriptionIdInAndStatus(
            prescriptionIds,
            EntityStatus.ACTIVE
        );
        LocalDateTime now = LocalDateTime.now();

        prescriptions.forEach(prescription -> prescription.delete(now));
        doseTimes.forEach(doseTime -> doseTime.delete(now));
    }

}
