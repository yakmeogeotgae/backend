package com.yakmeogeotgae.family.infrastructure;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

@IntegrationTest
@RequiredArgsConstructor
class InviteCodeRepositoryTest {

    private final InviteCodeRepository inviteCodeRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;

    @Covers("R-FAMILY-4")
    @Test
    void 한_가족에_초대_코드_둘을_저장하면_거절한다() {
        Long familyId = saveFamily();
        inviteCodeRepository.saveAndFlush(inviteCode(familyId, "A1B2C3"));

        assertThatThrownBy(() -> inviteCodeRepository.saveAndFlush(inviteCode(familyId, "X9Y8Z7")))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Covers("R-FAMILY-9")
    @Test
    void 두_가족에_같은_코드를_저장하면_거절한다() {
        inviteCodeRepository.saveAndFlush(inviteCode(saveFamily(), "A1B2C3"));
        Long otherFamilyId = saveFamily();

        assertThatThrownBy(() -> inviteCodeRepository.saveAndFlush(inviteCode(otherFamilyId, "A1B2C3")))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private InviteCode inviteCode(Long familyId, String code) {
        return InviteCodeFixture.inviteCode()
            .familyId(familyId)
            .code(code)
            .create();
    }

    private Long saveFamily() {
        Long leaderId = memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();

        return familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        ).getId();
    }

}
