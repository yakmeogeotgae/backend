package com.yakmeogeotgae.family.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.family.input.CheckInviteCode;
import com.yakmeogeotgae.family.input.JoinFamily;
import com.yakmeogeotgae.family.input.NewFamily;
import com.yakmeogeotgae.family.input.RenameFamily;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceManageTest {

    private final FamilyService familyService;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final InviteCodeRepository inviteCodeRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers({"64:AC-3", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_이름을_바꾸면_권한이_없다고_거절하고_이름은_그대로다() {
        var familyId = createFamily(saveMember());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejected(
            () -> familyService.renameFamily(memberId, RenameFamily.of(familyId, "본가")),
            ErrorCode.DEFAULT_FORBIDDEN
        );
        assertThat(familyRepository.findById(familyId))
            .hasValueSatisfying(family -> assertThat(family.getName().value()).isEqualTo("우리 가족"));
    }

    @Covers({"64:AC-3", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_가족을_삭제하면_권한이_없다고_거절하고_가족은_그대로다() {
        var familyId = createFamily(saveMember());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertRejected(() -> familyService.deleteFamily(memberId, familyId), ErrorCode.DEFAULT_FORBIDDEN);
        assertThat(familyRepository.findById(familyId))
            .hasValueSatisfying(family -> assertThat(family.isActive()).isTrue());
    }

    @Covers("64:AC-5")
    @Test
    void 혼자인_가족의_가족장이_가족을_삭제하면_가족이_삭제되어_보이지_않고_초대_코드가_남지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        familyService.issueInviteCode(leaderId, familyId);

        familyService.deleteFamily(leaderId, familyId);

        assertThat(familyRepository.findById(familyId))
            .hasValueSatisfying(family -> assertThat(family.isDeleted()).isTrue());
        assertThat(inviteCodeRepository.count()).isZero();
        assertThat(familyService.findFamilies(leaderId)).isEmpty();
        assertRejected(() -> familyService.findMembers(leaderId, familyId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"64:AC-6", "R-FAMILY-7"})
    @Test
    void 다른_구성원이_있는_가족의_삭제를_거절하면_초대_코드가_남는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var issued = familyService.issueInviteCode(leaderId, familyId);
        FamilyMemberRows.insert(jdbcTemplate, familyId, saveMember());

        assertRejected(() -> familyService.deleteFamily(leaderId, familyId), ErrorCode.FAMILY_HAS_OTHER_MEMBERS);
        assertThat(inviteCodeRepository.findAll()).singleElement()
            .satisfies(saved -> assertThat(saved.getCode()).isEqualTo(issued.getCode()));
    }

    @Covers("64:AC-7")
    @Test
    void 삭제한_가족의_코드로_확인하거나_참여하면_거절하고_구성원_기록이_생기지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = familyService.issueInviteCode(leaderId, familyId).getCode();
        var memberId = saveMember();
        familyService.deleteFamily(leaderId, familyId);

        assertRejected(
            () -> familyService.findInvitedFamily(memberId, CheckInviteCode.from(code)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertRejected(
            () -> familyService.joinFamily(memberId, JoinFamily.of(familyId, code)),
            ErrorCode.DEFAULT_NOT_FOUND
        );
        assertThat(familyMemberRepository.findAll()).extracting(FamilyMember::getMemberId)
            .containsExactly(leaderId);
    }

    private void assertRejected(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(errorCode)
            );
    }

    private Long createFamily(Long leaderId) {
        return familyService.createFamily(leaderId, NewFamily.from("우리 가족")).getId();
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

}
