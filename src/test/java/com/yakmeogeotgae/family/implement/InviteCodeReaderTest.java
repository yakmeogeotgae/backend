package com.yakmeogeotgae.family.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class InviteCodeReaderTest {

    private static final String CODE = "A1B2C3";

    private static final String EXPIRED_CODE = "Q1W2E3";

    private final InviteCodeReader inviteCodeReader;
    private final InviteCodeRepository inviteCodeRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final FamilyManager familyManager;

    private final JdbcTemplate jdbcTemplate;

    @Test
    void 소문자로_입력해도_그_코드의_초대_코드를_찾고_만료됐거나_어느_가족의_것도_아닌_코드이면_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveInviteCode(familyId, CODE, LocalDateTime.now());
        saveInviteCode(
            FamilyFixture.saveFamily(memberRepository, familyRepository).getId(),
            EXPIRED_CODE,
            LocalDateTime.now().minusHours(25)
        );

        assertThat(inviteCodeReader.findUsableByCode("a1b2c3")).get()
            .extracting(InviteCode::getFamilyId)
            .isEqualTo(familyId);
        assertThat(inviteCodeReader.findUsableByCode(EXPIRED_CODE)).isEmpty();
        assertThat(inviteCodeReader.findUsableByCode("Z9Z9Z9")).isEmpty();
    }

    @Test
    void 소문자로_입력해도_참여할_가족의_초대_코드를_찾고_만료됐거나_다른_가족의_코드이면_없다() {
        var familyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        var expiredFamilyId = FamilyFixture.saveFamily(memberRepository, familyRepository).getId();
        saveInviteCode(familyId, CODE, LocalDateTime.now());
        saveInviteCode(expiredFamilyId, EXPIRED_CODE, LocalDateTime.now().minusHours(25));

        assertThat(inviteCodeReader.findUsableByFamily(familyId, "a1b2c3")).get()
            .extracting(InviteCode::getFamilyId)
            .isEqualTo(familyId);
        assertThat(inviteCodeReader.findUsableByFamily(expiredFamilyId, EXPIRED_CODE)).isEmpty();
        assertThat(inviteCodeReader.findUsableByFamily(expiredFamilyId, CODE)).isEmpty();
    }

    @Test
    void 가족장이_코드를_보면_쓸_수_있는_코드를_보고_만료된_코드만_있으면_없다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var expiredFamilyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        saveInviteCode(familyId, CODE, LocalDateTime.now());
        saveInviteCode(expiredFamilyId, EXPIRED_CODE, LocalDateTime.now().minusHours(25));

        assertThat(inviteCodeReader.findUsable(familyId, leaderId)).get()
            .extracting(InviteCode::getFamilyId, InviteCode::getCode)
            .containsExactly(familyId, CODE);
        assertThat(inviteCodeReader.findUsable(expiredFamilyId, leaderId)).isEmpty();
    }

    @Test
    void 가족장이_아닌_구성원이_코드를_보면_권한이_없다고_거절한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        saveInviteCode(familyId, CODE, LocalDateTime.now());

        assertRejected(() -> inviteCodeReader.findUsable(familyId, memberId), ErrorCode.DEFAULT_FORBIDDEN);
    }

    private void saveInviteCode(Long familyId, String code, LocalDateTime issuedAt) {
        inviteCodeRepository.saveAndFlush(
            InviteCodeFixture.inviteCode()
                .familyId(familyId)
                .code(code)
                .issuedAt(issuedAt)
                .create()
        );
    }

}
