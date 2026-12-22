#!/bin/sh
# 맥미니: 개발 서버를 커밋 SHA의 버전으로 바꾸고, 뜨지 않으면 이전 버전으로 되돌린다.
# launchd(yakmeogeotgae-dev-deploy.plist)가 5분마다 --auto로 실행한다. 사용법은 ../runbook/dev-server.md의 "개발 서버의 배포"에 있다.
# 배포할 때마다 저장소 폴더가 바뀌어, 이 파일을 ~/.local/bin/yakdev-deploy로 복사해 실행한다.
set -eu
# 600으로 체크아웃한 설정 파일은 nginx와 DB 컨테이너의 사용자가 읽지 못한다.
umask 022
# launchd의 PATH에는 OrbStack의 docker가 없다.
PATH="$HOME/.orbstack/bin:$PATH"
# 배포하는 도중에 SSH가 끊기거나 Ctrl-C를 눌러도 헬스 체크와 되돌리기까지 마친다.
trap '' HUP INT

base="$HOME/yakmeogeotgae/dev"
repo="$base/repo"
env_file="$base/env"
state="$base/deploy"
log_file="$HOME/Library/Logs/yakmeogeotgae-dev-deploy.log"
image=ghcr.io/yakmeogeotgae/server
server_container=yakmeogeotgae-dev-server-1
builds_url='https://api.github.com/repos/yakmeogeotgae/backend/actions/workflows/cd-dev.yml/runs?branch=develop&event=push&status=success&per_page=1'
health_url=http://127.0.0.1:8081/actuator/health
health_timeout=90
keep_images=3

# 기록과 화면에 함께 남긴다. 디스크가 가득 차 남기지 못해도 되돌리기를 멈추지 않는다.
say() {
  line="$(date '+%Y-%m-%d %H:%M:%S') $1"
  echo "$line" || :
  (exec >&3 && echo "$line") 2> /dev/null || :
}

usage() {
  echo "사용법: yakdev-deploy <40자의 커밋 SHA> | --auto | --pin | --unpin" >&2
  exit 1
}

notify() {
  webhook=$(cat "$state/discord_webhook" 2> /dev/null) || webhook=
  if [ -z "$webhook" ]; then
    say "Discord에 알리지 못했다: 웹훅 주소가 없다"
    return 1
  fi
  body=$(jq -n --arg content "$1" '{content: $content, allowed_mentions: {parse: []}}')
  # 주소를 인자로 넘기면 프로세스 목록에, curl의 오류를 남기면 기록에 보인다.
  code=0
  status=$(printf 'url = "%s"\n' "$webhook" |
    curl -sf -m 10 -K - -H 'Content-Type: application/json' -d "$body" -o /dev/null -w '%{http_code}' 2> /dev/null) || code=$?
  if [ "$code" -ne 0 ]; then
    say "Discord에 알리지 못했다: curl exit $code, HTTP $status"
    return 1
  fi
}

latest_build_sha() {
  runs=$(curl -sSf -m 10 "$builds_url") || return 1
  # macOS의 sh에서 echo는 JSON 안의 \n을 실제 줄바꿈으로 바꾼다.
  printf '%s\n' "$runs" | jq -er '.workflow_runs[0].head_sha'
}

# 0시 0분 10초에 서버가 떠 있지 않으면 서버가 켜질 때까지 그날 복용이 없다. 밤 11시 50분부터 0시 10분 전까지다.
is_near_midnight() {
  hhmm=$(TZ=Asia/Seoul date +%H%M)
  [ "$hhmm" -ge 2350 ] || [ "$hhmm" -lt 10 ]
}

is_sha() {
  case "$1" in *[!0-9a-f]*) return 1 ;; esac
  [ ${#1} -eq 40 ]
}

# 서버 컨테이너가 없으면 빈 값
running_image() {
  id=$(docker ps -aq --filter "name=^/$server_container\$") || return 1
  [ -n "$id" ] || return 0
  docker inspect "$id" --format '{{.Config.Image}}'
}

# 되풀이해서 다시 시작하는 서버(restarting)는 사람이 멈춘 것이 아니다.
is_server_on() {
  case "$(docker inspect "$server_container" --format '{{.State.Status}}' 2> /dev/null)" in
    running | restarting) return 0 ;;
    *) return 1 ;;
  esac
}

mark_failed() {
  is_failed "$1" || echo "$1" >> "$state/failed"
}

is_failed() {
  grep -qx "$1" "$state/failed" 2> /dev/null
}

clear_failed() {
  is_failed "$1" || return 0
  grep -vx "$1" "$state/failed" > "$state/failed.partial" || :
  mv -f "$state/failed.partial" "$state/failed"
}

compose() {
  docker compose --env-file "$env_file" -f "$repo/deploy/dev/compose.yaml" "$@"
}

# 이 값을 고치지 않으면 사람이 비밀 값을 바꾸며 서버를 다시 만들 때 옛 버전이 뜬다.
set_server_image() {
  (umask 077 && sed "s|^SERVER_IMAGE=.*|SERVER_IMAGE=$1|" "$env_file" > "$env_file.partial") &&
    mv -f "$env_file.partial" "$env_file"
}

# git이 파일을 새로 만들면 떠 있는 컨테이너는 옛 파일을 계속 읽는다. 바뀐 설정을 읽는 컨테이너를 고른다.
services_to_recreate() {
  changed=$(git -C "$repo" diff --name-only "$1" "$2") || return 1
  if echo "$changed" | grep -Eq '^deploy/(dev/)?nginx/'; then echo nginx; fi
  if echo "$changed" | grep -Eq '^deploy/(dev/)?db/'; then echo db; fi
}

# $1은 서버 이미지, $2는 다시 만들 컨테이너다. 셸의 SERVER_IMAGE는 환경 변수 파일의 값보다 먼저 쓰인다.
start() {
  if [ -n "$2" ]; then
    # shellcheck disable=SC2086 # 이름마다 인자 하나로 나눈다.
    SERVER_IMAGE="$1" compose up -d --no-deps --force-recreate $2 || return 1
  fi
  SERVER_IMAGE="$1" compose up -d
}

is_healthy() {
  deadline=$(($(date +%s) + health_timeout))
  while :; do
    if curl -s -m 3 "$health_url" 2> /dev/null | grep -q '"status":"UP"'; then
      return 0
    fi
    [ "$(date +%s)" -lt "$deadline" ] || return 1
    sleep 2
  done
}

# 맥미니에 저장된 GHCR 로그인은 다른 서비스의 것이라 임시 설정 폴더로 받는다.
# 임시 설정에는 OrbStack의 context가 없어 Docker의 주소를 함께 넘긴다.
pull_without_login() {
  host=$(docker context inspect --format '{{.Endpoints.docker.Host}}') || return 1
  config=$(mktemp -d) || return 1
  # 설정이 비어 있으면 docker가 키체인에서 로그인을 찾는다.
  echo '{"auths":{"ghcr.io":{}}}' > "$config/config.json"
  code=0
  docker --config "$config" -H "$host" pull -q "$1" || code=$?
  rm -rf "$config"
  return "$code"
}

pull() {
  if ! docker image inspect "$image:$1" > /dev/null 2>&1; then
    say "이미지를 받는다: $1"
    if ! pull_without_login "$image:$1"; then
      say "이미지를 받지 못했다: $1"
      # 알린 뒤에만 적는다. 알리지 못했으면 다음 확인이 다시 알린다.
      if ! grep -qx "$1" "$state/pull-failed" 2> /dev/null &&
        notify "⚠️ 개발 서버에 배포하지 못했습니다. 이미지를 받지 못했습니다: $1. 개발 서버는 지금 버전으로 돌고 있습니다."; then
        echo "$1" > "$state/pull-failed"
      fi
      return 1
    fi
  fi
  rm -f "$state/pull-failed"
}

roll_back() {
  say "뜨지 않았다: $sha. 되돌린다: $before_image"
  # 컨테이너를 되돌리면 뜨지 않은 컨테이너의 로그가 사라진다.
  # shellcheck disable=SC2086 # 이름마다 인자 하나로 나눈다.
  compose logs --tail 50 server $recreate || :
  mark_failed "$sha" || say "되돌린 SHA를 적지 못했다: $sha"
  # 폴더나 파일을 되돌리지 못해도 서버는 되살린다.
  git -C "$repo" checkout -q --detach "$before_commit" || say "저장소 폴더를 되돌리지 못했다: $before_commit"
  set_server_image "$before_image" || say "SERVER_IMAGE를 되돌리지 못했다: $before_image"
  if start "$before_image" "$recreate" && is_healthy; then
    say "되돌렸다: $before_image"
    notify "⚠️ 개발 서버의 배포에 실패해 되돌렸습니다. 실패한 버전: $sha, 지금 버전: ${before_image##*:}" || :
  else
    say "되돌린 버전도 뜨지 않는다: $before_image"
    notify "🚨 개발 서버가 멈춰 있습니다. 실패한 버전: $sha, 되돌린 버전: ${before_image##*:}" || :
  fi
}

# 떠 있는 이미지를 지우면 다음 배포가 실패할 때 되돌리지 못한다.
remove_old_images() {
  docker images "$image" --format '{{.CreatedAt}} {{.Tag}}' | sort -r | tail -n +$((keep_images + 1)) |
    while read -r created; do
      tag=${created##* }
      case "$tag" in "$1" | '<none>') continue ;; esac
      docker rmi "$image:$tag" || say "이미지를 지우지 못했다: $tag"
    done
}

deploy() {
  sha=$1
  if ! is_sha "$sha"; then
    say "거절: 40자의 커밋 SHA가 아니다"
    return 1
  fi
  if ! git -C "$repo" fetch -q origin develop; then
    say "거절: 저장소에서 develop을 가져오지 못했다"
    return 1
  fi
  if ! git -C "$repo" merge-base --is-ancestor "$sha" origin/develop 2> /dev/null; then
    say "거절: develop에 없는 커밋이다: $sha"
    return 1
  fi
  pull "$sha" || return 1
  # 이미지를 받는 동안 밤 11시 50분이 지나는 경우가 있다.
  if [ "$mode" = auto ] && is_near_midnight; then
    say "0시 앞뒤라 배포를 미룬다: $sha"
    return 0
  fi

  before_commit=$(git -C "$repo" rev-parse HEAD)
  before_image=$(running_image)
  # 서버 컨테이너가 없으면 환경 변수 파일에 적힌 이미지로 되돌린다.
  [ -n "$before_image" ] || before_image=$(sed -n 's/^SERVER_IMAGE=//p' "$env_file")
  recreate=$(services_to_recreate "$before_commit" "$sha")
  say "배포한다: $before_image -> $sha"
  if git -C "$repo" checkout -q --detach "$sha" && set_server_image "$image:$sha" &&
    start "$image:$sha" "$recreate" && is_healthy; then
    say "배포했다: $sha"
    clear_failed "$sha" || say "되돌린 SHA의 기록을 지우지 못했다: $sha"
    notify "✅ 개발 서버에 배포했습니다: $sha $(git -C "$repo" log -1 --format=%s "$sha")" || :
    remove_old_images "$sha"
  else
    roll_back
    return 1
  fi
}

# 할 일이 없으면 기록을 남기지 않는다.
auto() {
  if [ -e "$state/pinned" ] || is_near_midnight || ! is_server_on; then
    return 0
  fi
  now=$(running_image)
  now=${now##*:}
  if ! latest=$(latest_build_sha); then
    say "GitHub에 마지막 빌드를 묻지 못했다"
    return 1
  fi
  if [ "$latest" = "$now" ] || is_failed "$latest"; then
    return 0
  fi
  # 성공한 빌드를 GitHub에서 다시 실행하면 도는 동안 그 앞의 빌드가 마지막 성공이 된다.
  if git -C "$repo" merge-base --is-ancestor "$latest" "$now" 2> /dev/null; then
    return 0
  fi
  deploy "$latest"
}

[ $# -eq 1 ] || usage
case "$1" in
  --auto) mode=auto ;;
  --pin | --unpin) mode=pin ;;
  -*) usage ;;
  *) mode=manual ;;
esac

mkdir -p "$state" "$HOME/Library/Logs"
chmod 700 "$state"

case "$1" in
  --pin)
    touch "$state/pinned"
    # 이미 시작한 배포가 있으면 끝날 때까지 기다린다.
    lockf -k "$state/lock" true
    echo "고정했다. 자동 배포가 쉰다"
    exit 0
    ;;
  --unpin)
    rm -f "$state/pinned"
    echo "고정을 풀었다. 5분 안에 자동 배포가 다시 확인한다"
    exit 0
    ;;
esac

if [ -z "${YAKDEV_DEPLOY_LOCKED:-}" ]; then
  # docker compose는 막아 둔 Ctrl-C도 받아서 컨테이너를 바꾸다가 멈춘다. 닿지 않게 다른 프로세스 그룹에서 돌린다.
  set -m
  YAKDEV_DEPLOY_LOCKED=1 lockf -k -s -t 0 "$state/lock" /bin/sh "$0" "$1" < /dev/null &
  code=0
  wait $! || code=$?
  if [ "$code" -eq 75 ]; then
    echo "다른 배포나 확인이 돌고 있다. 끝난 뒤에 다시 실행한다" >&2
  fi
  exit "$code"
fi

exec 3>&1 >> "$log_file" 2>&1
if [ "$mode" = auto ]; then auto; else deploy "$1"; fi
