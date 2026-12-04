package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyManagerTest {

    private final FamilyManager familyManager;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers({"58:AC-1", "R-FAMILY-1"})
    @Test
    void 가족을_만들면_정리한_이름의_가족이_남고_만든_회원이_구성원이자_가족장이다() {
        var memberId = saveMember();

        var created = familyManager.create(memberId, "  우리   가족  ");

        assertThat(familyRepository.findAll()).singleElement().satisfies(family -> {
            assertThat(family.getId()).isEqualTo(created.getId());
            assertThat(family.getName().value()).isEqualTo("우리 가족");
            assertThat(family.isLeader(memberId)).isTrue();
        });
        assertThat(familyMemberRepository.findAll()).singleElement().satisfies(saved -> {
            assertThat(saved.getFamilyId()).isEqualTo(created.getId());
            assertThat(saved.getMemberId()).isEqualTo(memberId);
        });
    }

    @Covers("58:AC-6")
    @Test
    void 같은_이름의_가족이_있어도_새_가족을_만든다() {
        var memberId = saveMember();
        var first = familyManager.create(memberId, "우리 가족");

        var second = familyManager.create(memberId, "우리 가족");

        assertThat(second.getId()).isNotEqualTo(first.getId());
        assertThat(familyRepository.count()).isEqualTo(2);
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

    @Covers({"96:AC-10", "R-FAMILY-1"})
    @Test
    void 가족장의_구성원_기록을_저장하지_못하면_가족도_남지_않는다() {
        var memberId = saveMember();
        // 저장소를 대역으로 바꾸지 않고, 구성원 기록의 저장이 실패하도록 DB에 잠깐 제약을 건다.
        jdbcTemplate.execute("ALTER TABLE family_member ADD CONSTRAINT reject_member CHECK (member_id < 0)");
        try {
            assertThatThrownBy(() -> familyManager.create(memberId, "우리 가족"))
                .isInstanceOf(DataIntegrityViolationException.class);
        } finally {
            jdbcTemplate.execute("ALTER TABLE family_member DROP CONSTRAINT reject_member");
        }

        assertThat(familyRepository.count()).isZero();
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
