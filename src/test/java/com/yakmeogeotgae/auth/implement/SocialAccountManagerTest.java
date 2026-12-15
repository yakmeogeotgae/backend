package com.yakmeogeotgae.auth.implement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.yakmeogeotgae.auth.domain.SocialProvider;
import com.yakmeogeotgae.auth.dto.result.SocialIdentity;
import com.yakmeogeotgae.auth.infrastructure.SocialAccountRepository;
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
class SocialAccountManagerTest {

    private final SocialAccountManager socialAccountManager;
    private final SocialAccountRepository socialAccountRepository;
    private final MemberRepository memberRepository;

    @Covers({"15:AC-14", "R-AUTH-1"})
    @Test
    void 이미_가입한_소셜_계정은_가입_확인에서_거절한다() {
        var identity = new SocialIdentity(SocialProvider.KAKAO, "1001");
        socialAccountManager.append(MemberFixture.saveMember(memberRepository).getId(), identity);

        assertThatThrownBy(() -> socialAccountManager.rejectSignedUp(identity))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_ALREADY_SIGNED_UP)
            );
    }

    /** 사전 확인을 거치지 않고 저장소의 유일 제약이 거절하는 경로(동시 가입에서 진 쪽이 지난다)를 확인한다. */
    @Covers({"15:AC-14", "15:AC-15", "R-AUTH-1"})
    @Test
    void 이미_저장된_소셜_계정을_다른_회원에게_저장하려_하면_이미_가입한_회원이라고_거절하고_기존_계정은_남는다() {
        Long memberId = MemberFixture.saveMember(memberRepository).getId();
        Long otherMemberId = MemberFixture.saveMember(memberRepository).getId();
        SocialIdentity identity = new SocialIdentity(SocialProvider.KAKAO, "1001");
        socialAccountManager.append(memberId, identity);

        assertThatThrownBy(() -> socialAccountManager.append(otherMemberId, identity))
            .isInstanceOfSatisfying(
                CustomException.class,
                e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.MEMBER_ALREADY_SIGNED_UP)
            );
        assertThat(socialAccountRepository.count()).isEqualTo(1);
        assertThat(socialAccountRepository.findAll().getFirst().getMemberId()).isEqualTo(memberId);
    }

}
