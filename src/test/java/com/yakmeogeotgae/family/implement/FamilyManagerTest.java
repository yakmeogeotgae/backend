package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyManagerTest {

    private final FamilyManager familyManager;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers("61:AC-5")
    @Test
    void 구성원이_아닌_회원이_참여하면_그_가족의_구성원이_된다() {
        var familyId = saveFamily();
        var memberId = saveMember();

        familyManager.join(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.getFamilyId()).isEqualTo(familyId);
            assertThat(saved.getMemberId()).isEqualTo(memberId);
        });
    }

    @Covers("61:AC-5")
    @Test
    void 다른_가족의_구성원인_회원도_참여하면_그_가족의_구성원이_된다() {
        var memberId = saveMember();
        var otherFamilyId = saveFamily();
        FamilyMemberRows.insert(jdbcTemplate, otherFamilyId, memberId);
        var familyId = saveFamily();

        familyManager.join(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).extracting(FamilyMember::getFamilyId)
            .containsExactlyInAnyOrder(otherFamilyId, familyId);
    }

    @Covers({"61:AC-7", "R-FAMILY-2"})
    @Test
    void 이미_구성원인_회원이_참여해도_구성원_기록은_늘지_않는다() {
        var familyId = saveFamily();
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        familyManager.join(familyId, memberId);

        assertThat(familyMemberRepository.findAll()).extracting(FamilyMember::getMemberId)
            .containsExactly(memberId);
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

    private Long saveFamily() {
        var leaderId = saveMember();

        return familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        ).getId();
    }

}
