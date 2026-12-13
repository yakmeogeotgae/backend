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

    /** 가족의 약 목록에서 약 하나를 찾는다. 없거나 다른 가족의 약이면 거절한다(R-MED-1). */
    public Medicine findInFamily(Long familyId, Long medicineId) {
        return medicineRepository.findByIdAndFamilyIdAndStatus(medicineId, familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 가족의 약 목록을 찾는다. 다른 가족의 약은 없다(R-MED-1). 순서는 정하지 않았다. */
    public List<Medicine> findByFamily(Long familyId) {
        return medicineRepository.findAllByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE);
    }

}
