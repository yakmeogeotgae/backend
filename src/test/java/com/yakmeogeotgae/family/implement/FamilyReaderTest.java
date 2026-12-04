package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.fixture.FamilyFixture;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyRepository;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyReaderTest {

    private final FamilyReader familyReader;
    private final FamilyRepository familyRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers("R-FAMILY-8")
    @Test
    void 가족장은_관리할_가족을_받는다() {
        Long leaderId = saveMember();
        Family family = saveFamily(leaderId);

        Family found = familyReader.findForLeader(family.getId(), leaderId);

        assertThat(found.getId()).isEqualTo(family.getId());
    }

    @Covers({"60:AC-6", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_관리할_가족을_찾으면_권한이_없다고_거절한다() {
        Family family = saveFamily(saveMember());
        Long memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        assertRejected(() -> familyReader.findForLeader(family.getId(), memberId), ErrorCode.DEFAULT_FORBIDDEN);
    }

    @Covers("60:AC-7")
    @Test
    void 구성원이_아닌_회원이_관리할_가족을_찾으면_가족을_찾을_수_없다고_거절한다() {
        Family family = saveFamily(saveMember());
        Long strangerId = saveMember();

        assertRejected(() -> familyReader.findForLeader(family.getId(), strangerId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("60:AC-7")
    @Test
    void 없는_가족을_관리할_가족으로_찾으면_가족을_찾을_수_없다고_거절한다() {
        Long memberId = saveMember();

        assertRejected(() -> familyReader.findForLeader(999L, memberId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("60:AC-7")
    @Test
    void 삭제된_가족을_가족장이_관리할_가족으로_찾으면_가족을_찾을_수_없다고_거절한다() {
        Long leaderId = saveMember();
        Family family = saveFamily(leaderId);
        family.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(family);

        assertRejected(() -> familyReader.findForLeader(family.getId(), leaderId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    private void assertRejected(ThrowingCallable call, ErrorCode errorCode) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(errorCode)
            );
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

    /** 가족과 가족장의 구성원 기록을 함께 만든다. */
    private Family saveFamily(Long leaderId) {
        Family family = familyRepository.saveAndFlush(
            FamilyFixture.family()
                .leaderId(leaderId)
                .create()
        );
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), leaderId);

        return family;
    }

}
