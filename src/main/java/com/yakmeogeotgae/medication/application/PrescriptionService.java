package com.yakmeogeotgae.medication.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.dto.command.NewPrescription;
import com.yakmeogeotgae.medication.dto.command.UpdatePrescription;
import com.yakmeogeotgae.medication.dto.result.PrescriptionDetail;
import com.yakmeogeotgae.medication.implement.MedicineReader;
import com.yakmeogeotgae.medication.implement.PrescriptionManager;
import com.yakmeogeotgae.medication.implement.PrescriptionReader;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.implement.PetReader;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class PrescriptionService {

    private final FamilyReader familyReader;
    private final PetReader petReader;
    private final MedicineReader medicineReader;
    private final PrescriptionManager prescriptionManager;
    private final PrescriptionReader prescriptionReader;

    public PrescriptionDetail prescribe(
        Long memberId,
        Long familyId,
        Long petId,
        NewPrescription newPrescription
    ) {
        Family family = familyReader.findAsMember(familyId, memberId);
        Pet pet = petReader.findInFamily(family.getId(), petId);
        Medicine medicine = medicineReader.findInFamily(family.getId(), newPrescription.medicineId());
        PrescriptionDetail prescribed = prescriptionManager.prescribe(pet.getId(), medicine, newPrescription);

        log.info(
            "[PrescriptionService] 처방 걸기 - prescriptionId={}, petId={}, medicineId={}, memberId={}",
            prescribed.prescription().getId(),
            pet.getId(),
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
        Family family = familyReader.findAsMember(familyId, memberId);
        Pet pet = petReader.findInFamily(family.getId(), petId);
        PrescriptionDetail updated = prescriptionManager.update(pet.getId(), updatePrescription);

        log.info(
            "[PrescriptionService] 처방 수정 - prescriptionId={}, petId={}, memberId={}",
            updated.prescription().getId(),
            pet.getId(),
            memberId
        );

        return updated;
    }

    public List<PrescriptionDetail> findPrescriptions(Long memberId, Long familyId, Long petId) {
        Family family = familyReader.findAsMember(familyId, memberId);
        Pet pet = petReader.findInFamily(family.getId(), petId);
        List<PrescriptionDetail> details = prescriptionReader.findDetailsByPet(pet.getId());

        return details;
    }

    public void deletePrescription(Long memberId, Long familyId, Long petId, Long prescriptionId) {
        Family family = familyReader.findAsMember(familyId, memberId);
        Pet pet = petReader.findInFamily(family.getId(), petId);
        prescriptionManager.delete(pet.getId(), prescriptionId);

        log.info(
            "[PrescriptionService] 처방 삭제 - prescriptionId={}, petId={}, memberId={}",
            prescriptionId,
            pet.getId(),
            memberId
        );
    }

    public void endPrescription(Long memberId, Long familyId, Long petId, Long prescriptionId) {
        Family family = familyReader.findAsMember(familyId, memberId);
        Pet pet = petReader.findInFamily(family.getId(), petId);

        prescriptionManager.end(pet.getId(), prescriptionId);

        log.info(
            "[PrescriptionService] 처방 종료 - prescriptionId={}, petId={}, memberId={}",
            prescriptionId,
            pet.getId(),
            memberId
        );
    }

    public void reactivatePrescription(Long memberId, Long familyId, Long petId, Long prescriptionId) {
        Family family = familyReader.findAsMember(familyId, memberId);
        Pet pet = petReader.findInFamily(family.getId(), petId);

        prescriptionManager.reactivate(pet.getId(), prescriptionId);

        log.info(
            "[PrescriptionService] 처방 다시 활성화 - prescriptionId={}, petId={}, memberId={}",
            prescriptionId,
            pet.getId(),
            memberId
        );
    }

}
