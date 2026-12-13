package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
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
    private final PrescriptionReader prescriptionReader;

    /** 반려동물에게 약을 건다. 그 반려동물에게 같은 약의 진행 중인 처방이 있으면 거절한다(R-MED-6). 처방과 복용 시각을 함께 저장한다. */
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

        boolean alreadyActive = prescriptionRepository.existsByPetIdAndMedicineIdAndProgressStatusAndStatus(
            petId,
            medicineId,
            PrescriptionProgressStatus.ACTIVE,
            EntityStatus.ACTIVE
        );
        if (alreadyActive) {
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

    /** 반려동물의 처방을 삭제한다. 처방과 그 복용 시각을 함께 삭제한다. */
    @Transactional
    public void delete(Long petId, Long prescriptionId) {
        Prescription prescription = prescriptionReader.findOfPet(petId, prescriptionId);
        LocalDateTime now = LocalDateTime.now();

        prescription.delete(now);
        prescriptionDoseTimeRepository
            .findAllByPrescriptionIdAndStatus(prescription.getId(), EntityStatus.ACTIVE)
            .forEach(doseTime -> doseTime.delete(now));
    }

    /** 반려동물의 진행 중인 처방을 종료한다. */
    @Transactional
    public void end(Long petId, Long prescriptionId) {
        Prescription prescription = prescriptionReader.findActive(petId, prescriptionId);

        prescription.end(LocalDateTime.now());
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
