package com.yakmeogeotgae.medication.application;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.implement.FamilyReader;
import com.yakmeogeotgae.medication.application.dto.DailyDoseMark;
import com.yakmeogeotgae.medication.application.dto.DoseDetail;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.implement.DoseManager;
import com.yakmeogeotgae.medication.implement.DoseReader;
import com.yakmeogeotgae.medication.implement.MedicineReader;
import com.yakmeogeotgae.medication.implement.PrescriptionReader;
import com.yakmeogeotgae.medication.implement.dto.DoseRecordSummary;
import com.yakmeogeotgae.medication.input.FindDose;
import com.yakmeogeotgae.medication.input.FindDoseMark;
import com.yakmeogeotgae.medication.input.NewDoseRecord;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.implement.PetReader;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class DoseService {

    private final FamilyReader familyReader;
    private final PetReader petReader;
    private final PrescriptionReader prescriptionReader;
    private final DoseReader doseReader;
    private final DoseManager doseManager;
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
        List<Long> doseIds = doses.stream()
            .map(Dose::getId)
            .toList();
        Map<Long, DoseRecordSummary> records = doseReader.findRecordSummaries(doseIds);

        return DoseDetail.of(doses, pets, prescriptions, medicines, records, now);
    }

    public List<DailyDoseMark> findDoseMarks(Long memberId, Long familyId, FindDoseMark findDoseMark) {
        LocalDateTime now = LocalDateTime.now();
        YearMonth month = Objects.requireNonNullElse(findDoseMark.month(), YearMonth.from(now));

        Family family = familyReader.findAsMember(familyId, memberId);
        List<Pet> pets = petReader.findForRecords(family.getId(), findDoseMark.petId());
        List<Long> petIds = pets.stream()
            .map(Pet::getId)
            .toList();
        List<Prescription> prescriptions = prescriptionReader.findByPets(petIds);
        List<Long> prescriptionIds = prescriptions.stream()
            .map(Prescription::getId)
            .toList();
        List<Dose> doses = doseReader.findScheduledIn(prescriptionIds, month);
        List<Long> doseIds = doses.stream()
            .map(Dose::getId)
            .toList();
        Map<Long, DoseRecordType> recordTypes = doseReader.findRecordTypes(doseIds);

        return DailyDoseMark.of(doses, recordTypes, now);
    }

    /** 복용의 잠금과 기록의 저장이 같은 트랜잭션이어야 겹친 요청의 뒤 요청이 앞의 기록을 본다. */
    @Transactional
    public DoseRecordSummary recordDose(Long memberId, Long familyId, Long doseId, NewDoseRecord newDoseRecord) {
        LocalDateTime now = LocalDateTime.now();

        Family family = familyReader.findAsMember(familyId, memberId);
        Dose dose = doseReader.findForRecord(family.getId(), doseId);
        doseManager.record(dose, memberId, newDoseRecord.type(), newDoseRecord.reason(), now);
        DoseRecordSummary record = doseReader.findRecordSummary(dose.getId());

        log.info(
            "[DoseService] 복용 기록 - doseId={}, type={}, memberId={}",
            dose.getId(),
            newDoseRecord.type(),
            memberId
        );

        return record;
    }

}
