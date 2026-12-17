package com.yakmeogeotgae.medication.application;

import com.yakmeogeotgae.family.implement.FamilyValidator;
import com.yakmeogeotgae.medication.dto.command.NewDoseRecord;
import com.yakmeogeotgae.medication.dto.query.FindDose;
import com.yakmeogeotgae.medication.dto.query.FindDoseMark;
import com.yakmeogeotgae.medication.dto.result.DailyDoseMark;
import com.yakmeogeotgae.medication.dto.result.DoseDetail;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.implement.DoseDetailReader;
import com.yakmeogeotgae.medication.implement.DoseManager;
import com.yakmeogeotgae.medication.implement.DoseReader;
import com.yakmeogeotgae.pet.domain.Pet;
import com.yakmeogeotgae.pet.implement.PetReader;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class DoseService {

    private final FamilyValidator familyValidator;
    private final PetReader petReader;
    private final DoseReader doseReader;
    private final DoseDetailReader doseDetailReader;
    private final DoseManager doseManager;

    public List<DoseDetail> findDoses(Long memberId, Long familyId, FindDose findDose) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate date = findDose.dateOrToday(now);

        familyValidator.validateMember(familyId, memberId);

        List<Pet> pets = petReader.findForRecords(familyId, findDose.petId());

        return doseDetailReader.findOn(pets, date, now);
    }

    public List<DailyDoseMark> findDoseMarks(Long memberId, Long familyId, FindDoseMark findDoseMark) {
        LocalDateTime now = LocalDateTime.now();
        YearMonth month = findDoseMark.monthOrThisMonth(now);

        familyValidator.validateMember(familyId, memberId);

        List<Pet> pets = petReader.findForRecords(familyId, findDoseMark.petId());

        return doseReader.findMarksIn(pets, month, now);
    }

    public DoseRecordSummary recordDose(Long memberId, Long familyId, Long doseId, NewDoseRecord newDoseRecord) {
        LocalDateTime now = LocalDateTime.now();

        familyValidator.validateMember(familyId, memberId);

        DoseRecordSummary record = doseManager.record(familyId, doseId, memberId, newDoseRecord, now);

        log.info(
            "[DoseService] 복용 기록 - doseId={}, type={}, memberId={}",
            doseId,
            newDoseRecord.type(),
            memberId
        );

        return record;
    }

    public void cancelDoseRecord(Long memberId, Long familyId, Long doseId) {
        LocalDateTime now = LocalDateTime.now();

        familyValidator.validateMember(familyId, memberId);

        doseManager.cancelRecord(familyId, doseId, memberId, now);

        log.info("[DoseService] 복용 기록 취소 - doseId={}, memberId={}", doseId, memberId);
    }

}
