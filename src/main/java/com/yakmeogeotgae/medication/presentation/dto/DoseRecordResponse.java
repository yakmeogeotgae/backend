package com.yakmeogeotgae.medication.presentation.dto;

import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.medication.implement.dto.DoseRecordSummary;
import com.yakmeogeotgae.medication.implement.dto.DoseRecordSummary.Recorder;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;

@Builder(access = AccessLevel.PRIVATE)
public record DoseRecordResponse(
    @Schema(description = "기록의 종류. 먹임은 GIVEN, 건너뛰기는 SKIPPED다", example = "GIVEN")
    DoseRecordType type,

    @Schema(description = "누른 사람")
    RecorderResponse recorder,

    @Schema(description = "누른 시각", example = "2026-12-14T07:55:00")
    LocalDateTime recordedAt,

    @Schema(description = "건너뛴 사유. 건너뛰기에 사유를 적었을 때만 있다", example = "병원에서 저녁 약은 먹이지 말라고 함")
    String reason
) {

    public static DoseRecordResponse from(DoseRecordSummary record) {
        return DoseRecordResponse.builder()
            .type(record.type())
            .recorder(RecorderResponse.from(record.recorder()))
            .recordedAt(record.recordedAt())
            .reason(record.reason())
            .build();
    }

    @Builder(access = AccessLevel.PRIVATE)
    public record RecorderResponse(
        @Schema(description = "누른 사람의 회원 id. 탈퇴한 회원이면 없다", example = "5")
        Long memberId,

        @Schema(description = "누른 사람의 지금 닉네임. 탈퇴한 회원이면 `탈퇴한 회원`이다", example = "아빠")
        String nickname,

        @Schema(description = "누른 사람의 지금 프로필 아이콘. 탈퇴한 회원이면 없다", example = "ICON_1")
        ProfileIcon profileIcon
    ) {

        public static RecorderResponse from(Recorder recorder) {
            return RecorderResponse.builder()
                .memberId(recorder.memberId())
                .nickname(recorder.nickname())
                .profileIcon(recorder.profileIcon())
                .build();
        }

    }

}
