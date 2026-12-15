package com.yakmeogeotgae.medication.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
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

    private final FamilyReader familyReader;
    private final MedicineManager medicineManager;
    private final MedicineReader medicineReader;

    public Medicine registerMedicine(Long memberId, Long familyId, NewMedicine newMedicine) {
        Family family = familyReader.findAsMember(familyId, memberId);
        Medicine medicine = medicineManager.register(family.getId(), newMedicine);

        log.info(
            "[MedicineService] 약 등록 - medicineId={}, familyId={}, memberId={}",
            medicine.getId(),
            family.getId(),
            memberId
        );

        return medicine;
    }

    public List<Medicine> findMedicines(Long memberId, Long familyId) {
        Family family = familyReader.findAsMember(familyId, memberId);
        List<Medicine> medicines = medicineReader.findByFamily(family.getId());

        return medicines;
    }

    public Medicine updateMedicine(Long memberId, Long familyId, UpdateMedicine updateMedicine) {
        Family family = familyReader.findAsMember(familyId, memberId);
        Medicine medicine = medicineManager.update(family.getId(), updateMedicine);

        log.info(
            "[MedicineService] 약 수정 - medicineId={}, familyId={}, memberId={}",
            medicine.getId(),
            family.getId(),
            memberId
        );

        return medicine;
    }

    public void deleteMedicine(Long memberId, Long familyId, Long medicineId) {
        Family family = familyReader.findForLeader(familyId, memberId);
        medicineManager.delete(family.getId(), medicineId);

        log.info(
            "[MedicineService] 약 삭제 - medicineId={}, familyId={}, memberId={}",
            medicineId,
            family.getId(),
            memberId
        );
    }

}
