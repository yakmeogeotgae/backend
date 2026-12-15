package com.yakmeogeotgae.medication.dto.result;

import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;

/** 복용 목록과 기록의 응답, 중복 기록의 오류 응답에 같은 모양으로 나간다. */
@Builder(access = AccessLevel.PRIVATE)
public record DoseRecordSummary(
    @Schema(description = "기록의 종류. 먹임은 GIVEN, 건너뛰기는 SKIPPED다", example = "GIVEN")
    DoseRecordType type,

    @Schema(description = "누른 사람")
    Recorder recorder,

    @Schema(description = "누른 시각", example = "2026-12-14T07:55:00")
    LocalDateTime recordedAt,

    @Schema(description = "건너뛴 사유. 건너뛰기에 사유를 적었을 때만 있다", example = "병원에서 저녁 약은 먹이지 말라고 함")
    String reason
) {

    public static DoseRecordSummary of(DoseRecord doseRecord, Member recorder) {
        return DoseRecordSummary.builder()
            .type(doseRecord.getType())
            .recorder(Recorder.from(recorder))
            .recordedAt(doseRecord.getRecordedAt())
            .reason(doseRecord.getReason())
            .build();
    }

    /** 누른 사람이 탈퇴했으면 닉네임과 프로필 아이콘이 남아 있지 않아 이름을 정해 보여 준다. */
    @Builder(access = AccessLevel.PRIVATE)
    public record Recorder(
        @Schema(description = "누른 사람의 회원 id. 탈퇴한 회원이면 없다", example = "5")
        Long memberId,

        @Schema(description = "누른 사람의 지금 닉네임. 탈퇴한 회원이면 `탈퇴한 회원`이다", example = "아빠")
        String nickname,

        @Schema(description = "누른 사람의 지금 프로필 아이콘. 탈퇴한 회원이면 없다", example = "ICON_1")
        ProfileIcon profileIcon
    ) {

        private static final String WITHDRAWN_NICKNAME = "탈퇴한 회원";

        public static Recorder from(Member member) {
            if (member.isDeleted()) {
                return Recorder.builder()
                    .nickname(WITHDRAWN_NICKNAME)
                    .build();
            }

            return Recorder.builder()
                .memberId(member.getId())
                .nickname(member.getNickname().value())
                .profileIcon(member.getProfileIcon())
                .build();
        }

    }

}
