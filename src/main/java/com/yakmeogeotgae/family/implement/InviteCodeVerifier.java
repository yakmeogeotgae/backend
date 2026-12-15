package com.yakmeogeotgae.family.implement;

import com.yakmeogeotgae.family.domain.InviteCode;
import com.yakmeogeotgae.shared.error.CustomException;
import com.yakmeogeotgae.shared.error.ErrorCode;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 트랜잭션을 열지 않는다. 열면 거절할 때 틀린 입력의 기록도 되돌아간다. */
@Component
@RequiredArgsConstructor
public class InviteCodeVerifier {

    private final InviteAttemptLimitReader inviteAttemptLimitReader;
    private final InviteAttemptLimitManager inviteAttemptLimitManager;
    private final InviteCodeReader inviteCodeReader;

    public InviteCode verify(Long memberId, String code) {
        InviteCode inviteCode = verifyUnderLimit(memberId, () -> inviteCodeReader.findUsableByCode(code));

        return inviteCode;
    }

    public InviteCode verifyForJoin(Long memberId, Long familyId, String code) {
        InviteCode inviteCode = verifyUnderLimit(memberId, () -> inviteCodeReader.findForJoin(familyId, code));

        return inviteCode;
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
