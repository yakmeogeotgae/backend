#!/bin/bash
# DB 계정을 만드는 스크립트. PostgreSQL 컨테이너가 DB를 빈 볼륨으로 처음 만들 때 한 번 실행한다.
# 서버가 쓰는 계정 둘(마이그레이션용, 데이터를 읽고 쓰는 앱용)을 만든다.
# 실패하면 계정이 없는 DB가 남는다. 처음 만드는 중이면 볼륨을 지우고 다시 만든다.
set -euo pipefail

# psql 안의 cat은 실패해도 멈추지 않아 비밀번호가 없는 계정이 생긴다. 먼저 확인한다.
for name in db_migration_password db_app_password; do
    if [ ! -s "/run/secrets/$name" ]; then
        echo "accounts.sh: /run/secrets/$name 파일이 없거나 비어 있다" >&2
        exit 1
    fi
done

# 비밀번호는 psql 안에서 파일을 읽는다. 명령의 인자로 넘기면 프로세스 목록에 보인다.
psql -v ON_ERROR_STOP=1 -U "$POSTGRES_USER" -d "$POSTGRES_DB" <<'SQL'
\set migrator_password `cat /run/secrets/db_migration_password`
\set app_password `cat /run/secrets/db_app_password`

CREATE ROLE yakmeogeotgae_migrator LOGIN PASSWORD :'migrator_password';
CREATE ROLE yakmeogeotgae_app LOGIN PASSWORD :'app_password';

-- 마이그레이션 계정은 DB의 주인이라 테이블을 만들고 바꾼다.
ALTER DATABASE yakmeogeotgae OWNER TO yakmeogeotgae_migrator;
REVOKE ALL ON DATABASE yakmeogeotgae FROM PUBLIC;

-- 앱 계정은 접속해서 데이터만 다룬다.
GRANT CONNECT ON DATABASE yakmeogeotgae TO yakmeogeotgae_app;
GRANT USAGE ON SCHEMA public TO yakmeogeotgae_app;
ALTER DEFAULT PRIVILEGES FOR ROLE yakmeogeotgae_migrator IN SCHEMA public
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO yakmeogeotgae_app;

-- 관리자 계정이 실행한 명령을 다음 접속부터 모두 로그에 남긴다. 위의 비밀번호가 남지 않게 맨 끝에 둔다.
ALTER ROLE postgres SET log_statement = 'all';
SQL
