package com.yakmeogeotgae.family.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.FamilyMemberManager;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.medication.domain.DoseTime;
import com.yakmeogeotgae.medication.fixture.DoseFixture;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.fixture.PrescriptionFixture;
import com.yakmeogeotgae.medication.infrastructure.DoseRecordRepository;
import com.yakmeogeotgae.medication.infrastructure.DoseRepository;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionDoseTimeRepository;
import com.yakmeogeotgae.medication.infrastructure.PrescriptionRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.notification.fixture.NudgeFixture;
import com.yakmeogeotgae.notification.infrastructure.NudgeReceiverRepository;
import com.yakmeogeotgae.notification.infrastructure.NudgeRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.DatabaseCleaner;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.entity.EntityStatus;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceManageTest {

    /** 가족에 딸린 테이블은 여기에 더하지 않고, 지우는 코드와 {@link #saveRecords}의 행을 더한다. */
    private static final Set<String> TABLES_OUTSIDE_FAMILY = Set.of(
        "member",
        "social_account",
        "refresh_token",
        "device_token",
        "invite_attempt_limit",
        "invite_attempt_failure"
    );

    private final FamilyManager familyManager;
    private final FamilyService familyService;
    private final FamilyMemberService familyMemberService;
    private final FamilyMemberManager familyMemberManager;
    private final InviteCodeService inviteCodeService;
    private final InviteCodeRepository inviteCodeRepository;
    private final PetRepository petRepository;
    private final MedicineRepository medicineRepository;
    private final PrescriptionRepository prescriptionRepository;
    private final PrescriptionDoseTimeRepository prescriptionDoseTimeRepository;
    private final DoseRepository doseRepository;
    private final DoseRecordRepository doseRecordRepository;
    private final NudgeRepository nudgeRepository;
    private final NudgeReceiverRepository nudgeReceiverRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Test
    void 가족장이_가족을_삭제하면_삭제_상태인_것까지_딸린_행이_남지_않고_다른_가족의_행은_그대로다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var bannedId = MemberFixture.saveMember(memberRepository).getId();
        var otherFamilyId = createFamilyWithBanned(leaderId, bannedId);
        saveRecords(otherFamilyId, leaderId, bannedId, EntityStatus.ACTIVE);
        saveRecords(otherFamilyId, leaderId, bannedId, EntityStatus.DELETED);
        var rowsOfOtherFamily = findRows();
        assertThat(rowsOfOtherFamily).allSatisfy((table, rows) -> assertThat(rows).as(table).isNotEmpty());
        var familyId = createFamilyWithBanned(leaderId, bannedId);
        saveRecords(familyId, leaderId, bannedId, EntityStatus.ACTIVE);
        saveRecords(familyId, leaderId, bannedId, EntityStatus.DELETED);

        familyService.deleteFamily(leaderId, familyId);

        assertThat(findRows()).isEqualTo(rowsOfOtherFamily);
        assertThat(familyService.findFamilies(leaderId)).extracting(Family::getId)
            .containsExactly(otherFamilyId);
        assertRejected(() -> familyMemberService.findMembers(leaderId, familyId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"64:AC-6", "R-FAMILY-7"})
    @Test
    void 다른_구성원이_있는_가족의_삭제를_거절하면_초대_코드가_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var issued = inviteCodeService.issueInviteCode(leaderId, familyId);
        FamilyMemberRows.insert(jdbcTemplate, familyId, MemberFixture.saveMember(memberRepository).getId());

        assertRejected(() -> familyService.deleteFamily(leaderId, familyId), ErrorCode.FAMILY_HAS_OTHER_MEMBERS);
        assertThat(inviteCodeRepository.findAll()).singleElement()
            .satisfies(saved -> assertThat(saved.getCode()).isEqualTo(issued.getCode()));
    }

    /** 내보낸 회원은 안내를 확인해 차단만 남는다. */
    private Long createFamilyWithBanned(Long leaderId, Long bannedId) {
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        inviteCodeService.issueInviteCode(leaderId, familyId);
        FamilyMemberRows.insert(jdbcTemplate, familyId, bannedId);
        familyMemberManager.remove(familyId, leaderId, bannedId);
        familyMemberManager.confirmRemovalNotice(familyId, bannedId);

        return familyId;
    }

    /** 반려동물부터 잔소리까지 종류마다 하나씩, 모두 받은 상태로 저장한다. */
    private void saveRecords(Long familyId, Long memberId, Long receiverId, EntityStatus status) {
        var petId = PetFixture.savePet(petRepository, familyId).getId();
        var medicineId = MedicineFixture.saveMedicine(medicineRepository, familyId).getId();
        var prescriptionId = PrescriptionFixture.savePrescription(prescriptionRepository, petId, medicineId).getId();
        PrescriptionFixture.saveDoseTimes(
            prescriptionDoseTimeRepository,
            prescriptionId,
            new DoseTime(LocalTime.of(8, 0), BigDecimal.ONE)
        );
        var dose = DoseFixture.saveDose(doseRepository, prescriptionId, LocalDate.now().atTime(8, 0));
        DoseFixture.saveRecord(doseRecordRepository, dose, memberId);
        NudgeFixture.saveNudge(
            nudgeRepository,
            nudgeReceiverRepository,
            familyId,
            dose.getId(),
            memberId,
            receiverId,
            dose.getScheduledAt()
        );

        jdbcTemplate.update("UPDATE pet SET status = ? WHERE id = ?", status.name(), petId);
        jdbcTemplate.update("UPDATE medicine SET status = ? WHERE id = ?", status.name(), medicineId);
        jdbcTemplate.update("UPDATE prescription SET status = ? WHERE id = ?", status.name(), prescriptionId);
        jdbcTemplate.update(
            "UPDATE prescription_dose_time SET status = ? WHERE prescription_id = ?",
            status.name(),
            prescriptionId
        );
        jdbcTemplate.update("UPDATE dose SET status = ? WHERE id = ?", status.name(), dose.getId());
        jdbcTemplate.update("UPDATE dose_record SET status = ? WHERE dose_id = ?", status.name(), dose.getId());
    }

    private Map<String, List<Map<String, Object>>> findRows() {
        return DatabaseCleaner.findTables(jdbcTemplate)
            .stream()
            .filter(table -> !TABLES_OUTSIDE_FAMILY.contains(table))
            .collect(
                Collectors.toMap(
                    Function.identity(),
                    table -> jdbcTemplate.queryForList("SELECT * FROM " + table + " ORDER BY id")
                )
            );
    }

}
