package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.domain.Medicine;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionProgressStatus;
import com.yakmeogeotgae.medication.dto.result.DoseDetail;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.dto.result.DoseToNudge;
import com.yakmeogeotgae.medication.dto.result.DoseToRemind;
import com.yakmeogeotgae.medication.dto.result.GivenDose;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseWithPetAndPrescription;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.implement.MemberReader;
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
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class DoseReader {

    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final MedicineReader medicineReader;
    private final PetReader petReader;
    private final MemberReader memberReader;

    /** 종료한 처방의 복용은 찾고 삭제한 처방의 복용은 찾지 않는다. */
    public List<DoseDetail> findDetailsOn(List<Pet> pets, LocalDate date, LocalDateTime now) {
        List<Dose> doses = findScheduledBetween(pets, date, date.plusDays(1));
        List<Long> prescriptionIds = doses.stream()
            .map(Dose::getPrescriptionId)
            .distinct()
            .toList();
        List<Prescription> prescriptions = prescriptionRepository.findAllById(prescriptionIds);
        List<Long> medicineIds = prescriptions.stream()
            .map(Prescription::getMedicineId)
            .distinct()
            .toList();
        List<Medicine> medicines = medicineReader.findPrescribed(medicineIds);
        Map<Long, DoseRecordSummary> records = findRecordSummaries(doses);

        return DoseDetail.of(doses, pets, prescriptions, medicines, records, now);
    }

    /** 종료한 처방의 복용은 찾고 삭제한 처방의 복용은 찾지 않는다. */
    public List<Dose> findScheduledIn(List<Pet> pets, YearMonth month) {
        List<Dose> doses = findScheduledBetween(pets, month.atDay(1), month.plusMonths(1).atDay(1));

        return doses;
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
        List<DoseToRemind> doses = doseRepository
            .findUnrecordedScheduledAt(scheduledAts, PrescriptionProgressStatus.ACTIVE, EntityStatus.ACTIVE)
            .stream()
            .map(found -> DoseToRemind.of(found.getDose(), found.getPet(), found.getMedicine(), now))
            .toList();

        return doses;
    }

    /** 별로 보낸 반려동물의 복용은 찾지 않는다. 기록이 있거나 처방을 종료한 복용은 찾는다. */
    public DoseToNudge findToNudge(Long familyId, Long doseId) {
        DoseWithPetAndPrescription found = doseRepository
            .findInFamilyByPetLifeStatus(doseId, familyId, PetLifeStatus.WITH_FAMILY, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
        DoseRecordSummary record = findPreviousRecord(doseId)
            .map(this::findRecordSummary)
            .orElse(null);

        return DoseToNudge.of(found.getDose(), found.getPet(), found.getPrescription(), record);
    }

    public boolean existsRecordOfPrescriptions(List<Long> prescriptionIds) {
        boolean recorded = doseRecordRepository.existsByPrescriptionIds(prescriptionIds, EntityStatus.ACTIVE);

        return recorded;
    }

    public DoseRecord findRecord(Long doseId) {
        return doseRecordRepository.findByDoseIdAndStatus(doseId, EntityStatus.ACTIVE)
            .orElseThrow(() -> new CustomException(ErrorCode.DEFAULT_NOT_FOUND));
    }

    public Optional<DoseRecord> findPreviousRecord(Long doseId) {
        Optional<DoseRecord> previous = doseRecordRepository.findByDoseIdAndStatus(doseId, EntityStatus.ACTIVE);

        return previous;
    }

    public DoseRecordSummary findRecordSummary(DoseRecord doseRecord) {
        Member recorder = memberReader.findForRecords(List.of(doseRecord.getRecorderId()))
            .getFirst();

        return DoseRecordSummary.of(doseRecord, recorder);
    }

    /** 누른 사람이 필요 없을 때 쓴다. 기록이 없는 복용은 결과에 없다. */
    public Map<Long, DoseRecordType> findRecordTypes(List<Dose> doses) {
        List<Long> doseIds = doses.stream()
            .map(Dose::getId)
            .toList();

        return doseRecordRepository.findAllByDoseIdInAndStatus(doseIds, EntityStatus.ACTIVE)
            .stream()
            .collect(Collectors.toMap(DoseRecord::getDoseId, DoseRecord::getType));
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

    /** 기록이 없는 복용은 결과에 없다. */
    private Map<Long, DoseRecordSummary> findRecordSummaries(List<Dose> doses) {
        List<Long> doseIds = doses.stream()
            .map(Dose::getId)
            .toList();
        List<DoseRecord> records = doseRecordRepository.findAllByDoseIdInAndStatus(doseIds, EntityStatus.ACTIVE);
        List<Long> recorderIds = records.stream()
            .map(DoseRecord::getRecorderId)
            .distinct()
            .toList();
        Map<Long, Member> recorders = memberReader.findForRecords(recorderIds)
            .stream()
            .collect(Collectors.toMap(Member::getId, Function.identity()));

        return records.stream()
            .collect(
                Collectors.toMap(
                    DoseRecord::getDoseId,
                    record -> DoseRecordSummary.of(record, recorders.get(record.getRecorderId()))
                )
            );
    }

}
