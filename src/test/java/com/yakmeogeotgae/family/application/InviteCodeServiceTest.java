package com.yakmeogeotgae.family.application;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.dto.command.CheckInviteCode;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.implement.InviteAttemptLimitManager;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class InviteCodeServiceTest {

    private static final String PREVIOUS_CODE = "A1B2C3";

    private final FamilyManager familyManager;
    private final InviteCodeService inviteCodeService;
    private final InviteCodeRepository inviteCodeRepository;
    private final MemberRepository memberRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final InviteAttemptLimitManager inviteAttemptLimitManager;
    private final JdbcTemplate jdbcTemplate;

    @Covers({"60:AC-6", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_코드를_만들면_권한이_없다고_거절하고_초대_코드는_그대로다() {
        Long familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        InviteCode previous = savePreviousCode(familyId, LocalDateTime.now());

        assertRejected(() -> inviteCodeService.issueInviteCode(memberId, familyId), ErrorCode.DEFAULT_FORBIDDEN);
        assertUnchanged(previous);
    }

    @Covers({"60:AC-6", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_코드를_보면_권한이_없다고_거절한다() {
        Long familyId = FamilyFixture.createFamily(familyManager, MemberFixture.saveMember(memberRepository).getId())
            .getId();
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        savePreviousCode(familyId, LocalDateTime.now());

        assertRejected(() -> inviteCodeService.findInviteCode(memberId, familyId), ErrorCode.DEFAULT_FORBIDDEN);
    }

    @Covers("61:AC-1")
    @Test
    void 구성원이_아닌_회원이_코드를_확인하면_참여하지_않은_가족을_받고_구성원이_되지_않는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var family = FamilyFixture.createFamily(familyManager, leaderId);
        var familyId = family.getId();
        var code = issueCode(leaderId, familyId);

        var invited = inviteCodeService
            .findInvitedFamily(MemberFixture.saveMember(memberRepository).getId(), CheckInviteCode.from(code));

        assertThat(invited.family().getId()).isEqualTo(familyId);
        assertThat(invited.family().getName()).isEqualTo(family.getName());
        assertThat(invited.joined()).isFalse();
        assertThat(findMemberIds()).containsExactly(leaderId);
    }

    @Covers({"63:AC-2", "63:AC-5"})
    @Test
    void 걸린_회원이_쓸_수_있는_코드를_확인하면_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var code = issueCode(leaderId, FamilyFixture.createFamily(familyManager, leaderId).getId());
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        saveFailedAttempts(memberId, 4);

        assertRejected(
            () -> inviteCodeService.findInvitedFamily(memberId, CheckInviteCode.from(wrongCodeOf(code))),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
        assertRejected(
            () -> inviteCodeService.findInvitedFamily(memberId, CheckInviteCode.from(code)),
            ErrorCode.FAMILY_INVITE_ATTEMPT_LIMITED
        );
    }

    private void assertUnchanged(InviteCode previous) {
        assertThat(inviteCodeRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.getCode()).isEqualTo(previous.getCode());
            assertThat(saved.getExpiresAt()).isEqualTo(previous.getExpiresAt());
        });
    }

    /** 저장한 값과 비교하도록, DB가 남기는 자리까지만 가진 시각으로 만든다. */
    private InviteCode savePreviousCode(Long familyId, LocalDateTime issuedAt) {
        return inviteCodeRepository.saveAndFlush(
            InviteCodeFixture.inviteCode()
                .familyId(familyId)
                .code(PREVIOUS_CODE)
                .issuedAt(issuedAt.truncatedTo(ChronoUnit.MILLIS))
                .create()
        );
    }

    private String wrongCodeOf(String code) {
        return code.startsWith("A")
            ? "B" + code.substring(1)
            : "A" + code.substring(1);
    }

    private void saveFailedAttempts(Long memberId, int count) {
        var failedAt = LocalDateTime.now().minusMinutes(1);

        for (int i = 0; i < count; i++) {
            inviteAttemptLimitManager.recordFailedAttempt(memberId, failedAt);
        }
    }

    private String issueCode(Long leaderId, Long familyId) {
        return inviteCodeService.issueInviteCode(leaderId, familyId).getCode();
    }

    private List<Long> findMemberIds() {
        return familyMemberRepository.findAll()
            .stream()
            .map(FamilyMember::getMemberId)
            .toList();
    }

}
