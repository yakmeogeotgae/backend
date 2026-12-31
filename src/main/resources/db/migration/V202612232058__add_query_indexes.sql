-- 1분마다 알림을 보낼 복용을 예정 시각으로 찾는다. 처방이 앞에 있는 인덱스로 찾으면 처방마다 한 번씩 읽는다.
CREATE INDEX ix_dose_scheduled_at ON dose (scheduled_at);

-- 푸시를 보낼 때마다 받는 회원의 로그인을 찾는다. 끝난 로그인의 행도 남아 있다.
CREATE INDEX ix_refresh_token_member_id ON refresh_token (member_id);

-- 가족에서 최근에 보낸 잔소리를 찾는다.
CREATE INDEX ix_nudge_family_id_sent_at ON nudge (family_id, sent_at);
