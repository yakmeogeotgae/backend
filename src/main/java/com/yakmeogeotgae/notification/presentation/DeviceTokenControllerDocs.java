package com.yakmeogeotgae.notification.presentation;

import com.yakmeogeotgae.notification.dto.request.DeviceTokenRegisterRequest;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@Tag(name = "DeviceToken", description = "알림을 받는 기기")
public abstract class DeviceTokenControllerDocs {

    @Operation(summary = "기기 토큰 등록", description = """
        보낸 리프레시 토큰의 로그인에 기기 토큰을 저장해, 그 기기가 알림을 받게 한다. 액세스 토큰은 필요 없다.
        앱은 로그인하거나 가입한 뒤와 FCM이 기기 토큰을 바꾼 때에 부른다.
        로그인 하나에 기기 토큰 하나만 남는다. 다시 등록하면 새 기기 토큰으로 바꾼다. 다른 로그인에 등록된 기기 토큰이면 앞 로그인의 등록은 없어진다.
        로그아웃하거나 탈퇴하면 서버가 등록을 지운다.

        - refreshToken이나 deviceToken이 없거나 공백뿐이거나, deviceToken이 500자를 넘으면 DEFAULT_VALIDATION_FAILED(400)다.
        - 리프레시 토큰이 아니거나, 만료됐거나, 재발급에 이미 썼거나, 로그아웃하거나 탈퇴로 해지한 것이면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> registerDeviceToken(DeviceTokenRegisterRequest request);

}
