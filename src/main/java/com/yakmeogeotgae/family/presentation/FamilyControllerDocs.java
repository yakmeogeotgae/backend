package com.yakmeogeotgae.family.presentation;

import com.yakmeogeotgae.family.presentation.dto.BannedMemberResponse;
import com.yakmeogeotgae.family.presentation.dto.FamilyCreateRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyJoinRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyMemberResponse;
import com.yakmeogeotgae.family.presentation.dto.FamilyRenameRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyResponse;
import com.yakmeogeotgae.family.presentation.dto.InviteCodeCheckRequest;
import com.yakmeogeotgae.family.presentation.dto.InviteCodeResponse;
import com.yakmeogeotgae.family.presentation.dto.InvitedFamilyResponse;
import com.yakmeogeotgae.family.presentation.dto.RemovalNoticeResponse;
import com.yakmeogeotgae.shared.response.ApiResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;

@Tag(name = "Family", description = "가족")
public abstract class FamilyControllerDocs {

    @Operation(summary = "가족 만들기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 가족을 만든다. 만든 회원이 구성원이자 가족장이 된다.
        가족 이름은 앞뒤 공백을 지우고 연속한 띄어쓰기를 한 칸으로 줄여 저장한다. 다른 가족과 이름이 같아도 된다.

        - 이름이 없거나 `null`이거나 규칙에 맞지 않으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있고, 가족은 생기지 않는다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<FamilyResponse> createFamily(Long memberId, FamilyCreateRequest request);

    @Operation(summary = "내 가족 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 속한 가족을 돌려준다. 가족마다 그 회원이 가족장인지 알려 준다.
        속한 가족이 없으면 빈 목록이다. 목록의 순서는 보장하지 않는다.

        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<FamilyResponse>> findFamilies(Long memberId);

    @Operation(summary = "가족 이름 변경", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 이름을 바꾼다. 가족장만 한다.
        가족 이름은 앞뒤 공백을 지우고 연속한 띄어쓰기를 한 칸으로 줄여 저장한다.

        - 이름이 없거나 `null`이거나 규칙에 맞지 않으면 DEFAULT_VALIDATION_FAILED(400)다. 오류 항목마다 field와 reason이 있고, 이름은 바뀌지 않는다.
        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<FamilyResponse> renameFamily(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        FamilyRenameRequest request
    );

    @Operation(summary = "가족 삭제", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)을 삭제한다. 가족장만 한다.
        다른 구성원이 없는 가족만 삭제한다. 삭제하면 그 가족의 초대 코드는 쓸 수 없다. 응답의 `data`는 `null`이다.

        - 다른 구성원이 있으면 FAMILY_HAS_OTHER_MEMBERS(409)이고, 가족과 초대 코드는 그대로다. 구성원 목록에 보이지 않는 탈퇴한 회원의 구성원 기록이 남아 있어도 같다.
        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> deleteFamily(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId
    );

    @Operation(summary = "구성원 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 가족의 구성원일 때 그 가족의 구성원을 돌려준다.
        구성원마다 회원 id, 닉네임, 프로필 아이콘, 가족장인지를 알려 준다. 탈퇴한 회원은 목록에 없다. 목록의 순서는 보장하지 않는다.

        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<FamilyMemberResponse>> findMembers(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId
    );

    @Operation(summary = "구성원 내보내기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)에서 구성원(`memberId`)을 내보낸다. 가족장만 한다.
        내보낸 회원은 차단되어 다시 참여하지 못하고, 그 회원에게 내보내짐 안내가 남는다.

        - 가족장이 자신을 내보내면 DEFAULT_CONFLICT(409)다.
        - `memberId`가 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> removeMember(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "내보낼 회원 id", example = "2") Long targetMemberId
    );

    @Operation(summary = "내보낸 사람 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)에서 차단된 회원을 본다. 가족장만 한다.
        회원마다 회원 id, 닉네임, 프로필 아이콘을 알려 준다. 탈퇴한 회원은 목록에 없다. 차단된 회원이 없으면 빈 목록이다. 목록의 순서는 보장하지 않는다.

        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<BannedMemberResponse>> findBannedMembers(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId
    );

    @Operation(summary = "차단 해제", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)에서 회원(`memberId`)의 차단을 푼다. 가족장만 한다.
        차단이 풀린 회원은 구성원이 아니고, 초대 코드로 다시 참여한다.

        - `memberId`가 그 가족에서 차단된 회원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> unbanMember(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        @Parameter(description = "차단을 풀 회원 id", example = "2") Long targetMemberId
    );

    @Operation(summary = "내보내짐 안내 목록", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 확인하지 않은 내보내짐 안내를 본다. 앱은 열 때 부른다.
        안내마다 내보낸 가족의 id와 이름을 알려 준다. 확인하지 않은 안내는 차단이 풀리거나 가족이 삭제돼도 남는다. 안내가 없으면 빈 목록이다. 목록의 순서는 보장하지 않는다.

        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<List<RemovalNoticeResponse>> findRemovalNotices(Long memberId);

    @Operation(summary = "내보내짐 안내 확인", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 내보내짐 안내를 확인해 없앤다. 차단은 남는다.

        - 요청한 회원에게 그 가족의 안내가 없으면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> confirmRemovalNotice(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId
    );

    @Operation(summary = "초대 코드 만들기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 초대 코드를 만든다. 가족장만 한다.
        코드는 영문 대문자와 숫자로 된 6자리이고, 만든 시각의 24시간 뒤(`expiresAt`)부터 쓸 수 없다.
        초대 코드가 이미 있는 가족에서는 다시 발급이다. 이전 코드는 쓸 수 없다.

        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<InviteCodeResponse> issueInviteCode(Long memberId, Long familyId);

    @Operation(summary = "초대 코드 보기", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 경로의 가족(`familyId`)의 쓸 수 있는 초대 코드를 본다. 가족장만 한다.
        쓸 수 있는 코드는 많아야 하나다. 초대 코드를 만든 적이 없거나 만료됐으면 `data`가 `null`이다.

        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<InviteCodeResponse> findInviteCode(Long memberId, Long familyId);

    @Operation(summary = "초대 코드의 가족 확인", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 입력한 초대 코드의 가족을 확인한다.
        가족 id와 이름, 그 회원이 이미 구성원인지(`joined`)를 알려 준다. 확인한 것만으로는 참여하지 않는다.
        코드는 대문자와 소문자를 구분하지 않는다.
        최근 10분 안에 코드를 5번 틀린 회원은 10분 동안 입력이 막힌다. 틀린 횟수는 가족 참여와 합쳐 센다.

        - 다섯 번째로 틀렸거나 이미 막혀 있으면 FAMILY_INVITE_ATTEMPT_LIMITED(429)다. `error.data.blockedUntil`이 다시 입력할 수 있는 시각이다.
        - 어느 가족의 코드도 아니거나, 만료됐거나, 다시 발급하기 전의 코드거나, 삭제된 가족의 코드면 DEFAULT_NOT_FOUND(404)다.
        - 요청한 회원이 코드의 가족에서 차단됐으면 FAMILY_BANNED(403)다.
        - `code`가 없거나 `null`이면 DEFAULT_VALIDATION_FAILED(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<InvitedFamilyResponse> findInvitedFamily(Long memberId, InviteCodeCheckRequest request);

    @Operation(summary = "가족 참여", description = """
        요청 헤더의 액세스 토큰(`Authorization: Bearer 토큰`)으로 알아본 회원이 초대 코드로 경로의 가족(`familyId`)에 참여한다.
        코드는 대문자와 소문자를 구분하지 않는다. 이미 구성원이면 같은 응답이고 구성원은 늘지 않는다.
        최근 10분 안에 코드를 5번 틀린 회원은 10분 동안 입력이 막힌다. 틀린 횟수는 초대 코드의 가족 확인과 합쳐 센다.

        - 다섯 번째로 틀렸거나 이미 막혀 있으면 FAMILY_INVITE_ATTEMPT_LIMITED(429)다. `error.data.blockedUntil`이 다시 입력할 수 있는 시각이다.
        - `code`가 그 가족의 쓸 수 있는 코드가 아니면 DEFAULT_NOT_FOUND(404)다. 만료됐거나 다시 발급하기 전의 코드, 다른 가족의 코드가 그렇다.
        - 가족이 없거나 삭제됐으면 DEFAULT_NOT_FOUND(404)다.
        - 요청한 회원이 그 가족에서 차단됐으면 FAMILY_BANNED(403)다.
        - `code`가 없거나 `null`이면 DEFAULT_VALIDATION_FAILED(400)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<FamilyResponse> joinFamily(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId,
        FamilyJoinRequest request
    );

}
