package com.yakmeogeotgae.auth.implement;

import static com.yakmeogeotgae.shared.Rejections.assertRejected;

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
class SocialAccountValidatorTest {

    private final SocialAccountValidator socialAccountValidator;
    private final SocialAccountManager socialAccountManager;
    private final MemberRepository memberRepository;

    @Test
    void 이미_가입한_소셜_계정은_가입_확인에서_거절한다() {
        var identity = new SocialIdentity(SocialProvider.KAKAO, "1001");
        socialAccountManager.append(MemberFixture.saveMember(memberRepository).getId(), identity);

        assertRejected(
            () -> socialAccountValidator.validateNotSignedUp(identity),
            ErrorCode.MEMBER_ALREADY_SIGNED_UP
        );
    }

}
