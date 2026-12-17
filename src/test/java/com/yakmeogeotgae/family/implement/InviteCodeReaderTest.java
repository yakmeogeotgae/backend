package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class InviteCodeReaderTest {

    private static final String CODE = "A1B2C3";

    private final InviteCodeReader inviteCodeReader;
    private final InviteCodeRepository inviteCodeRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final FamilyManager familyManager;

    @Covers("61:AC-3")
    @Test
    void 소문자로_입력한_코드로_그_코드의_초대_코드를_찾는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveInviteCode(familyId, LocalDateTime.now());

        var found = inviteCodeReader.findUsableByCode("a1b2c3").orElseThrow();

        assertThat(found.getFamilyId()).isEqualTo(familyId);
    }

    @Covers("61:AC-4")
    @Test
    void 어느_가족의_것도_아닌_코드로_초대_코드를_찾으면_없다() {
        saveInviteCode(FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), LocalDateTime.now());

        assertThat(inviteCodeReader.findUsableByCode("Z9Z9Z9")).isEmpty();
    }

    @Covers({"61:AC-4", "R-FAMILY-5"})
    @Test
    void 만료된_코드로_초대_코드를_찾으면_없다() {
        saveInviteCode(
            FamilyFixture.saveFamily(memberRepository, familyRepository).getId(),
            LocalDateTime.now().minusHours(25)
        );

        assertThat(inviteCodeReader.findUsableByCode(CODE)).isEmpty();
    }

    @Covers("61:AC-3")
    @Test
    void 소문자로_입력한_코드로_참여할_가족의_초대_코드를_찾는다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveInviteCode(familyId, LocalDateTime.now());

        var found = inviteCodeReader.findForJoin(familyId, "a1b2c3").orElseThrow();

        assertThat(found.getFamilyId()).isEqualTo(familyId);
    }

    @Covers("61:AC-8")
    @Test
    void 다른_가족의_코드로_참여할_가족의_초대_코드를_찾으면_없다() {
        saveInviteCode(FamilyFixture.saveFamily(memberRepository, familyRepository).getId(), LocalDateTime.now());
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        inviteCodeRepository.saveAndFlush(
            InviteCodeFixture.inviteCode()
                .familyId(familyId)
                .code("Q1W2E3")
                .create()
        );

        assertThat(inviteCodeReader.findForJoin(familyId, CODE)).isEmpty();
    }

    @Covers({"61:AC-8", "R-FAMILY-5"})
    @Test
    void 만료된_코드로_참여할_가족의_초대_코드를_찾으면_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveInviteCode(familyId, LocalDateTime.now().minusHours(25));

        assertThat(inviteCodeReader.findForJoin(familyId, CODE)).isEmpty();
    }

    @Covers("89:AC-1")
    @Test
    void 쓸_수_있는_코드가_있는_가족의_가족장이_코드를_보면_그_코드를_본다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var issued = saveInviteCode(familyId, LocalDateTime.now());

        var found = inviteCodeReader.findUsable(familyId, leaderId);

        assertThat(found).hasValueSatisfying(inviteCode -> {
            assertThat(inviteCode.getCode()).isEqualTo(issued.getCode());
            assertThat(inviteCode.getFamilyId()).isEqualTo(familyId);
        });
    }

    @Covers({"89:AC-2", "R-FAMILY-5"})
    @Test
    void 만료된_코드만_있는_가족에는_쓸_수_있는_코드가_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        saveInviteCode(familyId, LocalDateTime.now().minusHours(25));

        assertThat(inviteCodeReader.findUsable(familyId, leaderId)).isEmpty();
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

}
