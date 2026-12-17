package com.yakmeogeotgae.family.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.dto.command.CheckInviteCode;
import com.yakmeogeotgae.family.dto.command.JoinFamily;
import com.yakmeogeotgae.family.dto.command.RenameFamily;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceManageTest {

    private final FamilyManager familyManager;
    private final FamilyService familyService;
    private final FamilyMemberService familyMemberService;
    private final InviteCodeService inviteCodeService;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final InviteCodeRepository inviteCodeRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers({"64:AC-3", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_이름을_바꾸면_권한이_없다고_거절하고_이름은_그대로다() {
        var created = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId());
        var familyId = created.getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejected(
            () -> familyService.renameFamily(memberId, RenameFamily.of(familyId, "본가")),
            ErrorCode.DEFAULT_FORBIDDEN
        );
        assertThat(familyRepository.findById(familyId))
            .hasValueSatisfying(family -> assertThat(family.getName()).isEqualTo(created.getName()));
    }

    @Covers({"64:AC-3", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_가족을_삭제하면_권한이_없다고_거절하고_가족은_그대로다() {
        var familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejected(() -> familyService.deleteFamily(memberId, familyId), ErrorCode.DEFAULT_FORBIDDEN);
        assertThat(familyRepository.findById(familyId))
            .hasValueSatisfying(family -> assertThat(family.isActive()).isTrue());
    }

    @Covers("64:AC-5")
    @Test
    void 혼자인_가족의_가족장이_가족을_삭제하면_가족이_삭제되어_보이지_않고_초대_코드가_남지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        inviteCodeService.issueInviteCode(leaderId, familyId);

        familyService.deleteFamily(leaderId, familyId);

        assertThat(familyRepository.findById(familyId))
            .hasValueSatisfying(family -> assertThat(family.isDeleted()).isTrue());
        assertThat(inviteCodeRepository.count()).isZero();
        assertThat(familyService.findFamilies(leaderId)).isEmpty();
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

    @Covers("64:AC-7")
    @Test
    void 삭제한_가족의_코드로_확인하거나_참여하면_거절하고_구성원_기록이_생기지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var code = inviteCodeService.issueInviteCode(leaderId, familyId).getCode();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        familyService.deleteFamily(leaderId, familyId);

        assertRejected(
            () -> inviteCodeService.findInvitedFamily(memberId, CheckInviteCode.from(code)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertRejected(
            () -> familyMemberService.joinFamily(memberId, JoinFamily.of(familyId, code)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(familyMemberRepository.findAll()).extracting(FamilyMember::getMemberId)
            .containsExactly(leaderId);
    }

}
