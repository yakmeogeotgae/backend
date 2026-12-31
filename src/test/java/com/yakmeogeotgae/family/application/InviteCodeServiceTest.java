package com.yakmeogeotgae.family.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.dto.command.CheckInviteCode;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class InviteCodeServiceTest {

    private final FamilyManager familyManager;
    private final InviteCodeService inviteCodeService;
    private final MemberRepository memberRepository;
    private final FamilyMemberRepository familyMemberRepository;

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
