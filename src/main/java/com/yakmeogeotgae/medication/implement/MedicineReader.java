package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MedicineReader {

    private final MedicineRepository medicineRepository;

    /** 가족의 약 목록에서 약 하나를 찾는다. 없거나 다른 가족의 약이면 거절한다(R-MED-1). */
    public Medicine findInFamily(Long familyId, Long medicineId) {
        return medicineRepository.findByIdAndFamilyIdAndStatus(medicineId, familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

}
