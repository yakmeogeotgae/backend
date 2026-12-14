package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.medication.input.NewPrescription;
import com.yakmeogeotgae.medication.input.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.medication.input.UpdatePrescription;
import com.yakmeogeotgae.pet.domain.PetDeleted;
import com.yakmeogeotgae.pet.domain.PetSentToStar;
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
    private final DoseRepository doseRepository;
    private final PrescriptionReader prescriptionReader;
    private final DoseManager doseManager;

    /** 반려동물에게 약을 건다. 그 반려동물에게 같은 약의 진행 중인 처방이 있으면 거절한다(R-MED-6). 처방, 복용 시각, 건 시각 뒤의 오늘 복용을 함께 저장한다. */
    @Transactional
    public Prescription prescribe(Long petId, Long medicineId, NewPrescription newPrescription) {
        RepeatRule repeatRule = new RepeatRule(
            newPrescription.repeatType(),
            newPrescription.weekdays(),
            newPrescription.intervalDays(),
            newPrescription.startDate(),
            newPrescription.dayOfMonth()
        );
        List<DoseTime> doseTimes = toDoseTimes(newPrescription.doseTimes());

        rejectAlreadyActive(petId, medicineId);
        LocalDateTime now = LocalDateTime.now();

        Prescription prescription = prescriptionRepository.save(
            Prescription.prescribe(
                petId,
                medicineId,
                repeatRule,
                doseTimes,
                newPrescription.startDate(),
                newPrescription.endDate(),
                now.toLocalDate()
            )
        );
        saveDoseTimes(prescription.getId(), doseTimes);
        doseManager.scheduleRestOfToday(prescription, now);

        return prescription;
    }

    /** 반려동물의 진행 중인 처방을 수정한다. 처방과 복용 시각을 함께 바꾼다. 며칠마다의 기준일은 다음에 먹일 날이다. */
    @Transactional
    public Prescription update(Long petId, UpdatePrescription updatePrescription) {
        Prescription prescription = prescriptionReader.findActive(petId, updatePrescription.prescriptionId());
        RepeatRule repeatRule = new RepeatRule(
            updatePrescription.repeatType(),
            updatePrescription.weekdays(),
            updatePrescription.intervalDays(),
            updatePrescription.nextDoseDate(),
            updatePrescription.dayOfMonth()
        );
        List<DoseTime> doseTimes = toDoseTimes(updatePrescription.doseTimes());

        prescription.update(repeatRule, doseTimes, updatePrescription.endDate(), LocalDate.now());
        deleteDoseTimes(prescription.getId());
        saveDoseTimes(prescription.getId(), doseTimes);

        return prescription;
    }

    /** 반려동물의 처방을 삭제한다. 처방과 그 복용 시각, 복용을 함께 삭제한다(R-MED-10). */
    @Transactional
    public void delete(Long petId, Long prescriptionId) {
        Prescription prescription = prescriptionReader.findOfPet(petId, prescriptionId);
        LocalDateTime now = LocalDateTime.now();

        prescription.delete(now);
        prescriptionDoseTimeRepository
            .findAllByPrescriptionIdAndStatus(prescription.getId(), EntityStatus.ACTIVE)
            .forEach(doseTime -> doseTime.delete(now));
        deleteDoses(List.of(prescription.getId()), now);
    }

    /** 반려동물의 진행 중인 처방을 종료한다. */
    @Transactional
    public void end(Long petId, Long prescriptionId) {
        Prescription prescription = prescriptionReader.findActive(petId, prescriptionId);

        prescription.end(LocalDateTime.now());
    }

    /** 반려동물의 종료한 처방을 다시 활성화한다. 그 반려동물에게 같은 약의 진행 중인 처방이 있으면 거절한다(R-MED-6). 다시 활성화한 시각 뒤의 오늘 복용을 함께 저장한다. */
    @Transactional
    public void reactivate(Long petId, Long prescriptionId) {
        Prescription prescription = prescriptionReader.findEnded(petId, prescriptionId);
        rejectAlreadyActive(petId, prescription.getMedicineId());

        LocalDateTime now = LocalDateTime.now();

        prescription.reactivate(now.toLocalDate());
        doseManager.scheduleRestOfToday(prescription, now);
    }

    /** 끝나는 날이 지난 진행 중인 처방을 모두 종료한다(R-MED-24). */
    @Transactional
    public void endAllPastEndDate() {
        LocalDateTime now = LocalDateTime.now();

        List<Prescription> prescriptions = prescriptionRepository.findAllByEndDateBeforeAndProgressStatusAndStatus(
            now.toLocalDate(),
            PrescriptionProgressStatus.ACTIVE,
            EntityStatus.ACTIVE
        );

        prescriptions.forEach(prescription -> prescription.end(now));
    }

    /** 별로 보낸 반려동물의 진행 중인 처방을 별로 보낸 시각으로 종료한다(R-PET-4). */
    @EventListener
    @Transactional
    public void endAllOfPet(PetSentToStar petSentToStar) {
        prescriptionRepository
            .findAllByPetIdAndProgressStatusAndStatus(
                petSentToStar.petId(),
                PrescriptionProgressStatus.ACTIVE,
                EntityStatus.ACTIVE
            )
            .forEach(prescription -> prescription.end(petSentToStar.sentToStarAt()));
    }

    /** 삭제한 반려동물의 처방과 복용 시각, 복용을 함께 삭제한다. */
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
        deleteDoses(prescriptionIds, now);
    }

    private void rejectAlreadyActive(Long petId, Long medicineId) {
        boolean alreadyActive = prescriptionRepository.existsByPetIdAndMedicineIdAndProgressStatusAndStatus(
            petId,
            medicineId,
            PrescriptionProgressStatus.ACTIVE,
            EntityStatus.ACTIVE
        );
        if (alreadyActive) {
            throw new CustomException(ErrorCode.PRESCRIPTION_ALREADY_ACTIVE);
        }
    }

    private List<DoseTime> toDoseTimes(List<NewDoseTime> doseTimes) {
        return doseTimes.stream()
            .map(doseTime -> new DoseTime(doseTime.time(), doseTime.amount()))
            .toList();
    }

    private void saveDoseTimes(Long prescriptionId, List<DoseTime> doseTimes) {
        prescriptionDoseTimeRepository.saveAll(
            doseTimes.stream()
                .map(doseTime -> PrescriptionDoseTime.of(prescriptionId, doseTime))
                .toList()
        );
    }

    private void deleteDoses(List<Long> prescriptionIds, LocalDateTime now) {
        doseRepository.findAllByPrescriptionIdInAndStatus(prescriptionIds, EntityStatus.ACTIVE)
            .forEach(dose -> dose.delete(now));
    }

    private void deleteDoseTimes(Long prescriptionId) {
        LocalDateTime now = LocalDateTime.now();

        prescriptionDoseTimeRepository
            .findAllByPrescriptionIdAndStatus(prescriptionId, EntityStatus.ACTIVE)
            .forEach(doseTime -> doseTime.delete(now));
        // 삭제 표시를 먼저 DB에 반영한다. 저장은 바로 INSERT해서, 반영하지 않으면 남긴 시각이 부분 유일 인덱스에 걸린다.
        prescriptionDoseTimeRepository.flush();
    }

}
