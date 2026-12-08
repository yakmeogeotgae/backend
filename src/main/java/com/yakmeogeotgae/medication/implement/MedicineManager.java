package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.MedicineName;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.input.NewMedicine;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class MedicineManager {

    private final MedicineRepository medicineRepository;

    /** 약을 가족의 약 목록에 등록한다. 같은 가족에 영문 대소문자를 무시하고 같은 이름이 있으면 거절한다(R-MED-2). */
    public Medicine register(Long familyId, NewMedicine newMedicine) {
        MedicineName medicineName = new MedicineName(newMedicine.name());

        if (medicineRepository.existsByFamilyIdAndNameIgnoreCase(familyId, medicineName.value(), EntityStatus.ACTIVE)) {
            throw new CustomException(ErrorCode.MEDICINE_NAME_DUPLICATED);
        }

        return medicineRepository.save(
            Medicine.register(familyId, medicineName, newMedicine.unit(), newMedicine.memo())
        );
    }

}
