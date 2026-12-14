package com.yakmeogeotgae.member.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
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

    @Covers("16:AC-1")
    @Test
    void 가입한_회원의_ID로_찾으면_그_회원의_닉네임과_프로필_아이콘을_돌려준다() {
        Long memberId = save(
            MemberFixture.member()
                .nickname("콩이 누나")
                .profileIcon(ProfileIcon.ICON_2)
                .create()
        ).getId();

        Member found = memberReader.find(memberId);

        assertThat(found.getId()).isEqualTo(memberId);
        assertThat(found.getNickname().value()).isEqualTo("콩이 누나");
        assertThat(found.getProfileIcon()).isEqualTo(ProfileIcon.ICON_2);
    }

    @Covers("16:AC-7")
    @Test
    void 삭제된_회원을_찾으면_리소스를_찾을_수_없다고_거절한다() {
        Member member = save(MemberFixture.member().create());
        member.delete(LocalDateTime.of(2026, 12, 2, 9, 0));
        Long memberId = memberRepository.saveAndFlush(member).getId();

        assertThatThrownBy(() -> memberReader.find(memberId))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    @Covers({"59:AC-1", "59:AC-2"})
    @Test
    void 회원_여럿의_ID로_찾으면_받은_회원_가운데_탈퇴하지_않은_회원만_돌려준다() {
        Long remaining = save(
            MemberFixture.member()
                .nickname("콩이 누나")
                .create()
        ).getId();
        save(
            MemberFixture.member()
                .nickname("받지 않은 회원")
                .create()
        );
        Member withdrawn = save(MemberFixture.member().create());
        withdrawn.withdraw(LocalDateTime.of(2026, 12, 4, 9, 0));
        Long withdrawnId = save(withdrawn).getId();

        List<Member> found = memberReader.findAll(List.of(remaining, withdrawnId));

        assertThat(found).extracting(Member::getId, member -> member.getNickname().value())
            .containsExactly(tuple(remaining, "콩이 누나"));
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
