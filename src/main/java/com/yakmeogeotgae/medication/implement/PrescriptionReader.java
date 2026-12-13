package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PrescriptionReader {

    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;

    /** 반려동물의 처방 하나를 찾는다. 없거나 다른 반려동물의 처방이면 거절한다. */
    public Prescription findOfPet(Long petId, Long prescriptionId) {
        return prescriptionRepository.findByIdAndPetIdAndStatus(prescriptionId, petId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 반려동물의 진행 중인 처방을 찾는다. */
    public Prescription findActive(Long petId, Long prescriptionId) {
        return findByProgressStatus(petId, prescriptionId, PrescriptionProgressStatus.ACTIVE);
    }

    /** 반려동물의 종료한 처방을 찾는다. */
    public Prescription findEnded(Long petId, Long prescriptionId) {
        return findByProgressStatus(petId, prescriptionId, PrescriptionProgressStatus.ENDED);
    }

    /** 그 약의 처방이 있는지 확인한다. 종료한 처방도 센다(RX-19). */
    public boolean existsByMedicine(Long medicineId) {
        return prescriptionRepository.existsByMedicineIdAndStatus(medicineId, EntityStatus.ACTIVE);
    }

    /** 처방의 복용 시각을 이른 시각부터 찾는다. */
    public List<DoseTime> findDoseTimes(Long prescriptionId) {
        return prescriptionDoseTimeRepository
            .findAllByPrescriptionIdAndStatusOrderByDoseTime_TimeAsc(prescriptionId, EntityStatus.ACTIVE)
            .stream()
            .map(PrescriptionDoseTime::getDoseTime)
            .toList();
    }

    private Prescription findByProgressStatus(
        Long petId,
        Long prescriptionId,
        PrescriptionProgressStatus progressStatus
    ) {
        return prescriptionRepository
            .findByIdAndPetIdAndProgressStatusAndStatus(prescriptionId, petId, progressStatus, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

}
