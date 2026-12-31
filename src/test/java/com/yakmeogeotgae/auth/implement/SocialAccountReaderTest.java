package com.yakmeogeotgae.auth.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;
import static org.assertj.core.api.Assertions.assertThat;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class SocialAccountReaderTest {

    private final SocialAccountReader socialAccountReader;
    private final SocialAccountManager socialAccountManager;
    private final MemberRepository memberRepository;

    @Test
    void 가입한_소셜_계정으로_그_회원의_식별자를_찾고_제공자나_소셜_식별자가_다르면_가입하지_않았다고_거절한다() {
        var memberId = MemberFixture.saveMember(memberRepository).getId();
        var appleMemberId = MemberFixture.saveMember(memberRepository).getId();
        var kakao = new SocialIdentity(SocialProvider.KAKAO, "1001");
        var apple = new SocialIdentity(SocialProvider.APPLE, "2001");
        socialAccountManager.append(memberId, kakao);
        socialAccountManager.append(appleMemberId, apple);

        assertThat(socialAccountReader.findMemberId(kakao)).isEqualTo(memberId);
        assertThat(socialAccountReader.findMemberId(apple)).isEqualTo(appleMemberId);
        assertRejected(
            () -> socialAccountReader.findMemberId(new SocialIdentity(SocialProvider.KAKAO, "2001")),
            ErrorCode.MEMBER_NOT_SIGNED_UP
        );
    }

}
