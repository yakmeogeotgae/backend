package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.dto.result.DailyDoseMark;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.dto.result.DoseToNudge;
import com.yakmeogeotgae.medication.dto.result.DoseToRemind;
import com.yakmeogeotgae.medication.dto.result.GivenDose;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseWithPetAndPrescription;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.domain.PetLifeStatus;
import com.yakmeogeotgae.pet.implement.PetReader;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DoseReader {

    private final DoseRepository doseRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final DoseRecordReader doseRecordReader;
    private final MedicineReader medicineReader;
    private final PetReader petReader;

    /** 종료한 처방의 복용은 찾고 삭제한 처방의 복용은 찾지 않는다. */
    public List<Dose> findScheduledOn(List<Pet> pets, LocalDate date) {
        return findScheduledBetween(pets, date, date.plusDays(1));
    }

    /** 종료한 처방의 복용은 찾고 삭제한 처방의 복용은 찾지 않는다. */
    public List<DailyDoseMark> findMarksIn(List<Pet> pets, YearMonth month, LocalDateTime now) {
        List<Dose> doses = findScheduledIn(pets, month);
        Map<Long, DoseRecordType> recordTypes = doseRecordReader.findTypes(doses);

        return DailyDoseMark.of(doses, recordTypes, now);
    }

    /**
     * 같은 복용에 기록하거나 취소하는 요청이 겹치면 뒤의 요청이 앞의 결과를 보도록 행을 쓰기 잠금으로 읽는다. 트랜잭션 안에서 부른다. 처방이 종료됐거나 반려동물을 별로 보냈어도 찾는다.
     */
    public Dose findToChangeRecord(Long familyId, Long doseId) {
        return doseRepository.findForUpdateInFamily(doseId, familyId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    /** 알림에 쓸 값을 찾는다. 기록을 취소했거나 처방을 삭제했어도 찾는다. */
    public GivenDose findGiven(Long doseId) {
        Dose dose = doseRepository.findById(doseId).orElseThrow();
        Prescription prescription = prescriptionRepository.findById(dose.getPrescriptionId()).orElseThrow();
        Pet pet = petReader.findPrescribed(prescription.getPetId());
        Medicine medicine = medicineReader.findPrescribed(prescription.getMedicineId());

        return GivenDose.of(pet, medicine);
    }

    /** 지금이 예정 시각이거나 놓침이 되는 때인 복용을 모든 가족에서 찾는다. 기록이 있거나 처방을 종료한 복용은 찾지 않는다. */
    public List<DoseToRemind> findToRemind(LocalDateTime now) {
        List<LocalDateTime> scheduledAts = Dose.scheduledAtsToRemind(now);

        return doseRepository
            .findUnrecordedScheduledAt(scheduledAts, PrescriptionProgressStatus.ACTIVE, EntityStatus.ACTIVE)
            .stream()
            .map(found -> DoseToRemind.of(found.getDose(), found.getPet(), found.getMedicine(), now))
            .toList();
    }

    /** 별로 보낸 반려동물의 복용은 찾지 않는다. 기록이 있거나 처방을 종료한 복용은 찾는다. */
    public DoseToNudge findToNudge(Long familyId, Long doseId) {
        DoseWithPetAndPrescription found = doseRepository
            .findInFamilyByPetLifeStatus(doseId, familyId, PetLifeStatus.WITH_FAMILY, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
        DoseRecordSummary record = doseRecordReader.findPrevious(doseId)
            .map(doseRecordReader::findSummary)
            .orElse(null);

        return DoseToNudge.of(found.getDose(), found.getPet(), found.getPrescription(), record);
    }

    private List<Dose> findScheduledIn(List<Pet> pets, YearMonth month) {
        return findScheduledBetween(pets, month.atDay(1), month.plusMonths(1).atDay(1));
    }

    private List<Dose> findScheduledBetween(List<Pet> pets, LocalDate from, LocalDate until) {
        List<Long> petIds = pets.stream()
            .map(Pet::getId)
            .toList();

        return doseRepository.findScheduledBetweenOfPets(
            petIds,
            from.atStartOfDay(),
            until.atStartOfDay(),
            EntityStatus.ACTIVE
        );
    }

}
