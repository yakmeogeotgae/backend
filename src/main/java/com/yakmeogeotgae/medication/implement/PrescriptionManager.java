package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.domain.RepeatRule;
import com.yakmeogeotgae.medication.dto.command.NewPrescription;
import com.yakmeogeotgae.medication.dto.command.NewPrescription.NewDoseTime;
import com.yakmeogeotgae.medication.dto.command.UpdatePrescription;
import com.yakmeogeotgae.medication.dto.result.PrescriptionDetail;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.pet.domain.PetDeleted;
import com.yakmeogeotgae.pet.domain.PetSentToStar;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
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
    private final MedicineReader medicineReader;
    private final DoseReader doseReader;
    private final DoseManager doseManager;

    @Transactional
    public PrescriptionDetail prescribe(Long petId, Medicine medicine, NewPrescription newPrescription) {
        RepeatRule repeatRule = new RepeatRule(
            newPrescription.repeatType(),
            newPrescription.weekdays(),
            newPrescription.intervalDays(),
            newPrescription.startDate(),
            newPrescription.dayOfMonth()
        );
        List<DoseTime> doseTimes = toDoseTimes(newPrescription.doseTimes());

        rejectAlreadyActive(petId, medicine.getId());
        LocalDateTime now = LocalDateTime.now();

        Prescription prescription = prescriptionRepository.save(
            Prescription.prescribe(
                petId,
                medicine.getId(),
                repeatRule,
                doseTimes,
                newPrescription.startDate(),
                newPrescription.endDate(),
                now.toLocalDate()
            )
        );
        saveDoseTimes(prescription.getId(), doseTimes);
        doseManager.scheduleRestOfToday(prescription, now);

        return PrescriptionDetail.of(prescription, medicine, doseTimes);
    }

    @Transactional
    public PrescriptionDetail update(Long petId, UpdatePrescription updatePrescription) {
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
        Medicine medicine = medicineReader.findPrescribed(prescription.getMedicineId());

        return PrescriptionDetail.of(prescription, medicine, doseTimes);
    }

    @Transactional
    public void delete(Long petId, Long prescriptionId) {
        Prescription prescription = prescriptionReader.findOfPet(petId, prescriptionId);
        boolean recorded = doseReader.existsRecordOfPrescriptions(List.of(prescription.getId()));
        LocalDateTime now = LocalDateTime.now();

        prescription.delete(recorded, now);
        prescriptionDoseTimeRepository
            .findAllByPrescriptionIdAndStatus(prescription.getId(), EntityStatus.ACTIVE)
            .forEach(doseTime -> doseTime.delete(now));
        deleteDoses(List.of(prescription.getId()), now);
    }

    @Transactional
    public void end(Long petId, Long prescriptionId) {
        Prescription prescription = prescriptionReader.findActive(petId, prescriptionId);

        LocalDateTime now = LocalDateTime.now();

        prescription.end(now);
        doseManager.deleteRemaining(prescription.getId(), now);
    }

    @Transactional
    public void reactivate(Long petId, Long prescriptionId) {
        Prescription prescription = prescriptionReader.findEnded(petId, prescriptionId);
        rejectAlreadyActive(petId, prescription.getMedicineId());

        prescription.reactivate(LocalDate.now());
    }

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

    @EventListener
    @Transactional
    public void endAllOfPet(PetSentToStar petSentToStar) {
        // 별로 보내기 전에 종료한 처방의 복용도 남아 있어, 종료한 처방까지 읽는다.
        List<Prescription> prescriptions = prescriptionRepository.findAllByPetIdAndStatus(
            petSentToStar.petId(),
            EntityStatus.ACTIVE
        );
        prescriptions.stream()
            .filter(Prescription::isInProgress)
            .forEach(prescription -> prescription.end(petSentToStar.sentToStarAt()));

        List<Long> prescriptionIds = prescriptions.stream()
            .map(Prescription::getId)
            .toList();
        doseManager.deletePending(prescriptionIds, petSentToStar.sentToStarAt());
    }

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
        rejectPetWithRecords(prescriptionIds);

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

    private void rejectPetWithRecords(List<Long> prescriptionIds) {
        boolean recorded = doseReader.existsRecordOfPrescriptions(prescriptionIds);
        if (recorded) {
            throw new CustomException(ErrorCode.PET_HAS_RECORDS);
        }
    }

    private List<DoseTime> toDoseTimes(List<NewDoseTime> doseTimes) {
        return doseTimes.stream()
            .map(doseTime -> new DoseTime(doseTime.time(), doseTime.amount()))
            .sorted(Comparator.comparing(DoseTime::time))
            .toList();
    }

    private void saveDoseTimes(Long prescriptionId, List<DoseTime> doseTimes) {
        prescriptionDoseTimeRepository.saveAll(
            doseTimes.stream()
                .map(doseTime -> PrescriptionDoseTime.create(prescriptionId, doseTime))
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
