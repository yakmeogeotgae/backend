package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MedicineReader {

    private final MedicineRepository medicineRepository;

    public Medicine findInFamily(Long familyId, Long medicineId) {
        return medicineRepository.findByIdAndFamilyIdAndStatus(medicineId, familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 삭제한 약도 있다. 약의 삭제와 처방 걸기가 겹치면 삭제한 약을 가리키는 처방이 남는다. */
    public Medicine findPrescribed(Long medicineId) {
        return medicineRepository.findById(medicineId).orElseThrow();
    }

    /** 삭제한 약도 있다. */
    public List<Medicine> findPrescribed(List<Long> medicineIds) {
        return medicineRepository.findAllById(medicineIds);
    }

    public List<Medicine> findByFamily(Long familyId) {
        return medicineRepository.findAllByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE);
    }

}
