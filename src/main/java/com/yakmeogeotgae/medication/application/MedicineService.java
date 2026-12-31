package com.yakmeogeotgae.medication.application;

import com.yakmeogeotgae.family.implement.FamilyValidator;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.dto.command.NewMedicine;
import com.yakmeogeotgae.medication.dto.command.UpdateMedicine;
import com.yakmeogeotgae.medication.implement.MedicineManager;
import com.yakmeogeotgae.medication.implement.MedicineReader;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class MedicineService {

    private final FamilyValidator familyValidator;
    private final MedicineManager medicineManager;
    private final MedicineReader medicineReader;

    public Medicine registerMedicine(Long memberId, Long familyId, NewMedicine newMedicine) {
        familyValidator.validateMember(familyId, memberId);

        Medicine medicine = medicineManager.register(familyId, newMedicine);

        log.info(
            "[MedicineService] 약 등록 - medicineId={}, familyId={}, memberId={}",
            medicine.getId(),
            familyId,
            memberId
        );

        return medicine;
    }

    public List<Medicine> findMedicines(Long memberId, Long familyId) {
        familyValidator.validateMember(familyId, memberId);

        return medicineReader.findByFamily(familyId);
    }

    public Medicine updateMedicine(Long memberId, Long familyId, UpdateMedicine updateMedicine) {
        familyValidator.validateMember(familyId, memberId);

        Medicine medicine = medicineManager.update(familyId, updateMedicine);

        log.info(
            "[MedicineService] 약 수정 - medicineId={}, familyId={}, memberId={}",
            medicine.getId(),
            familyId,
            memberId
        );

        return medicine;
    }

    public void deleteMedicine(Long memberId, Long familyId, Long medicineId) {
        familyValidator.validateLeader(familyId, memberId);

        medicineManager.delete(familyId, medicineId);

        log.info(
            "[MedicineService] 약 삭제 - medicineId={}, familyId={}, memberId={}",
            medicineId,
            familyId,
            memberId
        );
    }

}
