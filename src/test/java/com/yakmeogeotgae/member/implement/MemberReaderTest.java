package com.yakmeogeotgae.member.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class MemberReaderTest {

    private final MemberReader memberReader;
    private final MemberRepository memberRepository;

    @Test
    void 가입한_회원을_ID로_찾고_탈퇴한_회원이면_리소스를_찾을_수_없다고_거절한다() {
        var memberId = save(MemberFixture.member().create()).getId();
        var withdrawn = save(MemberFixture.member().create());
        withdrawn.withdraw(LocalDateTime.of(2026, 12, 2, 9, 0));
        var withdrawnId = save(withdrawn).getId();

        assertThat(memberReader.find(memberId).getId()).isEqualTo(memberId);
        assertRejected(() -> memberReader.find(withdrawnId), ErrorCode.DEFAULT_NOT_FOUND);
    }

    @Covers({"164:AC-10", "R-MEMBER-4"})
    @Test
    void 기록을_남긴_회원을_찾으면_탈퇴한_회원도_돌려준다() {
        Long remaining = save(MemberFixture.member().create()).getId();
        Member withdrawn = save(MemberFixture.member().create());
        withdrawn.withdraw(LocalDateTime.of(2026, 12, 4, 9, 0));
        Long withdrawnId = save(withdrawn).getId();

        List<Member> found = memberReader.findForRecords(List.of(remaining, withdrawnId));

        assertThat(found).extracting(Member::getId)
            .containsExactlyInAnyOrder(remaining, withdrawnId);
    }

    private Member save(Member member) {
        return memberRepository.saveAndFlush(member);
    }

}
