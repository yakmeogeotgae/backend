package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.MedicineName;
import com.yakmeogeotgae.medication.dto.command.NewMedicine;
import com.yakmeogeotgae.medication.dto.command.UpdateMedicine;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class MedicineManager {

    private static final int MEDICINE_LIMIT = 50;

    private final MedicineRepository medicineRepository;
    private final MedicineReader medicineReader;
    private final PrescriptionReader prescriptionReader;

    public Medicine register(Long familyId, NewMedicine newMedicine) {
        MedicineName medicineName = new MedicineName(newMedicine.name());

        validateMedicineLimit(familyId);

        if (medicineRepository.existsByFamilyIdAndNameIgnoreCase(familyId, medicineName.value(), EntityStatus.ACTIVE)) {
            throw new CustomException(ErrorCode.MEDICINE_NAME_DUPLICATED);
        }

        return medicineRepository.save(
            Medicine.register(familyId, medicineName, newMedicine.unit(), newMedicine.memo())
        );
    }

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

    @Transactional
    public void delete(Long familyId, Long medicineId) {
        Medicine medicine = medicineReader.findInFamily(familyId, medicineId);

        boolean prescribed = prescriptionReader.existsByMedicine(medicine.getId());
        medicine.delete(prescribed, LocalDateTime.now());
    }

    private void validateMedicineLimit(Long familyId) {
        if (medicineRepository.countByFamilyIdAndStatus(familyId, EntityStatus.ACTIVE) >= MEDICINE_LIMIT) {
            throw new CustomException(ErrorCode.MEDICINE_LIMIT_REACHED);
        }
    }

}
