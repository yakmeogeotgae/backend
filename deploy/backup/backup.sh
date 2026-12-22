#!/bin/bash
# 맥미니: 운영 DB를 공개 키로 암호화해 Cloudflare R2에 올린다. 푸는 키는 맥미니에 없다.
# launchd(yakmeogeotgae-backup.plist)가 1시간마다 실행한다. 사용법은 ../README.md의 "백업과 복구"에 있다.
# 저장소 폴더는 배포할 때 바뀌어, 이 파일을 ~/.local/bin/yak-backup으로 복사해 실행한다.
set -euo pipefail
umask 077
# launchd의 PATH에는 OrbStack의 docker와 Homebrew의 age가 없다.
PATH="$HOME/.orbstack/bin:/opt/homebrew/bin:$PATH"
export TZ=Asia/Seoul

base="$HOME/yakmeogeotgae/backup"
file="$base/uploading.dump.age"

say() {
  echo "$(date '+%Y-%m-%d %H:%M:%S') $1"
}

fail() {
  say "백업하지 못했다: $1"
  exit 1
}

# 손으로 한 백업과 launchd의 백업이 겹치면 같은 임시 파일을 쓴다. 잠금을 쥐고 이 파일을 다시 실행한다.
if [ -z "${YAK_BACKUP_LOCKED:-}" ]; then
  [ -d "$base" ] || fail "$base 폴더가 없다"
  code=0
  YAK_BACKUP_LOCKED=1 lockf -k -s -t 0 "$base/lock" /bin/bash "$0" || code=$?
  [ "$code" -ne 75 ] || say "백업하지 못했다: 다른 백업이 돌고 있다"
  exit "$code"
fi

# 전원이 끊겨 남은 임시 파일은 다음 실행이 덮어쓰고 지운다.
trap 'rm -f "$file"' EXIT

# macOS의 bash는 없는 파일을 .으로 읽으면 바로 끝나고 종료 값이 0이다. 먼저 확인한다.
[ -r "$base/env" ] || fail "env 파일을 읽지 못했다"
# shellcheck source=/dev/null
. "$base/env"
key=$(cat "$base/r2_key") || fail "r2_key 파일을 읽지 못했다"

name="$(date '+%Y-%m-%dT%H%M').dump.age"

# 암호화하지 않은 백업은 파이프로만 넘겨 디스크에 쓰지 않는다.
# 테이블의 잠금은 60초, 올리기는 240초까지만 기다린다. Docker가 응답하지 않으면 끝나지 않는다.
docker exec yakmeogeotgae-db-1 pg_dump -U postgres -Fc --lock-wait-timeout=60s yakmeogeotgae |
  age -r "$PUBLIC_KEY" > "$file" ||
  fail "DB를 읽거나 암호화하지 못했다 (pg_dump와 age의 종료 값 ${PIPESTATUS[*]})"

# 서명에 파일의 해시를 넣어, 도중에 깨진 파일은 R2가 거절한다. 키를 인자로 넘기면 프로세스 목록에 보인다.
hash=$(shasum -a 256 "$file" | cut -d ' ' -f 1) || fail "암호화한 파일의 해시를 구하지 못했다"
code=0
status=$(printf 'user = "%s"\n' "$key" |
  curl -sS --connect-timeout 10 -m 240 -K - --aws-sigv4 aws:amz:auto:s3 -H "x-amz-content-sha256: $hash" \
    -T "$file" -o /dev/null -w '%{http_code}' "https://$ACCOUNT_ID.r2.cloudflarestorage.com/$BUCKET/$name") || code=$?
[ "$code" -eq 0 ] && [ "$status" = 200 ] || fail "R2에 올리지 못했다 (curl의 종료 값 $code, HTTP $status)"

say "백업했다: $name $(stat -f %z "$file")바이트"

# 성공한 시각을 지표로 적는다. 장애 알림이 이 값으로 백업이 도는지 본다(../monitoring/grafana/alerting/rules.yaml).
# 지표 스크립트(../monitoring/host-metrics.sh)가 쓰는 폴더이고 Alloy가 .prom으로 끝나는 파일만 읽는다. 다 쓴 뒤에 이름을 바꾼다.
# 적지 못해도 백업은 성공이다. 2시간 뒤에 "백업이 멈춤"의 알림이 온다.
metrics="$HOME/yakmeogeotgae/metrics"
{
  echo "yak_backup_last_success_timestamp_seconds $(date +%s)" > "$metrics/backup.prom.tmp" &&
    chmod 644 "$metrics/backup.prom.tmp" &&
    mv "$metrics/backup.prom.tmp" "$metrics/backup.prom"
} 2> /dev/null || say "성공한 시각을 적지 못했다: $metrics"
