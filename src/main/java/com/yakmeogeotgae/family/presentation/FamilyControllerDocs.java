package com.yakmeogeotgae.family.presentation;

import com.yakmeogeotgae.family.presentation.dto.FamilyCreateRequest;
import com.yakmeogeotgae.family.presentation.dto.FamilyMemberResponse;
import com.yakmeogeotgae.family.presentation.dto.FamilyResponse;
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

}
