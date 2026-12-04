package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 회원이 입력한 초대 코드를 입력 제한(R-FAMILY-11) 아래에서 확인한다. 걸린 회원의 입력은 코드를 찾기 전에 거절하고, 쓸 수 있는 코드가 아니면 틀린 입력을 기록한 뒤 거절한다.
 * 트랜잭션을 열지 않는다. 열면 거절할 때 틀린 입력의 기록도 되돌아간다.
 */
@Component
@RequiredArgsConstructor
public class InviteCodeVerifier {

    private final InviteAttemptLimitReader inviteAttemptLimitReader;
    private final InviteAttemptLimitManager inviteAttemptLimitManager;
    private final InviteCodeReader inviteCodeReader;

    /** 입력한 코드의 쓸 수 있는 초대 코드를 돌려준다. 그런 코드가 없으면 리소스를 찾을 수 없다고 거절한다. */
    public InviteCode verify(Long memberId, String code) {
        return verifyUnderLimit(memberId, () -> inviteCodeReader.findUsableByCode(code));
    }

    /** 가족에 참여할 때 쓰는 초대 코드를 돌려준다. 입력한 코드가 그 가족의 쓸 수 있는 코드가 아니면 리소스를 찾을 수 없다고 거절한다. */
    public InviteCode verifyForJoin(Long memberId, Long familyId, String code) {
        return verifyUnderLimit(memberId, () -> inviteCodeReader.findForJoin(familyId, code));
    }

    private InviteCode verifyUnderLimit(Long memberId, Supplier<Optional<InviteCode>> lookup) {
        LocalDateTime now = LocalDateTime.now();

        inviteAttemptLimitReader.find(memberId).ifPresent(limit -> limit.validateAllowed(now));

        Optional<InviteCode> found = lookup.get();

        if (found.isPresent()) {
            return found.get();
        }

        // 이번 틀린 입력으로 걸렸으면 제한 응답이 리소스를 찾을 수 없다는 응답보다 앞선다.
        inviteAttemptLimitManager.recordFailedAttempt(memberId, now).validateAllowed(now);

        throw new CustomException(ErrorCode.DEFAULT_NOT_FOUND);
    }

}
