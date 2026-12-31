package com.yakmeogeotgae.family.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.medication.fixture.MedicineFixture;
import com.yakmeogeotgae.medication.infrastructure.MedicineRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.pet.fixture.PetFixture;
import com.yakmeogeotgae.pet.infrastructure.PetRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyMemberManagerTest {

    private final FamilyManager familyManager;
    private final FamilyMemberManager familyMemberManager;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final InviteCodeRepository inviteCodeRepository;
    private final PetRepository petRepository;
    private final MedicineRepository medicineRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Test
    void 다른_가족의_구성원이거나_다른_가족에서_차단된_회원도_참여하면_그_가족의_구성원이_된다() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var otherFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, otherFamilyId, memberId);
        var bannedFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var banned = FamilyMember.join(bannedFamilyId, memberId);
        banned.remove(LocalDateTime.now());
        familyMemberRepository.saveAndFlush(banned);
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        familyMemberManager.join(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isActive)
            .extracting(FamilyMember::getFamilyId)
            .containsExactlyInAnyOrder(otherFamilyId, familyId);
    }

    @Test
    void 속한_가족이_5개인_회원이_다른_가족에_참여하면_거절하고_4개이면_참여한다() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        saveJoinedFamilies(memberId, 4);
        var fifthId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var sixthId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();

        familyMemberManager.join(fifthId, memberId);

        assertRejected(() -> familyMemberManager.join(sixthId, memberId), ErrorCode.FAMILY_LIMIT_REACHED);
        assertThat(familyMemberRepository.findAll()).hasSize(5)
            .extracting(FamilyMember::getFamilyId)
            .contains(fifthId)
            .doesNotContain(sixthId);
    }

    @Test
    void 속한_가족이_5개인_회원이_차단이_풀린_가족에_다시_참여하면_거절하고_내보내짐_안내가_남는다() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        saveJoinedFamilies(memberId, 5);
        var unbannedFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveUnbannedMember(unbannedFamilyId, memberId);

        assertRejected(() -> familyMemberManager.join(unbannedFamilyId, memberId), ErrorCode.FAMILY_LIMIT_REACHED);
        assertThat(familyMemberRepository.findByFamilyIdAndMemberId(unbannedFamilyId, memberId))
            .hasValueSatisfying(saved -> {
                assertThat(saved.isDeleted()).isTrue();
                assertThat(saved.isRemovalNoticePending()).isTrue();
            });
    }

    @Test
    void 속한_가족이_5개인_회원이_이미_구성원인_가족에_참여하면_그_가족을_돌려주고_구성원_기록은_늘지_않는다() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        saveJoinedFamilies(memberId, 4);

        var joined = familyMemberManager.join(familyId, memberId);

        assertThat(joined.getId()).isEqualTo(familyId);
        assertThat(familyMemberRepository.findAll()).hasSize(5)
            .extracting(FamilyMember::getMemberId)
            .containsOnly(memberId);
    }

    @Covers({"62:AC-1", "R-FAMILY-3"})
    @Test
    void 구성원을_내보내면_구성원_기록이_차단된_삭제_상태로_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        familyMemberManager.remove(familyId, leaderId, memberId);

        assertThat(familyMemberRepository.findAll()).filteredOn(saved -> saved.getMemberId().equals(memberId))
            .singleElement()
            .satisfies(saved -> {
                assertThat(saved.isDeleted()).isTrue();
                assertThat(saved.isBanned()).isTrue();
                assertThat(saved.isRemovalNoticePending()).isTrue();
            });
    }

    @Test
    void 가족장이_아닌_구성원이_내보내면_권한이_없다고_거절하고_구성원은_그대로다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var targetId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, targetId);

        assertRejected(() -> familyMemberManager.remove(familyId, memberId, targetId), ErrorCode.DEFAULT_FORBIDDEN);
        assertThat(familyMemberRepository.findAll()).hasSize(3)
            .allMatch(FamilyMember::isActive)
            .noneMatch(FamilyMember::isBanned);
    }

    @Covers({"62:AC-2", "R-FAMILY-1"})
    @Test
    void 가족장을_내보내면_충돌로_거절하고_가족장은_차단되지_않은_구성원으로_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();

        assertThatThrownBy(() -> familyMemberManager.remove(familyId, leaderId, leaderId))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_CONFLICT)
            );
        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.isActive()).isTrue();
            assertThat(saved.isBanned()).isFalse();
        });
    }

    @Covers("62:AC-3")
    @Test
    void 그_가족의_구성원이_아닌_회원을_내보내면_찾을_수_없다고_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var strangerId = MemberFixture.saveMember(memberRepository).getId();
        var otherFamilyMemberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows
            .insert(
                jdbcTemplate,
                FamilyFixture.saveFamily(memberRepository, familyRepository).getId(),
                otherFamilyMemberId
            );
        var removedId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, removedId);
        familyMemberManager.remove(familyId, leaderId, removedId);

        assertRejected(() -> familyMemberManager.remove(familyId, leaderId, strangerId), ErrorCode.DEFAULT_NOT_FOUND);
        assertRejected(
            () -> familyMemberManager.remove(familyId, leaderId, otherFamilyMemberId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertRejected(() -> familyMemberManager.remove(familyId, leaderId, removedId), ErrorCode.DEFAULT_NOT_FOUND);
        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isBanned)
            .extracting(FamilyMember::getMemberId)
            .containsExactly(removedId);
    }

    @Covers({"62:AC-11", "62:AC-17", "R-FAMILY-2", "R-FAMILY-10"})
    @Test
    void 차단이_풀린_회원이_다시_참여하면_있던_구성원_기록이_되살아나고_안내가_없어진다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        saveUnbannedMember(familyId, memberId);

        familyMemberManager.join(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.isActive()).isTrue();
            assertThat(saved.isRemovalNoticePending()).isFalse();
        });
    }

    @Covers("62:AC-9")
    @Test
    void 차단을_풀면_구성원이_아닌_채로_차단만_없어진다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        familyMemberManager.remove(familyId, leaderId, memberId);

        familyMemberManager.unban(familyId, leaderId, memberId);

        assertThat(familyMemberRepository.findAll()).filteredOn(saved -> saved.getMemberId().equals(memberId))
            .singleElement()
            .satisfies(saved -> {
                assertThat(saved.isBanned()).isFalse();
                assertThat(saved.isDeleted()).isTrue();
            });
    }

    @Test
    void 가족장이_아닌_구성원이_차단을_풀면_권한이_없다고_거절하고_차단은_그대로다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var removedId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, removedId);
        familyMemberManager.remove(familyId, leaderId, removedId);

        assertRejected(() -> familyMemberManager.unban(familyId, memberId, removedId), ErrorCode.DEFAULT_FORBIDDEN);
        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isBanned)
            .extracting(FamilyMember::getMemberId)
            .containsExactly(removedId);
    }

    @Covers("62:AC-10")
    @Test
    void 그_가족에서_차단되지_않은_회원의_차단을_풀면_찾을_수_없다고_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var unbannedId = MemberFixture.saveMember(memberRepository).getId();
        saveUnbannedMember(familyId, unbannedId);
        var strangerId = MemberFixture.saveMember(memberRepository).getId();

        assertRejected(() -> familyMemberManager.unban(familyId, leaderId, memberId), ErrorCode.DEFAULT_NOT_FOUND);
        assertRejected(() -> familyMemberManager.unban(familyId, leaderId, unbannedId), ErrorCode.DEFAULT_NOT_FOUND);
        assertRejected(() -> familyMemberManager.unban(familyId, leaderId, strangerId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Test
    void 삭제한_가족에_뒤늦게_저장된_반려동물과_약과_초대_코드는_마지막_안내를_확인하면_남지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var removedId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, removedId);
        familyMemberManager.remove(familyId, leaderId, removedId);
        familyManager.delete(familyId, leaderId);
        PetFixture.savePet(petRepository, familyId);
        MedicineFixture.saveMedicine(medicineRepository, familyId);
        inviteCodeRepository.saveAndFlush(
            InviteCodeFixture.inviteCode()
                .familyId(familyId)
                .create()
        );

        familyMemberManager.confirmRemovalNotice(familyId, removedId);

        assertThat(petRepository.count()).isZero();
        assertThat(medicineRepository.count()).isZero();
        assertThat(inviteCodeRepository.count()).isZero();
        assertThat(familyMemberRepository.count()).isZero();
        assertThat(familyRepository.count()).isZero();
    }

    @Test
    void 삭제하지_않은_가족의_안내를_확인하면_안내만_없어지고_가족과_차단은_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        familyMemberManager.remove(familyId, leaderId, memberId);

        familyMemberManager.confirmRemovalNotice(familyId, memberId);

        assertThat(familyRepository.findById(familyId).orElseThrow().isActive()).isTrue();
        assertThat(familyMemberRepository.findAll()).filteredOn(saved -> saved.getMemberId().equals(memberId))
            .singleElement()
            .satisfies(saved -> {
                assertThat(saved.isRemovalNoticePending()).isFalse();
                assertThat(saved.isBanned()).isTrue();
            });
    }

    @Test
    void 남은_안내를_모두_확인하면_삭제하지_않은_가족마다_그_회원의_안내만_없어지고_가족과_차단은_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var otherId = MemberFixture.saveMember(memberRepository).getId();
        for (int i = 0; i < 2; i++) {
            var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
            for (Long removedId : List.of(memberId, otherId)) {
                FamilyMemberRows.insert(jdbcTemplate, familyId, removedId);
                familyMemberManager.remove(familyId, leaderId, removedId);
            }
        }

        familyMemberManager.confirmAllRemovalNotices(memberId);

        assertThat(familyRepository.findAll()).hasSize(2)
            .allMatch(Family::isActive);
        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isBanned)
            .extracting(FamilyMember::getMemberId, FamilyMember::isRemovalNoticePending)
            .containsExactlyInAnyOrder(
                tuple(memberId, false),
                tuple(memberId, false),
                tuple(otherId, true),
                tuple(otherId, true)
            );
    }

    @Test
    void 삭제한_가족의_안내를_차례로_확인하면_마지막_확인_뒤에_가족과_구성원의_행이_남지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var firstId = MemberFixture.saveMember(memberRepository).getId();
        var lastId = MemberFixture.saveMember(memberRepository).getId();
        for (Long removedId : List.of(firstId, lastId)) {
            FamilyMemberRows.insert(jdbcTemplate, familyId, removedId);
            familyMemberManager.remove(familyId, leaderId, removedId);
        }
        familyManager.delete(familyId, leaderId);

        familyMemberManager.confirmRemovalNotice(familyId, firstId);

        assertThat(familyRepository.findById(familyId)).isPresent();
        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(remaining -> {
            assertThat(remaining.getMemberId()).isEqualTo(lastId);
            assertThat(remaining.isRemovalNoticePending()).isTrue();
        });

        familyMemberManager.confirmRemovalNotice(familyId, lastId);

        assertThat(familyRepository.count()).isZero();
        assertThat(familyMemberRepository.count()).isZero();
    }

    @Covers("62:AC-16")
    @Test
    void 자기에게_안내가_없는_가족의_안내를_확인하면_찾을_수_없다고_거절하고_다른_회원의_안내는_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var removedId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, removedId);
        familyMemberManager.remove(familyId, leaderId, removedId);
        var neverRemovedFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, neverRemovedFamilyId, memberId);
        var confirmedFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveUnbannedMember(confirmedFamilyId, memberId);
        familyMemberManager.confirmRemovalNotice(confirmedFamilyId, memberId);

        assertRejected(
            () -> familyMemberManager.confirmRemovalNotice(neverRemovedFamilyId, memberId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertRejected(
            () -> familyMemberManager.confirmRemovalNotice(confirmedFamilyId, memberId),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertRejected(() -> familyMemberManager.confirmRemovalNotice(familyId, memberId), ErrorCode.DEFAULT_NOT_FOUND);
        assertThat(familyMemberRepository.findAll()).filteredOn(FamilyMember::isRemovalNoticePending)
            .extracting(FamilyMember::getMemberId)
            .containsExactly(removedId);
    }

    private void saveJoinedFamilies(Long memberId, int count) {
        for (int i = 0; i < count; i++) {
            var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
            FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        }
    }

    private void saveUnbannedMember(Long familyId, Long memberId) {
        var familyMember = FamilyMember.join(familyId, memberId);
        familyMember.remove(LocalDateTime.now());
        familyMember.unban();
        familyMemberRepository.saveAndFlush(familyMember);
    }

}
