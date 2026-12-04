-- family_member: 내보낸 구성원의 차단과 내보내짐 안내를 더한다. 이 앞에는 내보내는 기능이 없어 있는 행은 모두 FALSE다.
ALTER TABLE family_member
    ADD COLUMN banned                 BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN removal_notice_pending BOOLEAN NOT NULL DEFAULT FALSE;
