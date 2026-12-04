package com.yakmeogeotgae.family.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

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
import java.util.List;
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

    @Covers({"58:AC-7", "58:AC-8", "58:AC-9", "58:AC-10"})
    @Test
    void 회원이_속한_가족을_모두_찾고_속하지_않은_가족은_찾지_않는다() {
        var memberId = saveMember();
        var mine = saveFamily(memberId);
        var joined = saveFamily(saveMember());
        FamilyMemberRows.insert(jdbcTemplate, joined.getId(), memberId);
        saveFamily(saveMember());

        var families = familyReader.findJoinedBy(memberId);

        assertThat(families).extracting(Family::getId, family -> family.isLeader(memberId))
            .containsExactlyInAnyOrder(tuple(mine.getId(), true), tuple(joined.getId(), false));
    }

    @Covers("59:AC-1")
    @Test
    void 가족장이_아닌_구성원도_자기_가족을_찾는다() {
        var family = saveFamily(saveMember());
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        var found = familyReader.findAsMember(family.getId(), memberId);

        assertThat(found.getId()).isEqualTo(family.getId());
    }

    @Covers("59:AC-3")
    @Test
    void 구성원이_아닌_회원은_가족을_찾을_수_없다고_거절한다() {
        var family = saveFamily(saveMember());
        var strangerId = saveMember();

        assertRejected(() -> familyReader.findAsMember(family.getId(), strangerId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"59:AC-1", "59:AC-2"})
    @Test
    void 그_가족의_구성원인_회원의_ID만_찾는다() {
        var leaderId = saveMember();
        var family = saveFamily(leaderId);
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);
        saveFamily(saveMember());

        var memberIds = familyReader.findMemberIds(family.getId());

        assertThat(memberIds).containsExactlyInAnyOrder(leaderId, memberId);
    }

    @Covers({"60:AC-6", "R-FAMILY-8"})
    @Test
    void 가족장이_아닌_구성원이_관리할_가족을_찾으면_권한이_없다고_거절한다() {
        Family family = saveFamily(saveMember());
        Long memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, family.getId(), memberId);

        assertRejected(() -> familyReader.findForLeader(family.getId(), memberId), ErrorCode.DEFAULT_FORBIDDEN);
    }

    @Covers({"60:AC-7", "64:AC-4"})
    @Test
    void 구성원이_아닌_회원이_관리할_가족을_찾으면_가족을_찾을_수_없다고_거절한다() {
        Family family = saveFamily(saveMember());
        Long strangerId = saveMember();

        assertRejected(() -> familyReader.findForLeader(family.getId(), strangerId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers("64:AC-4")
    @Test
    void 삭제한_가족의_가족장이_관리할_가족을_찾으면_가족을_찾을_수_없다고_거절한다() {
        var leaderId = saveMember();
        var family = saveFamily(leaderId);
        family.delete(List.of(), LocalDateTime.now());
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
