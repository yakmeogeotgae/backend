package com.yakmeogeotgae.notification.presentation;

import com.yakmeogeotgae.notification.dto.result.AppNotice;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "AppNotice", description = "앱 안내")
public abstract class AppNoticeControllerDocs {

    @Operation(summary = "앱 안내 조회", description = """
        iOS와 Android 앱의 최소 버전과 이용약관이 바뀌는 날을 본다. 액세스 토큰은 필요 없고, 유효하지 않은 것이 붙어 있어도 응답은 같다.
        앱은 열 때와 앞으로 올 때 부른다.
        두 플랫폼의 최소 버전을 함께 돌려주고, 앱은 자기 플랫폼의 것을 읽는다. 최소 버전보다 낮은 앱은 업데이트해야 쓴다.
        이용약관이 바뀌는 날은 그날이 지나도 서버에서 비울 때까지 나간다.
        두지 않은 값의 필드는 응답에 없다. 셋 다 두지 않았으면 `data`는 빈 객체다.
        """)
    public abstract ApiResponse<AppNotice> findAppNotice();

}
