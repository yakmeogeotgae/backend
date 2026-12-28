package com.yakmeogeotgae.medication.application;

import com.yakmeogeotgae.family.implement.FamilyValidator;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.dto.command.NewPrescription;
import com.yakmeogeotgae.medication.dto.command.UpdatePrescription;
import com.yakmeogeotgae.medication.dto.result.PrescriptionDetail;
import com.yakmeogeotgae.medication.implement.MedicineReader;
import com.yakmeogeotgae.medication.implement.PrescriptionManager;
import com.yakmeogeotgae.medication.implement.PrescriptionReader;
import com.yakmeogeotgae.pet.implement.PetValidator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrescriptionService {

    private final FamilyValidator familyValidator;
    private final PetValidator petValidator;
    private final MedicineReader medicineReader;
    private final PrescriptionManager prescriptionManager;
    private final PrescriptionReader prescriptionReader;

    public PrescriptionDetail prescribe(
        Long memberId,
        Long familyId,
        Long petId,
        NewPrescription newPrescription
    ) {
        familyValidator.validateMember(familyId, memberId);
        petValidator.validateWithFamily(familyId, petId);

        Medicine medicine = medicineReader.findInFamily(familyId, newPrescription.medicineId());
        PrescriptionDetail prescribed = prescriptionManager.prescribe(petId, medicine, newPrescription);

        log.info(
            "[PrescriptionService] 처방 걸기 - prescriptionId={}, petId={}, medicineId={}, memberId={}",
            prescribed.prescription().getId(),
            petId,
            medicine.getId(),
            memberId
        );

        return prescribed;
    }

    public PrescriptionDetail updatePrescription(
        Long memberId,
        Long familyId,
        Long petId,
        UpdatePrescription updatePrescription
    ) {
        familyValidator.validateMember(familyId, memberId);
        petValidator.validateWithFamily(familyId, petId);

        PrescriptionDetail updated = prescriptionManager.update(petId, updatePrescription);

        log.info(
            "[PrescriptionService] 처방 수정 - prescriptionId={}, petId={}, memberId={}",
            updated.prescription().getId(),
            petId,
            memberId
        );

        return updated;
    }

    public List<PrescriptionDetail> findPrescriptions(Long memberId, Long familyId, Long petId) {
        familyValidator.validateMember(familyId, memberId);
        petValidator.validateWithFamily(familyId, petId);

        return prescriptionReader.findDetailsByPet(petId);
    }

    public void deletePrescription(Long memberId, Long familyId, Long petId, Long prescriptionId) {
        familyValidator.validateMember(familyId, memberId);
        petValidator.validateWithFamily(familyId, petId);

        prescriptionManager.delete(petId, prescriptionId);

        log.info(
            "[PrescriptionService] 처방 삭제 - prescriptionId={}, petId={}, memberId={}",
            prescriptionId,
            petId,
            memberId
        );
    }

    public void endPrescription(Long memberId, Long familyId, Long petId, Long prescriptionId) {
        familyValidator.validateMember(familyId, memberId);
        petValidator.validateWithFamily(familyId, petId);

        prescriptionManager.end(petId, prescriptionId);

        log.info(
            "[PrescriptionService] 처방 종료 - prescriptionId={}, petId={}, memberId={}",
            prescriptionId,
            petId,
            memberId
        );
    }

    public void reactivatePrescription(Long memberId, Long familyId, Long petId, Long prescriptionId) {
        familyValidator.validateMember(familyId, memberId);
        petValidator.validateWithFamily(familyId, petId);

        prescriptionManager.reactivate(petId, prescriptionId);

        log.info(
            "[PrescriptionService] 처방 다시 활성화 - prescriptionId={}, petId={}, memberId={}",
            prescriptionId,
            petId,
            memberId
        );
    }

}
