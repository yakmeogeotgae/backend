package com.yakmeogeotgae.notification.infrastructure;

import com.yakmeogeotgae.member.domain.Member;
import com.yakmeogeotgae.notification.domain.Nudge;

/** 잔소리와 받은 회원 한 명을 쿼리 한 번으로 읽은 한 줄. */
public interface NudgeWithReceiver {

    Nudge getNudge();

    Member getReceiver();

}
