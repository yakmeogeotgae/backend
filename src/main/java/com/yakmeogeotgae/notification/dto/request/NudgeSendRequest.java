package com.yakmeogeotgae.notification.dto.request;

import com.yakmeogeotgae.notification.domain.NudgePhrase;
import com.yakmeogeotgae.notification.dto.command.NewNudge;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record NudgeSendRequest(
    @NotEmpty(message = "receiverIds는 하나 이상이어야 합니다.")
    @Schema(description = "받는 구성원의 회원 id. 하나 이상이다. 같은 id가 여러 번 있으면 한 번으로 본다", example = "[5, 6]")
    List<@NotNull(message = "receiverIds의 항목은 비울 수 없습니다.") Long> receiverIds,

    @NotNull(message = "phrase는 필수입니다.")
    @Schema(description = "준비된 문구. TIME_TO_GIVE는 `약 먹일 시간이에요`, TAKE_CARE는 `{반려동물 이름} 약 챙겨 주세요`, RECORD_IF_GIVEN은 `먹였으면 기록해 주세요`다", example = "TAKE_CARE")
    NudgePhrase phrase
) {

    public NewNudge toNewNudge() {
        return NewNudge.of(receiverIds, phrase);
    }

}
