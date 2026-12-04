package com.yakmeogeotgae.family.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.family.application.dto.CheckInviteCode;
import com.yakmeogeotgae.family.application.dto.JoinFamily;
import com.yakmeogeotgae.family.application.dto.NewFamily;
import com.yakmeogeotgae.family.domain.Family;
import com.yakmeogeotgae.family.domain.FamilyMember;
import com.yakmeogeotgae.family.fixture.FamilyMemberRows;
import com.yakmeogeotgae.family.infrastructure.FamilyMemberRepository;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;

@IntegrationTest
@RequiredArgsConstructor
class FamilyServiceJoinTest {

    private final FamilyService familyService;
    private final FamilyRepository familyRepository;
    private final FamilyMemberRepository familyMemberRepository;
    private final MemberRepository memberRepository;
    private final JdbcTemplate jdbcTemplate;

    @Covers("61:AC-1")
    @Test
    void 구성원이_아닌_회원이_코드를_확인하면_참여하지_않은_가족을_받고_구성원이_되지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);

        var invited = familyService.findInvitedFamily(saveMember(), CheckInviteCode.from(code));

        assertThat(invited.family().getId()).isEqualTo(familyId);
        assertThat(invited.family().getName().value()).isEqualTo("우리 가족");
        assertThat(invited.joined()).isFalse();
        assertThat(findMemberIds()).containsExactly(leaderId);
    }

    @Covers("61:AC-2")
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void 구성원이_자기_가족의_코드를_확인하면_이미_참여한_가족을_받는다(boolean asLeader) {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);
        var memberId = asLeader ? leaderId : addMember(familyId);

        var invited = familyService.findInvitedFamily(memberId, CheckInviteCode.from(code));

        assertThat(invited.family().getId()).isEqualTo(familyId);
        assertThat(invited.joined()).isTrue();
    }

    @Covers("61:AC-4")
    @Test
    void 삭제된_가족의_코드를_확인하면_가족을_찾을_수_없다고_거절한다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);
        deleteFamily(familyId);

        assertNotFound(() -> familyService.findInvitedFamily(saveMember(), CheckInviteCode.from(code)));
    }

    @Covers("61:AC-5")
    @Test
    void 구성원이_아닌_회원이_가족의_코드로_참여하면_그_가족의_구성원이_된다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);
        var memberId = saveMember();

        var joined = familyService.joinFamily(memberId, JoinFamily.of(familyId, code));

        assertThat(joined.getId()).isEqualTo(familyId);
        assertThat(joined.isLeader(memberId)).isFalse();
        assertThat(findMemberIds()).containsExactlyInAnyOrder(leaderId, memberId);
    }

    @Covers("61:AC-6")
    @Test
    void 같은_코드로_두_회원이_차례로_참여하면_두_회원_모두_구성원이_된다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);
        var first = saveMember();
        var second = saveMember();

        familyService.joinFamily(first, JoinFamily.of(familyId, code));
        familyService.joinFamily(second, JoinFamily.of(familyId, code));

        assertThat(findMemberIds()).containsExactlyInAnyOrder(leaderId, first, second);
    }

    @Covers({"61:AC-7", "R-FAMILY-2"})
    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void 구성원이_자기_가족의_코드로_참여하면_그_가족을_받고_구성원_기록은_늘지_않는다(boolean asLeader) {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);
        var otherId = addMember(familyId);
        var memberId = asLeader ? leaderId : otherId;

        var joined = familyService.joinFamily(memberId, JoinFamily.of(familyId, code));

        assertThat(joined.getId()).isEqualTo(familyId);
        assertThat(joined.isLeader(memberId)).isEqualTo(asLeader);
        assertThat(findMemberIds()).containsExactlyInAnyOrder(leaderId, otherId);
    }

    @Covers("61:AC-8")
    @Test
    void 그_가족의_코드가_아닌_코드로_참여하면_거절하고_구성원_기록이_생기지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var otherLeaderId = saveMember();
        var otherCode = issueCode(otherLeaderId, createFamily(otherLeaderId));
        var memberId = saveMember();

        assertNotFound(() -> familyService.joinFamily(memberId, JoinFamily.of(familyId, otherCode)));
        assertThat(findMemberIds()).containsExactlyInAnyOrder(leaderId, otherLeaderId);
    }

    @Covers("61:AC-8")
    @Test
    void 없는_가족에_참여하면_가족을_찾을_수_없다고_거절하고_구성원_기록이_생기지_않는다() {
        var leaderId = saveMember();
        var code = issueCode(leaderId, createFamily(leaderId));
        var memberId = saveMember();

        assertNotFound(() -> familyService.joinFamily(memberId, JoinFamily.of(999_999L, code)));
        assertThat(findMemberIds()).containsExactly(leaderId);
    }

    @Covers("61:AC-8")
    @Test
    void 삭제된_가족에_그_가족의_코드로_참여하면_가족을_찾을_수_없다고_거절하고_구성원_기록이_생기지_않는다() {
        var leaderId = saveMember();
        var familyId = createFamily(leaderId);
        var code = issueCode(leaderId, familyId);
        deleteFamily(familyId);
        var memberId = saveMember();

        assertNotFound(() -> familyService.joinFamily(memberId, JoinFamily.of(familyId, code)));
        assertThat(findMemberIds()).containsExactly(leaderId);
    }

    private void assertNotFound(ThrowingCallable call) {
        assertThatThrownBy(call)
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    private String issueCode(Long leaderId, Long familyId) {
        return familyService.issueInviteCode(leaderId, familyId).getCode();
    }

    private void deleteFamily(Long familyId) {
        Family family = familyRepository.findById(familyId).orElseThrow();
        family.delete(LocalDateTime.now());
        familyRepository.saveAndFlush(family);
    }

    private Long addMember(Long familyId) {
        var memberId = saveMember();
        FamilyMemberRows.insert(jdbcTemplate, familyId, memberId);

        return memberId;
    }

    private List<Long> findMemberIds() {
        return familyMemberRepository.findAll()
            .stream()
            .map(FamilyMember::getMemberId)
            .toList();
    }

    private Long createFamily(Long leaderId) {
        return familyService.createFamily(leaderId, NewFamily.from("우리 가족")).getId();
    }

    private Long saveMember() {
        return memberRepository.saveAndFlush(
            MemberFixture.member().create()
        ).getId();
    }

}
