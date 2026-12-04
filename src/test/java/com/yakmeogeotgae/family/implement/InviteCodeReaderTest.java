package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class InviteCodeReaderTest {

    private static final String CODE = "A1B2C3";

    private final InviteCodeReader inviteCodeReader;
    private final InviteCodeRepository inviteCodeRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers("61:AC-3")
    @Test
    void 소문자로_입력한_코드로_그_코드의_초대_코드를_찾는다() {
        var familyId = saveFamily();
        saveInviteCode(familyId, LocalDateTime.now());

        var found = inviteCodeReader.findUsableByCode("a1b2c3");

        assertThat(found.getFamilyId()).isEqualTo(familyId);
    }

    @Covers("61:AC-4")
    @Test
    void 어느_가족의_것도_아닌_코드로_초대_코드를_찾으면_찾을_수_없다고_거절한다() {
        saveInviteCode(saveFamily(), LocalDateTime.now());

        assertNotFound(() -> inviteCodeReader.findUsableByCode("Z9Z9Z9"));
    }

    @Covers({"61:AC-4", "R-FAMILY-5"})
    @Test
    void 만료된_코드로_초대_코드를_찾으면_찾을_수_없다고_거절한다() {
        saveInviteCode(saveFamily(), LocalDateTime.now().minusHours(25));

        assertNotFound(() -> inviteCodeReader.findUsableByCode(CODE));
    }

    @Covers({"61:AC-4", "R-FAMILY-4"})
    @Test
    void 다시_발급하기_전의_코드로_초대_코드를_찾으면_찾을_수_없다고_거절한다() {
        reissue(saveInviteCode(saveFamily(), LocalDateTime.now()));

        assertNotFound(() -> inviteCodeReader.findUsableByCode(CODE));
    }

    @Covers("61:AC-3")
    @Test
    void 소문자로_입력한_코드로_참여할_가족의_초대_코드를_찾는다() {
        var familyId = saveFamily();
        saveInviteCode(familyId, LocalDateTime.now());

        var found = inviteCodeReader.findForJoin(familyId, "a1b2c3");

        assertThat(found.getFamilyId()).isEqualTo(familyId);
    }

    @Covers("61:AC-8")
    @Test
    void 다른_가족의_코드로_참여할_가족의_초대_코드를_찾으면_찾을_수_없다고_거절한다() {
        saveInviteCode(saveFamily(), LocalDateTime.now());
        var familyId = saveFamily();
        inviteCodeRepository.saveAndFlush(
            InviteCodeFixture.inviteCode()
                .familyId(familyId)
                .code("Q1W2E3")
                .create()
        );

        assertNotFound(() -> inviteCodeReader.findForJoin(familyId, CODE));
    }

    @Covers("61:AC-8")
    @Test
    void 어느_가족의_것도_아닌_코드로_참여할_가족의_초대_코드를_찾으면_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();
        saveInviteCode(familyId, LocalDateTime.now());

        assertNotFound(() -> inviteCodeReader.findForJoin(familyId, "Z9Z9Z9"));
    }

    @Covers({"61:AC-8", "R-FAMILY-5"})
    @Test
    void 만료된_코드로_참여할_가족의_초대_코드를_찾으면_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();
        saveInviteCode(familyId, LocalDateTime.now().minusHours(25));

        assertNotFound(() -> inviteCodeReader.findForJoin(familyId, CODE));
    }

    @Covers({"61:AC-8", "R-FAMILY-4"})
    @Test
    void 다시_발급하기_전의_코드로_참여할_가족의_초대_코드를_찾으면_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();
        reissue(saveInviteCode(familyId, LocalDateTime.now()));

        assertNotFound(() -> inviteCodeReader.findForJoin(familyId, CODE));
    }

    @Covers("61:AC-8")
    @Test
    void 초대_코드를_만든_적이_없는_가족의_참여할_초대_코드를_찾으면_찾을_수_없다고_거절한다() {
        var familyId = saveFamily();

        assertNotFound(() -> inviteCodeReader.findForJoin(familyId, CODE));
    }

    private void assertNotFound(ThrowingCallable call) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    private InviteCode saveInviteCode(Long familyId, LocalDateTime issuedAt) {
        return inviteCodeRepository.saveAndFlush(
            InviteCodeFixture.inviteCode()
                .familyId(familyId)
                .code(CODE)
                .issuedAt(issuedAt)
                .create()
        );
    }

    private void reissue(InviteCode inviteCode) {
        inviteCode.reissue("X9Y8Z7", LocalDateTime.now());
        inviteCodeRepository.saveAndFlush(inviteCode);
    }

    private Long saveFamily() {
        var leaderId = memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();

        return familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        ).getId();
    }

}
