-- member: 탈퇴한 회원은 행만 남고 닉네임과 프로필 아이콘이 비어 있다(R-MEMBER-4).
ALTER TABLE member
    ALTER COLUMN nickname DROP NOT NULL,
    ALTER COLUMN profile_icon DROP NOT NULL;
