package com.yakmeogeotgae.family.presentation;

import com.yakmeogeotgae.family.dto.request.FamilyCreateRequest;
import com.yakmeogeotgae.family.dto.request.FamilyRenameRequest;
import com.yakmeogeotgae.family.dto.response.FamilyResponse;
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
        - 요청한 회원이 이미 가족 5개에 속해 있으면 FAMILY_LIMIT_REACHED(409)이고, 가족은 생기지 않는다. 만든 가족과 참여한 가족을 함께 센다.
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
        다른 구성원이 없는 가족만 삭제한다. 삭제하면 그 가족의 반려동물, 약, 처방, 복용 기록, 잔소리, 초대 코드를 모두 지우고, 되돌리지 못한다.
        내보내진 회원이 확인하지 않은 내보내짐 안내는 남는다. 응답의 `data`는 `null`이다.

        - 다른 구성원이 있으면 FAMILY_HAS_OTHER_MEMBERS(409)이고, 가족과 초대 코드는 그대로다. 구성원 목록에 보이지 않는 탈퇴한 회원의 구성원 기록이 남아 있어도 같다.
        - 가족장이 아닌 구성원이면 DEFAULT_FORBIDDEN(403)이다.
        - 가족이 없거나 삭제됐거나 요청한 회원이 그 가족의 구성원이 아니면 DEFAULT_NOT_FOUND(404)다.
        - 토큰이 없거나 `Bearer 토큰` 형식이 아니거나 서명이 다르거나 만료됐거나 액세스 토큰이 아니면 DEFAULT_UNAUTHENTICATED(401)다.
        """)
    public abstract ApiResponse<Void> deleteFamily(
        Long memberId,
        @Parameter(description = "가족 id", example = "1") Long familyId
    );

}
