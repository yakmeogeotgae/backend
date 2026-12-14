-- dose_record.reason: 건너뛰기의 사유. 200자 이하. 선택.
ALTER TABLE dose_record ADD COLUMN reason VARCHAR(200);
