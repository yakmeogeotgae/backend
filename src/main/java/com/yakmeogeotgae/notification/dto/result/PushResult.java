package com.yakmeogeotgae.notification.dto.result;

import java.util.List;
import lombok.AccessLevel;
import lombok.Builder;

/**
 * @param successCount FCM이 받은 기기의 수. 기기에 도착했는지는 모른다.
 * @param unusableTokens 더는 쓸 수 없어 등록을 지워야 하는 기기 토큰
 */
@Builder(access = AccessLevel.PRIVATE)
public record PushResult(
    int successCount,
    List<String> unusableTokens
) {

    public static PushResult of(int successCount, List<String> unusableTokens) {
        return PushResult.builder()
            .successCount(successCount)
            .unusableTokens(unusableTokens)
            .build();
    }

}
