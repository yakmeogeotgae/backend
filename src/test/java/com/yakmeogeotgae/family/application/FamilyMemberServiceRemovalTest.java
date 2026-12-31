package com.yakmeogeotgae.family.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.implement.FamilyManager;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyMemberServiceRemovalTest {

    private final FamilyManager familyManager;
    private final FamilyMemberService familyMemberService;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Test
    void 가족장이_차단을_풀면_그_회원은_내보낸_사람_목록에_없고_구성원이_아니다() {
        var leaderId = MemberFixture.saveMember(memberRepository).getId();
        var familyId = FamilyFixture.createFamily(familyManager, leaderId).getId();
        var removedId = saveRemovedMember(leaderId, familyId);

        familyMemberService.unbanMember(leaderId, familyId, removedId);

        assertThat(familyMemberService.findBannedMembers(leaderId, familyId)).isEmpty();
        assertThat(familyMemberService.findMembers(leaderId, familyId).members()).extracting(Member::getId)
            .containsExactly(leaderId);
    }

    private Long saveRemovedMember(Long leaderId, Long familyId) {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);
        familyMemberService.removeMember(leaderId, familyId, memberId);

        return memberId;
    }

}
