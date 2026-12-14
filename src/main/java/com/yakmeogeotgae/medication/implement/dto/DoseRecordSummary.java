package com.yakmeogeotgae.medication.implement.dto;

import com.yakmeogeotgae.medication.domain.DoseRecord;
import com.yakmeogeotgae.medication.domain.DoseRecordType;
import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.member.domain.ProfileIcon;
import java.time.LocalDateTime;
import lombok.AccessLevel;
import lombok.Builder;

/** 복용 목록과 기록의 응답, 중복 기록의 오류 응답에 같은 모양으로 나간다. */
@Builder(access = AccessLevel.PRIVATE)
public record DoseRecordSummary(
    DoseRecordType type,
    Recorder recorder,
    LocalDateTime recordedAt,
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
        Long memberId,
        String nickname,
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
