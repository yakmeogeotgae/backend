package com.yakmeogeotgae.family.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.medication.domain.Dose;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.implement.DoseManager;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceDeletionConcurrencyTest {

    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final DoseManager doseManager;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final PetRepository petRepository;
    private final MedicineRepository medicineRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;
    private final DoseRepository doseRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;
    private final TransactionTemplate transactionTemplate;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @AfterEach
    void shutDown() {
        executor.shutdownNow();
    }

    @Test
    void 삭제한_가족의_마지막_안내_둘을_동시에_확인하면_가족과_구성원의_행이_남지_않는다() throws Exception {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var firstId = saveRemovedMember(familyId, leaderId);
        var secondId = saveRemovedMember(familyId, leaderId);
        familyManager.delete(familyId, leaderId);

        var second = sendBeforeCommit(
            () -> familyMemberManager.confirmRemovalNotice(familyId, firstId),
            () -> familyMemberManager.confirmRemovalNotice(familyId, secondId)
        );

        second.get(10, TimeUnit.SECONDS);
        assertThat(familyRepository.count()).isZero();
        assertThat(familyMemberRepository.count()).isZero();
    }

    @Test
    void 가족을_삭제하는_동안_마지막_안내를_확인해도_가족과_구성원의_행이_남지_않는다() throws Exception {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var removedId = saveRemovedMember(familyId, leaderId);

        var confirmation = sendBeforeCommit(
            () -> familyManager.delete(familyId, leaderId),
            () -> familyMemberManager.confirmRemovalNotice(familyId, removedId)
        );

        confirmation.get(10, TimeUnit.SECONDS);
        assertThat(familyRepository.count()).isZero();
        assertThat(familyMemberRepository.count()).isZero();
    }

    @Test
    void 삭제한_가족의_같은_안내를_동시에_두_번_확인하면_뒤의_확인은_찾을_수_없다고_거절된다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var removedId = saveRemovedMember(familyId, leaderId);
        familyManager.delete(familyId, leaderId);

        var again = sendBeforeCommit(
            () -> familyMemberManager.confirmRemovalNotice(familyId, removedId),
            () -> familyMemberManager.confirmRemovalNotice(familyId, removedId)
        );

        assertThatThrownBy(() -> again.get(10, TimeUnit.SECONDS))
            .isInstanceOf(ExecutionException.class)
            .satisfies(e -> assertRejected(e.getCause(), ErrorCode.DEFAULT_NOT_FOUND));
    }

    @Test
    void 가족을_삭제하는_동안_오늘의_복용을_만들면_다른_가족의_복용만_생긴다() throws Exception {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var deletedFamilyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        savePrescriptionToGiveToday(deletedFamilyId);
        var otherFamilyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var prescriptionId = savePrescriptionToGiveToday(otherFamilyId);

        var scheduling = sendBeforeCommit(
            () -> familyManager.delete(deletedFamilyId, leaderId),
            doseManager::scheduleToday
        );

        scheduling.get(10, TimeUnit.SECONDS);
        assertThat(doseRepository.findAll()).extracting(Dose::getPrescriptionId)
            .containsExactly(prescriptionId);
    }

    /** 앞의 요청이 커밋하기 전에 뒤의 요청을 보낸다. 뒤의 요청은 앞의 커밋을 기다려야 해서 대기 시간 안에 끝나지 않는다. */
    private Future<?> sendBeforeCommit(Runnable first, Runnable second) {
        return transactionTemplate.execute(status -> {
            first.run();
            Future<?> later = executor.submit(second);
            assertThatThrownBy(() -> later.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);

            return later;
        });
    }

    private Long saveRemovedMember(Long familyId, Long leaderId) {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        familyMemberManager.remove(familyId, leaderId, memberId);

        return memberId;
    }

    /** 0시의 작업은 그 전에 생긴 복용 시각만 써서, 어제 생긴 것으로 바꾼다. */
    private Long savePrescriptionToGiveToday(Long familyId) {
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = prescriptionRepository.saveAndFlush(
            PrescriptionFixture.prescription()
                .petId(petId)
                .medicineId(medicineId)
                .startDate(LocalDate.now())
                .create()
        ).getId();
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)
        );
        PrescriptionFixture.changeDoseTimesCreatedAt(jdbcTemplate, prescriptionId, LocalDateTime.now().minusDays(1));

        return prescriptionId;
    }

}
