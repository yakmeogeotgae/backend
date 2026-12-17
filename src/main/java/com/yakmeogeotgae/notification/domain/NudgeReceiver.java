package com.yakmeogeotgae.notification.domain;

import static java.util.Objects.requireNonNull;

import com.yakmeogeotgae.shared.entity.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(uniqueConstraints = @UniqueConstraint(columnNames = {"nudge_id", "member_id"}))
public class NudgeReceiver extends BaseEntity {

    @Column(nullable = false)
    private Long nudgeId;

    @Column(nullable = false)
    private Long memberId;

    public static NudgeReceiver create(Long nudgeId, Long memberId) {
        NudgeReceiver nudgeReceiver = new NudgeReceiver();

        nudgeReceiver.nudgeId = requireNonNull(nudgeId, "nudgeId");
        nudgeReceiver.memberId = requireNonNull(memberId, "memberId");

        return nudgeReceiver;
    }

}
