package com.yakmeogeotgae.family.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceInviteCodeTest {

    private static final String PREVIOUS_CODE = "A1B2C3";

    private final FamilyService familyService;
    private final InviteCodeRepository inviteCodeRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers("60:AC-1")
    @Test
    void 초대_코드가_없는_가족의_가족장이_코드를_만들면_24시간_뒤에_만료되는_6자리_코드가_남는다() {
        Long leaderId = saveMember();
        Long familyId = createFamily(leaderId);
        LocalDateTime before = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);

        InviteCode issued = familyService.issueInviteCode(leaderId, familyId);

        assertThat(inviteCodeRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.getFamilyId()).isEqualTo(familyId);
            assertThat(saved.getCode()).isEqualTo(issued.getCode())
                .matches("[A-Z0-9]{6}");
            assertThat(saved.getExpiresAt())
                .isBetween(before.plusHours(24), LocalDateTime.now().plusHours(24).plusNanos(1_000));
        });
    }

    @Covers({"60:AC-6", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_코드를_만들면_권한이_없다고_거절하고_초대_코드는_그대로다() {
        Long familyId = createFamily(saveMember());
        Long memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        InviteCode previous = savePreviousCode(familyId, LocalDateTime.now());

        assertRejected(() -> familyService.issueInviteCode(memberId, familyId), ErrorCode.DEFAULT_FORBIDDEN);
        assertUnchanged(previous);
    }

    @Covers("89:AC-1")
    @Test
    void 쓸_수_있는_코드가_있는_가족의_가족장이_코드를_보면_그_코드를_본다() {
        Long leaderId = saveMember();
        Long familyId = createFamily(leaderId);
        InviteCode issued = familyService.issueInviteCode(leaderId, familyId);

        Optional<InviteCode> found = familyService.findInviteCode(leaderId, familyId);

        assertThat(found).hasValueSatisfying(inviteCode -> {
            assertThat(inviteCode.getCode()).isEqualTo(issued.getCode());
            assertThat(inviteCode.getFamilyId()).isEqualTo(familyId);
        });
    }

    @Covers({"60:AC-6", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_코드를_보면_권한이_없다고_거절한다() {
        Long familyId = createFamily(saveMember());
        Long memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        savePreviousCode(familyId, LocalDateTime.now());

        assertRejected(() -> familyService.findInviteCode(memberId, familyId), ErrorCode.DEFAULT_FORBIDDEN);
    }

    private void assertRejected(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(errorCode)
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

    private Long createFamily(Long leaderId) {
        return familyService.createFamily(leaderId, NewFamily.from("우리 가족")).getId();
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

}
