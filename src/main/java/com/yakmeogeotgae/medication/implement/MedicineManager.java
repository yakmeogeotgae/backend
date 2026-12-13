package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.MedicineName;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.input.NewMedicine;
import com.yakmeogeotgae.medication.input.UpdateMedicine;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class MedicineManager {

    private final MedicineRepository medicineRepository;
    private final MedicineReader medicineReader;
    private final PrescriptionReader prescriptionReader;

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

    /** 가족의 약 하나를 고친다. 같은 가족의 다른 약과 영문 대소문자를 무시하고 같은 이름이면 거절한다(R-MED-2). */
    @Transactional
    public Medicine update(Long familyId, UpdateMedicine updateMedicine) {
        Medicine medicine = medicineReader.findInFamily(familyId, updateMedicine.medicineId());
        MedicineName medicineName = new MedicineName(updateMedicine.name());

        if (medicineRepository.existsByFamilyIdAndNameIgnoreCaseAndIdNot(
            familyId,
            medicineName.value(),
            medicine.getId(),
            EntityStatus.ACTIVE
        )) {
            throw new CustomException(ErrorCode.MEDICINE_NAME_DUPLICATED);
        }

        boolean prescribed = prescriptionReader.existsByMedicine(medicine.getId());
        medicine.update(medicineName, updateMedicine.unit(), updateMedicine.memo(), prescribed);

        return medicine;
    }

}
