package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.member.fixture.MemberFixture;
import com.yakmeogeotgae.member.infrastructure.MemberRepository;
import com.yakmeogeotgae.shared.Covers;
import com.yakmeogeotgae.shared.IntegrationTest;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.junit.jupiter.api.Test;

@IntegrationTest
@RequiredArgsConstructor
class SocialAccountReaderTest {

    private final SocialAccountReader socialAccountReader;
    private final SocialAccountManager socialAccountManager;
    private final MemberRepository memberRepository;

    @Covers("21:AC-1")
    @Test
    void 가입한_소셜_계정으로_그_회원의_식별자를_찾는다() {
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        MemberFixture.saveMember(memberRepository);
        socialAccountManager.append(memberId, new SocialIdentity(SocialProvider.KAKAO, "1001"));

        Long found = socialAccountReader.findMemberId(new SocialIdentity(SocialProvider.KAKAO, "1001"));

        assertThat(found).isEqualTo(memberId);
    }

    @Covers({"20:AC-6", "21:AC-3"})
    @Test
    void 가입하지_않은_소셜_계정이면_가입하지_않았다고_거절한다() {
        socialAccountManager
            .append(
                MemberFixture.saveMember(memberRepository).getId(),
                new SocialIdentity(SocialProvider.KAKAO, "1001")
            );

        assertThatThrownBy(() -> socialAccountReader.findMemberId(new SocialIdentity(SocialProvider.KAKAO, "1002")))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_NOT_SIGNED_UP)
            );
    }

}
