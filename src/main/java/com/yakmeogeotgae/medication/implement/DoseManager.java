package com.yakmeogeotgae.medication.implement;

import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseGiven;
import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.Prescription;
import com.yakmeogeotgae.medication.domain.PrescriptionDoseTime;
import com.yakmeogeotgae.medication.dto.command.NewDoseRecord;
import com.yakmeogeotgae.medication.dto.result.DoseRecordSummary;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@RequiredArgsConstructor
public class DoseManager {

    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;
    private final PrescriptionReader prescriptionReader;
    private final DoseReader doseReader;
    private final DoseRecordReader doseRecordReader;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public int scheduleToday() {
        LocalDate today = LocalDate.now();
        List<Long> prescriptionIds = prescriptionReader.findToSchedule(today)
            .stream()
            .map(Prescription::getId)
            .toList();
        // 서버가 켜질 때 늦게 만들어도 0시의 작업과 결과가 같게, 0시의 작업이 실행되는 때보다 먼저 생긴 복용 시각만 쓴다.
        LocalDateTime midnightRunAt = today.atTime(0, 0, 10);
        List<PrescriptionDoseTime> doseTimes = prescriptionReader.findPrescriptionDoseTimes(prescriptionIds)
            .stream()
            .filter(doseTime -> doseTime.isCreatedBefore(midnightRunAt))
            .toList();
        List<Dose> doses = newDoses(prescriptionIds, doseTimes, today);

        doseRepository.saveAll(doses);

        return doses.size();
    }

    @Transactional
    public void scheduleRestOfToday(Prescription prescription, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        if (!prescription.isDoseDay(today)) {
            return;
        }

        List<Long> prescriptionIds = List.of(prescription.getId());
        List<PrescriptionDoseTime> doseTimes = prescriptionReader.findPrescriptionDoseTimes(prescriptionIds);
        List<Dose> doses = newDoses(prescriptionIds, doseTimes, today)
            .stream()
            .filter(dose -> dose.isScheduledAfter(now))
            .toList();

        doseRepository.saveAll(doses);
    }

    @Transactional
    public void deleteRemaining(Long prescriptionId, LocalDateTime endedAt) {
        doseRepository.findUnrecordedAfter(prescriptionId, endedAt, EntityStatus.ACTIVE)
            .forEach(dose -> dose.delete(endedAt));
    }

    /** 복용의 잠금과 기록의 저장이 같은 트랜잭션이어야 겹친 요청의 뒤 요청이 앞의 기록을 본다. 기간의 거절이 중복의 거절보다 먼저다. */
    @Transactional
    public DoseRecordSummary record(
        Long familyId,
        Long doseId,
        Long recorderId,
        NewDoseRecord newDoseRecord,
        LocalDateTime now
    ) {
        Dose dose = doseReader.findToChange(familyId, doseId);
        DoseRecord doseRecord = dose.record(recorderId, newDoseRecord.type(), newDoseRecord.reason(), now);

        Optional<DoseRecord> previous = doseRecordReader.findPrevious(dose.getId());
        if (previous.isPresent()) {
            DoseRecordSummary first = doseRecordReader.findSummary(previous.get());
            throw CustomException.withData(ErrorCode.DOSE_ALREADY_RECORDED, first);
        }

        DoseRecord saved = doseRecordRepository.save(doseRecord);
        if (saved.isGiven()) {
            eventPublisher.publishEvent(new DoseGiven(saved.getDoseId(), saved.getRecorderId()));
        }

        return doseRecordReader.findSummary(saved);
    }

    /** 복용의 잠금과 기록의 삭제가 같은 트랜잭션이어야 겹친 기록과 취소가 차례로 처리된다. */
    @Transactional
    public void cancelRecord(Long familyId, Long doseId, Long memberId, LocalDateTime now) {
        Dose dose = doseReader.findToChange(familyId, doseId);
        DoseRecord doseRecord = doseRecordReader.find(dose.getId());

        dose.cancelRecord(doseRecord, memberId, now);
    }

    /** 놓침인 복용과 기록이 있는 복용은 남는다. */
    @Transactional
    public void deletePending(List<Long> prescriptionIds, LocalDateTime now) {
        // 자정 직후에는 어제의 복용도 아직 놓침이 아니다.
        LocalDateTime yesterdayStart = now.toLocalDate()
            .minusDays(1)
            .atStartOfDay();

        doseRepository.findUnrecordedScheduledFrom(prescriptionIds, yesterdayStart, EntityStatus.ACTIVE)
            .stream()
            .filter(dose -> dose.isPendingAt(now))
            .forEach(dose -> dose.delete(now));
    }

    @Transactional
    public void deleteAll(List<Long> prescriptionIds, LocalDateTime now) {
        doseRepository.findAllByPrescriptionIdInAndStatus(prescriptionIds, EntityStatus.ACTIVE)
            .forEach(dose -> dose.delete(now));
    }

    private List<Dose> newDoses(
        List<Long> prescriptionIds,
        List<PrescriptionDoseTime> doseTimes,
        LocalDate date
    ) {
        Set<DoseKey> scheduled = findScheduled(prescriptionIds, date);

        return doseTimes.stream()
            .map(doseTime -> Dose.schedule(doseTime.getPrescriptionId(), date, doseTime.getDoseTime()))
            .filter(dose -> !scheduled.contains(DoseKey.from(dose)))
            .toList();
    }

    private Set<DoseKey> findScheduled(List<Long> prescriptionIds, LocalDate date) {
        return doseRepository
            .findScheduledBetween(
                prescriptionIds,
                date.atStartOfDay(),
                date.plusDays(1).atStartOfDay(),
                EntityStatus.ACTIVE
            )
            .stream()
            .map(DoseKey::from)
            .collect(Collectors.toSet());
    }

    private record DoseKey(
        Long prescriptionId,
        LocalDateTime scheduledAt
    ) {

        private static DoseKey from(Dose dose) {
            return new DoseKey(dose.getPrescriptionId(), dose.getScheduledAt());
        }

    }

}
