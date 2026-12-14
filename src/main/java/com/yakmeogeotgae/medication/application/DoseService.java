package com.yakmeogeotgae.medication.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.medication.application.dto.DoseDetail;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.implement.DoseReader;
import com.yakmeogeotgae.medication.implement.MedicineReader;
import com.yakmeogeotgae.medication.implement.PrescriptionReader;
import com.yakmeogeotgae.medication.input.FindDose;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.implement.PetReader;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DoseService {

    private final FamilyReader familyReader;
    private final PetReader petReader;
    private final PrescriptionReader prescriptionReader;
    private final DoseReader doseReader;
    private final MedicineReader medicineReader;

    public List<DoseDetail> findDoses(Long memberId, Long familyId, FindDose findDose) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate date = Objects.requireNonNullElse(findDose.date(), now.toLocalDate());

        Family family = familyReader.findAsMember(familyId, memberId);
        List<Pet> pets = petReader.findForRecords(family.getId(), findDose.petId());
        List<Long> petIds = pets.stream()
            .map(Pet::getId)
            .toList();
        List<Prescription> prescriptions = prescriptionReader.findByPets(petIds);
        List<Long> prescriptionIds = prescriptions.stream()
            .map(Prescription::getId)
            .toList();
        List<Dose> doses = doseReader.findScheduledOn(prescriptionIds, date);
        List<Long> medicineIds = prescriptions.stream()
            .map(Prescription::getMedicineId)
            .distinct()
            .toList();
        List<Medicine> medicines = medicineReader.findPrescribed(medicineIds);

        return DoseDetail.of(doses, pets, prescriptions, medicines, now);
    }

}
