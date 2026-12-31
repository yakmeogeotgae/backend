package com.yakmeogeotgae.family.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class InviteCodeManagerTest {

    private final InviteCodeManager inviteCodeManager;
    private final InviteCodeRepository inviteCodeRepository;
    private final MemberRepository memberRepository;
    private final FamilyManager familyManager;

    private final JdbcTemplate jdbcTemplate;

    @Covers("60:AC-1")
    @Test
    void 초대_코드가_없는_가족의_가족장이_코드를_만들면_24시간_뒤에_만료되는_6자리_코드가_남는다() {
        Long leaderId = MemberFixture.saveMember(memberRepository).getId();
        Long familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        LocalDateTime before = LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS);

        InviteCode issued = inviteCodeManager.issue(familyId, leaderId);

        assertThat(inviteCodeRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.getFamilyId()).isEqualTo(familyId);
            assertThat(saved.getCode()).isEqualTo(issued.getCode())
                .matches("[A-Z0-9]{6}");
            assertThat(saved.getExpiresAt())
                .isBetween(before.plusHours(24), LocalDateTime.now().plusHours(24).plusNanos(1_000));
        });
    }

    @Test
    void 초대_코드가_있는_가족에_다시_발급하면_이전_코드_대신_돌려준_새_코드만_남는다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var previousCode = inviteCodeManager.issue(familyId, leaderId).getCode();

        var reissued = inviteCodeManager.issue(familyId, leaderId);

        assertThat(reissued.getCode()).isNotEqualTo(previousCode);
        assertThat(inviteCodeRepository.findAll()).singleElement()
            .satisfies(saved -> assertThat(saved.getCode()).isEqualTo(reissued.getCode()));
    }

    @Test
    void 가족장이_아닌_구성원이_코드를_만들면_권한이_없다고_거절하고_초대_코드는_그대로다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        var previousCode = inviteCodeManager.issue(familyId, leaderId).getCode();

        assertRejected(() -> inviteCodeManager.issue(familyId, memberId), ErrorCode.DEFAULT_FORBIDDEN);
        assertThat(inviteCodeRepository.findAll()).extracting(InviteCode::getCode)
            .containsExactly(previousCode);
    }

    @Test
    void 가족의_초대_코드를_지우면_그_가족의_행만_없어지고_이미_없어도_성공한다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        inviteCodeManager.issue(familyId, leaderId);
        var otherLeaderId = MemberFixture.saveMember(memberRepository).getId();
        var otherFamilyId = FamilyFixture.createFamily(familyManager, otherLeaderId).getId();
        inviteCodeManager.issue(otherFamilyId, otherLeaderId);

        inviteCodeManager.delete(familyId);
        inviteCodeManager.delete(familyId);

        assertThat(inviteCodeRepository.findAll()).extracting(InviteCode::getFamilyId)
            .containsExactly(otherFamilyId);
    }

}
