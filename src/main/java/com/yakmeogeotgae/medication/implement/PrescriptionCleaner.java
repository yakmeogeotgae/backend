package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.pet.domain.PetDeleted;
import com.yakmeogeotgae.pet.domain.PetSentToStar;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 스케줄과 반려동물의 이벤트를 받아 처방 여럿을 종료하거나 삭제한다. 처방 하나를 바꾸는 요청은 {@link PrescriptionManager}가 맡는다. */
@Component
@RequiredArgsConstructor
public class PrescriptionCleaner {

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;
    private final DoseRecordReader doseRecordReader;
    private final DoseManager doseManager;

    @Transactional
    public int endAllPastEndDate() {
        LocalDateTime now = LocalDateTime.now();

        List<Prescription> prescriptions = prescriptionRepository.findAllByEndDateBeforeAndProgressStatusAndStatus(
            now.toLocalDate(),
            PrescriptionProgressStatus.ACTIVE,
            EntityStatus.ACTIVE
        );

        prescriptions.forEach(prescription -> prescription.end(now));

        return prescriptions.size();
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
        validateNoRecords(prescriptionIds);

        List<PrescriptionDoseTime> doseTimes = prescriptionDoseTimeRepository.findAllByPrescriptionIdInAndStatus(
            prescriptionIds,
            EntityStatus.ACTIVE
        );
        LocalDateTime now = LocalDateTime.now();

        prescriptions.forEach(prescription -> prescription.delete(now));
        doseTimes.forEach(doseTime -> doseTime.delete(now));
        doseManager.deleteAll(prescriptionIds, now);
    }

    private void validateNoRecords(List<Long> prescriptionIds) {
        boolean recorded = doseRecordReader.existsByPrescriptions(prescriptionIds);
        if (recorded) {
            throw new CustomException(ErrorCode.PET_HAS_RECORDS);
        }
    }

}
