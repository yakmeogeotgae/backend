package com.yakmeogeotgae.shared.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.logging.LogLevel;
import org.springframework.http.HttpStatus;

/**
 * 응답의 {@code code}는 {@link #name()}이다. 기능의 오류 코드는 {@code <기능>_<사유>}로 이름 짓고 기능별로 묶어 아래에 더한다. 앱이 코드로 분기하므로 이름은 바꾸지 않는다.
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    // @formatter:off
    DEFAULT_MALFORMED_REQUEST      (HttpStatus.BAD_REQUEST, "요청 형식이 올바르지 않습니다.", LogLevel.INFO),
    DEFAULT_VALIDATION_FAILED      (HttpStatus.BAD_REQUEST, "요청 값이 올바르지 않습니다.", LogLevel.INFO),
    DEFAULT_UNAUTHENTICATED        (HttpStatus.UNAUTHORIZED, "로그인이 필요합니다.", LogLevel.WARN),
    DEFAULT_FORBIDDEN              (HttpStatus.FORBIDDEN, "권한이 없습니다.", LogLevel.WARN),
    DEFAULT_NOT_FOUND              (HttpStatus.NOT_FOUND, "요청한 리소스를 찾을 수 없습니다.", LogLevel.INFO),
    DEFAULT_METHOD_NOT_ALLOWED     (HttpStatus.METHOD_NOT_ALLOWED, "지원하지 않는 요청 방식입니다.", LogLevel.INFO),
    DEFAULT_CONFLICT               (HttpStatus.CONFLICT, "요청이 현재 상태와 충돌합니다.", LogLevel.INFO),
    DEFAULT_UNSUPPORTED_MEDIA_TYPE (HttpStatus.UNSUPPORTED_MEDIA_TYPE, "지원하지 않는 요청 본문 형식입니다.", LogLevel.INFO),
    DEFAULT_INTERNAL_ERROR         (HttpStatus.INTERNAL_SERVER_ERROR, "서버 내부 오류가 발생했습니다.", LogLevel.ERROR),
    DEFAULT_TEMPORARILY_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "지금은 요청을 처리할 수 없습니다. 잠시 후 다시 시도해 주세요.", LogLevel.ERROR),

    AUTH_PROVIDER_UNAVAILABLE      (HttpStatus.SERVICE_UNAVAILABLE, "소셜 로그인을 잠시 사용할 수 없습니다. 잠시 후 다시 시도해 주세요.", LogLevel.WARN),

    MEMBER_ALREADY_SIGNED_UP       (HttpStatus.CONFLICT, "이미 가입한 회원입니다.", LogLevel.INFO),
    MEMBER_NOT_SIGNED_UP           (HttpStatus.NOT_FOUND, "가입하지 않은 계정입니다.", LogLevel.INFO),

    FAMILY_HAS_OTHER_MEMBERS       (HttpStatus.CONFLICT, "다른 구성원이 있는 가족은 삭제할 수 없습니다.", LogLevel.INFO),
    FAMILY_BANNED                  (HttpStatus.FORBIDDEN, "이 가족에 참여할 수 없습니다. 가족장에게 확인해 주세요.", LogLevel.WARN),
    FAMILY_INVITE_ATTEMPT_LIMITED  (HttpStatus.TOO_MANY_REQUESTS, "초대 코드를 여러 번 틀렸습니다. 잠시 후 다시 시도해 주세요.", LogLevel.WARN),
    FAMILY_NEXT_LEADER_REQUIRED    (HttpStatus.CONFLICT, "다음 가족장을 골라야 탈퇴할 수 있습니다.", LogLevel.INFO),
    FAMILY_LIMIT_REACHED           (HttpStatus.CONFLICT, "한 사람이 속하는 가족은 5개까지입니다.", LogLevel.INFO),

    PET_NAME_DUPLICATED            (HttpStatus.CONFLICT, "같은 이름의 반려동물이 이미 있습니다.", LogLevel.INFO),
    PET_LIMIT_REACHED              (HttpStatus.CONFLICT, "한 가족의 반려동물은 6마리까지입니다.", LogLevel.INFO),
    PET_HAS_RECORDS                (HttpStatus.CONFLICT, "먹임이나 건너뛰기 기록이 있는 반려동물은 삭제할 수 없습니다.", LogLevel.INFO),

    MEDICINE_NAME_DUPLICATED       (HttpStatus.CONFLICT, "같은 이름의 약이 이미 있습니다.", LogLevel.INFO),
    MEDICINE_LIMIT_REACHED         (HttpStatus.CONFLICT, "한 가족의 약은 50개까지입니다.", LogLevel.INFO),
    MEDICINE_ALREADY_PRESCRIBED    (HttpStatus.CONFLICT, "처방한 적이 있는 약은 삭제하거나 이름과 단위를 바꿀 수 없습니다.", LogLevel.INFO),

    PRESCRIPTION_ALREADY_ACTIVE    (HttpStatus.CONFLICT, "이 반려동물에게 같은 약의 처방이 이미 있습니다.", LogLevel.INFO),
    PRESCRIPTION_HAS_RECORDS       (HttpStatus.CONFLICT, "먹임이나 건너뛰기 기록이 있는 처방은 삭제할 수 없습니다.", LogLevel.INFO),

    DOSE_RECORD_NOT_OPEN           (HttpStatus.CONFLICT, "아직 기록할 수 없는 복용입니다. 예정 시각 1시간 전부터 기록할 수 있습니다.", LogLevel.INFO),
    DOSE_RECORD_CLOSED             (HttpStatus.CONFLICT, "기록할 수 있는 시간이 지난 복용입니다.", LogLevel.INFO),
    DOSE_ALREADY_RECORDED          (HttpStatus.CONFLICT, "이미 기록한 복용입니다.", LogLevel.INFO),

    NUDGE_PRESCRIPTION_ENDED       (HttpStatus.CONFLICT, "종료한 처방의 복용에는 잔소리를 보낼 수 없습니다.", LogLevel.INFO),
    NUDGE_NOT_OPEN                 (HttpStatus.CONFLICT, "아직 잔소리를 보낼 수 없는 복용입니다. 예정 시각부터 보낼 수 있습니다.", LogLevel.INFO),
    NUDGE_CLOSED                   (HttpStatus.CONFLICT, "잔소리를 보낼 수 있는 시간이 지난 복용입니다.", LogLevel.INFO),
    NUDGE_RECEIVER_WAITING         (HttpStatus.TOO_MANY_REQUESTS, "잔소리를 받은 지 10분이 지나지 않은 구성원이 있습니다.", LogLevel.INFO),

    // @formatter:on
    ;

    private final HttpStatus status;
    private final String message;
    private final LogLevel logLevel;

}
