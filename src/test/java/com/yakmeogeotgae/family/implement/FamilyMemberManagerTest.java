package com.yakmeogeotgae.family.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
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

    @Covers({"61:AC-7", "R-FAMILY-2"})
    @Test
    void 이미_구성원인_회원이_참여해도_구성원_기록은_늘지_않는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        familyMemberManager.join(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).extracting(FamilyMember::getMemberId)
            .containsExactly(memberId);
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

    @Covers({"62:AC-15", "R-FAMILY-10"})
    @Test
    void 내보내짐_안내를_확인하면_안내가_없어지고_차단은_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        familyMemberManager.remove(familyId, leaderId, memberId);

        familyMemberManager.confirmRemovalNotice(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).filteredOn(saved -> saved.getMemberId().equals(memberId))
            .singleElement()
            .satisfies(saved -> {
                assertThat(saved.isRemovalNoticePending()).isFalse();
                assertThat(saved.isBanned()).isTrue();
            });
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

    private void saveUnbannedMember(Long familyId, Long memberId) {
        var familyMember = FamilyMember.join(familyId, memberId);
        familyMember.remove(LocalDateTime.now());
        familyMember.unban();
        familyMemberRepository.saveAndFlush(familyMember);
    }

}
