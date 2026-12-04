package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.InviteCodeFixture;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.family.infrastructure.InviteCodeRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import java.util.Random;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;

/** 난수를 고정해, 다시 발급한 뒤에 남는 코드가 새로 만든 코드인지 확인한다. */
@IntegrationTest
@RequiredArgsConstructor
class InviteCodeManagerTest {

    private static final long SEED = 20261204L;
    private static final String PREVIOUS_CODE = "A1B2C3";

    private final InviteCodeManager inviteCodeManager;
    private final InviteCodeRepository inviteCodeRepository;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final TransactionTemplate transactionTemplate;

    @Covers({"60:AC-2", "R-FAMILY-4"})
    @Test
    void 초대_코드가_있는_가족에_발급하면_이전_코드_대신_새로_만든_코드가_남는다() {
        Long familyId = saveFamily();
        inviteCodeRepository.saveAndFlush(
            InviteCodeFixture.inviteCode()
                .familyId(familyId)
                .code(PREVIOUS_CODE)
                .create()
        );
        String newCode = new InviteCodeGenerator(new Random(SEED)).generate();
        InviteCodeManager seededManager = new InviteCodeManager(
            inviteCodeRepository,
            new InviteCodeGenerator(new Random(SEED))
        );

        // 직접 만든 객체에는 트랜잭션이 걸리지 않아 트랜잭션 안에서 부른다.
        transactionTemplate.executeWithoutResult(status -> seededManager.issue(familyId));

        assertThat(newCode).isNotEqualTo(PREVIOUS_CODE);
        assertThat(inviteCodeRepository.findAll()).singleElement()
            .satisfies(saved -> assertThat(saved.getCode()).isEqualTo(newCode));
    }

    @Covers("R-FAMILY-4")
    @Test
    void 초대_코드가_있는_가족에_다시_발급하면_돌려준_코드가_DB에_남는다() {
        var familyId = saveFamily();
        inviteCodeManager.issue(familyId);

        var reissued = inviteCodeManager.issue(familyId);

        assertThat(inviteCodeRepository.findAll()).singleElement()
            .satisfies(saved -> assertThat(saved.getCode()).isEqualTo(reissued.getCode()));
    }

    @Covers("64:AC-5")
    @Test
    void 가족의_초대_코드를_지우면_그_가족의_행만_없어진다() {
        var familyId = saveFamily();
        inviteCodeManager.issue(familyId);
        var otherFamilyId = saveFamily();
        inviteCodeManager.issue(otherFamilyId);

        inviteCodeManager.delete(familyId);

        assertThat(inviteCodeRepository.findAll()).extracting(InviteCode::getFamilyId)
            .containsExactly(otherFamilyId);
    }

    @Covers("64:AC-5")
    @Test
    void 초대_코드가_없는_가족의_초대_코드를_지워도_성공한다() {
        var familyId = saveFamily();

        assertThatCode(() -> inviteCodeManager.delete(familyId)).doesNotThrowAnyException();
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
