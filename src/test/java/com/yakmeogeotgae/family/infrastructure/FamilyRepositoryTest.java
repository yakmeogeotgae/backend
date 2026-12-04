package com.yakmeogeotgae.family.infrastructure;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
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
class FamilyRepositoryTest {

    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers("R-FAMILY-2")
    @Test
    void 같은_회원을_한_가족의_구성원으로_두_번_저장하면_거절한다() {
        Long memberId = memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
        Long familyId = familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(memberId)
                .create()
        ).getId();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        assertThatThrownBy(() -> FamilyMemberRows.insert(jdbcTemplate, familyId, memberId))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

}
