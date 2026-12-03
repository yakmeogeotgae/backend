package com.yakmeogeotgae.member.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.member.application.dto.UpdateMemberProfile;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.Nickname;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import com.yakmeogeotgae.member.domain.SignUpConsent;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import com.yakmeogeotgae.shared.error.FieldViolation;
import java.time.LocalDateTime;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@IntegrationTest
@RequiredArgsConstructor
class MemberServiceTest {

    private final MemberService memberService;
    private final MemberRepository memberRepository;

    @Covers("18:AC-1")
    @Test
    void 두_값을_모두_다르게_보내면_둘_다_저장된다() {
        Long memberId = saveMember().getId();

        Member updated = memberService.updateMember(memberId, UpdateMemberProfile.of("누나", "ICON_3"));

        assertProfile(updated, "누나", ProfileIcon.ICON_3);
        assertProfile(saved(memberId), "누나", ProfileIcon.ICON_3);
    }

    @Covers("18:AC-2")
    @ParameterizedTest
    @CsvSource({"누나, ICON_1", "콩이 누나, ICON_3"})
    void 한_값만_다르게_보내면_그_값만_바뀐다(String nickname, ProfileIcon profileIcon) {
        Long memberId = saveMember().getId();

        memberService.updateMember(memberId, UpdateMemberProfile.of(nickname, profileIcon.name()));

        assertProfile(saved(memberId), nickname, profileIcon);
    }

    @Covers("18:AC-3")
    @Test
    void 지금과_같은_두_값을_보내면_지금의_회원을_돌려준다() {
        Long memberId = saveMember().getId();

        Member updated = memberService.updateMember(memberId, UpdateMemberProfile.of("콩이 누나", "ICON_1"));

        assertProfile(updated, "콩이 누나", ProfileIcon.ICON_1);
        assertProfile(saved(memberId), "콩이 누나", ProfileIcon.ICON_1);
    }

    @Covers("18:AC-4")
    @Test
    void 앞뒤_공백과_연속한_공백이_있는_닉네임은_정리해_저장한다() {
        Long memberId = saveMember().getId();

        Member updated = memberService.updateMember(memberId, UpdateMemberProfile.of("  콩이   형  ", "ICON_1"));

        assertThat(updated.getNickname().value()).isEqualTo("콩이 형");
        assertThat(saved(memberId).getNickname().value()).isEqualTo("콩이 형");
    }

    @Covers("18:AC-5")
    @ParameterizedTest
    @ValueSource(ints = {1, 30})
    void 닉네임이_1자나_30자면_바꾼다(int length) {
        Long memberId = saveMember().getId();
        String nickname = "가".repeat(length);

        memberService.updateMember(memberId, UpdateMemberProfile.of(nickname, "ICON_1"));

        assertThat(saved(memberId).getNickname().value()).isEqualTo(nickname);
    }

    @Covers("18:AC-5")
    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가가"})
    void 닉네임이_0자나_31자면_거절하고_기존_닉네임을_유지한다(String nickname) {
        Long memberId = saveMember().getId();

        assertRejected(memberId, UpdateMemberProfile.of(nickname, "ICON_1"), "nickname");

        assertProfile(saved(memberId), "콩이 누나", ProfileIcon.ICON_1);
    }

    @Covers("18:AC-9")
    @ParameterizedTest
    @CsvSource({"누나!, ICON_3, nickname", "누나, ICON_9, profileIcon"})
    void 두_값_중_하나가_규칙에_어긋나면_거절하고_둘_다_바꾸지_않는다(String nickname, String profileIcon, String field) {
        Long memberId = saveMember().getId();

        assertRejected(memberId, UpdateMemberProfile.of(nickname, profileIcon), field);

        assertProfile(saved(memberId), "콩이 누나", ProfileIcon.ICON_1);
    }

    @Covers("18:AC-10")
    @Test
    void 없는_회원의_정보를_바꾸면_리소스를_찾을_수_없다고_거절한다() {
        assertNotFound(9999L);
    }

    @Covers("18:AC-10")
    @Test
    void 삭제된_회원의_정보를_바꾸면_리소스를_찾을_수_없다고_거절하고_바꾸지_않는다() {
        Member member = saveMember();
        member.delete(LocalDateTime.of(2026, 12, 3, 9, 0));
        Long memberId = memberRepository.saveAndFlush(member).getId();

        assertNotFound(memberId);

        assertProfile(saved(memberId), "콩이 누나", ProfileIcon.ICON_1);
    }

    private void assertRejected(Long memberId, UpdateMemberProfile profile, String field) {
        assertThatThrownBy(() -> memberService.updateMember(memberId, profile))
            .isInstanceOfSatisfying(CustomException.class, e -> {
                assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_VALIDATION_FAILED);
                assertThat(e.getErrors()).extracting(FieldViolation::field).containsExactly(field);
            });
    }

    private void assertNotFound(Long memberId) {
        assertThatThrownBy(() -> memberService.updateMember(memberId, UpdateMemberProfile.of("누나", "ICON_1")))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.DEFAULT_NOT_FOUND)
            );
    }

    private Member saveMember() {
        return memberRepository.saveAndFlush(
            Member.signUp(new Nickname("콩이 누나"), ProfileIcon.ICON_1, new SignUpConsent(true, true, true))
        );
    }

    private Member saved(Long memberId) {
        return memberRepository.findById(memberId).orElseThrow();
    }

    private void assertProfile(Member member, String nickname, ProfileIcon profileIcon) {
        assertThat(member.getNickname().value()).isEqualTo(nickname);
        assertThat(member.getProfileIcon()).isEqualTo(profileIcon);
    }

}
