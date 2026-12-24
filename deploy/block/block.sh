#!/bin/sh
# 맥미니: 운영과 개발 서버의 접속 로그에서 악성으로 보이는 IP를 찾아 Cloudflare의 차단 목록에 넣고, Discord의 배포·개발 채널로 알린다.
# launchd(yakmeogeotgae-block.plist)가 1분마다 실행한다. 사용법은 ../runbook/block.md에 있다.
# 저장소 폴더는 배포할 때 바뀌어, 이 파일을 ~/.local/bin/yak-block으로 복사해 실행한다.
set -eu
# launchd의 PATH에는 OrbStack의 docker가 없다.
PATH="$HOME/.orbstack/bin:$PATH"

base="$HOME/yakmeogeotgae/block"
api=https://api.cloudflare.com/client/v4
# 개발 서버의 배포(../dev/deploy.sh)와 같은 채널이라 웹훅도 같이 쓴다.
webhook_file="$HOME/yakmeogeotgae/dev/deploy/discord_webhook"
# 알린 IP 가운데 아직 접속 로그에서 걸리는 것
notified_file="$base/notified"

# 두 번의 실행에 걸친 요청도 세고 실패한 차단을 다시 하도록, 1분마다 3분을 본다.
log_period=3m

# 기간으로 지우지 않는 기록이라 IP를 적지 않는다.
say() {
  echo "$(date '+%Y-%m-%d %H:%M:%S') $1"
}

# IPv6는 한 기기가 앞의 64비트 안에서 주소를 바꾼다. 그 묶음(/64)을 IP 하나로 본다.
# shellcheck disable=SC2016 # $는 jq의 변수다.
jq_ip='
def ip_key:
  if contains(":") | not then .
  else
    (split("/")[0] | split("::") | map(split(":") | map(select(. != "")))) as $parts
    | (if ($parts | length) == 2
       then $parts[0] + [range(8 - ($parts[0] + $parts[1] | length)) | "0"] + $parts[1]
       else $parts[0] end)
    | .[:4] | map(ascii_downcase | sub("^0+(?=.)"; "")) | join(":") + "::/64"
  end;
'

# 접속 로그를 받아 조건에 걸린 IP와 이유를 한 줄에 하나씩 낸다. $server는 이유에 적을 서버의 이름이다.
# shellcheck disable=SC2016
jq_find="$jq_ip"'
def is_private: test("^(10|127)\\.|^192\\.168\\.|^169\\.254\\.|^172\\.(1[6-9]|2[0-9]|3[01])\\.|^(::1$|f[cd]|fe80:)");
# nginx가 여는 경로(../nginx/default.conf, ../dev/nginx/api-docs.conf)와 맞춘다. 빠진 경로를 부른 사람은 차단된다.
def is_known_path:
  startswith("/api/") or . == "/actuator/health"
  or . == "/" or . == "/favicon.ico" or . == "/robots.txt"
  or startswith("/apple-touch-icon") or startswith("/.well-known/")
  or ($server == "개발" and (startswith("/swagger-ui/") or startswith("/v3/api-docs")));
# 어느 $seconds초 동안이든 요청이 $count번 이상인지. 입력은 요청의 시각이다.
def has_burst($count; $seconds):
  sort as $times
  | any(range($times | length - $count + 1); $times[. + $count - 1] - $times[.] < $seconds);

[inputs | fromjson? | select(type == "object" and has("ip")) | select(.ip | is_private | not)
 | {ip: (.ip | ip_key), path, status, time: (.time | sub("\\+00:00$"; "Z") | fromdateiso8601)}]
| group_by(.ip)[]
| [
    # 요청한 쪽이 정하는 값이라, Cloudflare가 메모를 거절할 문자를 바꾸고 길이를 줄인다.
    (first(.[].path | select(. != "" and (is_known_path | not))) // empty
     | "없는 경로 " + (.[:100] | gsub("[^A-Za-z0-9._/-]"; "?"))),
    (if map(.time) | has_burst(101; 10) then "10초에 100번 넘게 요청" else empty end),
    (if map(select(.status == 429).time) | has_burst(30; 60) then "1분에 429 30번" else empty end)
  ] as $reasons
| select($reasons | length > 0)
| {ip: .[0].ip, reason: "\($server) \($reasons | join(", "))"}
'

find_bad_ips() {
  for target in 운영:yakmeogeotgae-nginx-1 개발:yakmeogeotgae-dev-nginx-1; do
    # 로그 드라이버의 오류와 nginx의 오류 로그가 stderr로 함께 나온다.
    if ! logs=$(docker logs --since "$log_period" "${target#*:}" 2> /dev/null); then
      say "접속 로그를 읽지 못했다: ${target#*:}" >&2
      continue
    fi
    printf '%s\n' "$logs" | jq -nRc --arg server "${target%%:*}" "$jq_find" ||
      say "접속 로그에서 IP를 찾지 못했다: ${target#*:}" >&2
  done
}

# 1.1.1.1은 요청한 쪽의 공인 IP를 ip= 줄로 알려 준다.
public_ip() {
  curl -sf -g -m 5 "$1" "$2" 2> /dev/null | sed -n 's/^ip=//p'
}

# 맥미니의 공인 IPv6를 뺀, 차단하지 않을 IP를 한 줄에 하나씩 낸다. 다 알아내지 못하면 실패한다.
allowed_ips() {
  listed=$(sed -e 's/#.*//' -e 's/[[:space:]]//g' -e '/^$/d' "$base/allow") || return 1
  # 잘못 적은 줄을 넘기면 그 IP를 쓰는 사람이 차단된다.
  if printf '%s' "$listed" | grep -Evq '^([0-9]+\.){3}[0-9]+$|^[0-9a-fA-F]*:[0-9a-fA-F:]*(/64)?$'; then
    say "예외 파일에 IP가 아닌 줄이 있다" >&2
    return 1
  fi
  echo "$listed"
  ipv4=$(public_ip -4 https://1.1.1.1/cdn-cgi/trace)
  [ -n "$ipv4" ] || return 1
  echo "$ipv4"
}

# 인터넷에서 쓰는 IPv6 주소는 2나 3으로 시작한다. IPv6가 없는 인터넷에서는 이 주소를 받지 못한다.
has_ipv6() {
  ifconfig | grep -q 'inet6 [23]'
}

# 키를 인자로 넘기면 프로세스 목록에 보인다.
cloudflare() {
  printf 'header = "Authorization: Bearer %s"\n' "$token" |
    curl -s -m 15 -K - -H 'Content-Type: application/json' "$@"
}

# 응답의 오류 설명에는 IP가 적히는 경우가 있어 번호만 낸다.
error_codes() {
  printf '%s' "$1" | jq -r '[.errors[]?.code] | join(", ")' 2> /dev/null || :
}

# Cloudflare는 넣기를 받아 두고 나중에 처리한다. 목록이 가득 찬 것 같은 실패는 처리한 뒤에 안다.
wait_until_added() {
  for _ in 1 2 3 4 5 6 7 8 9 10; do
    sleep 1
    response=$(cloudflare "$api/accounts/$ACCOUNT_ID/rules/lists/bulk_operations/$1") || continue
    case "$(printf '%s' "$response" | jq -r '.result.status // empty' 2> /dev/null)" in
      completed) return 0 ;;
      failed) return 1 ;;
    esac
  done
  return 1
}

block() {
  token=$(cat "$base/cloudflare_token")
  # shellcheck source=/dev/null
  . "$base/env"
  response=$(cloudflare -d "$1" "$api/accounts/$ACCOUNT_ID/rules/lists/$LIST_ID/items") || {
    say "차단하지 못했다: Cloudflare에 요청하지 못했다"
    return 1
  }
  operation=$(printf '%s' "$response" | jq -r '.result.operation_id // empty' 2> /dev/null) || operation=
  if [ -z "$operation" ]; then
    say "차단하지 못했다: Cloudflare의 오류 $(error_codes "$response")"
    return 1
  fi
  if ! wait_until_added "$operation"; then
    say "차단했는지 확인하지 못했다: Cloudflare의 작업 $operation"
    return 1
  fi
}

notify() {
  webhook=$(cat "$webhook_file" 2> /dev/null) || webhook=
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

# 같은 이유는 한 줄로 묶는다. Discord는 2,000자까지 받아, 이유의 길이와 줄의 수를 줄인다. IP는 넣지 않는다.
# shellcheck disable=SC2016
jq_message='
(map(.reason[:150]) | group_by(.) | sort_by(-length) | map("- `\(.[0])` (\(length)개)")) as $lines
| ["🛡️ IP \(length)개를 자동으로 차단했습니다"] + $lines[:10]
  + (if ($lines | length) > 10 then ["- 그 밖의 이유 \($lines | length - 10)줄"] else [] end)
| join("\n")
'

# 접속 로그에서 더 걸리지 않는 IP를 지워, IP를 기간 없이 남기지 않는다.
forget_notified() {
  [ -s "$notified_file" ] || return 0
  (umask 077 && grep -Fx "$(printf '%s' "$found" | jq -r .ip)" "$notified_file" > "$notified_file.partial") || :
  mv -f "$notified_file.partial" "$notified_file"
}

# 차단한 IP는 접속 로그에 3분 동안 남아 다시 걸린다. 앞에서 알린 IP는 빼고 알린다.
# 알리지 못하면 적지 않아, 다음 실행이 다시 알린다.
notify_blocked() {
  notified=$(cat "$notified_file" 2> /dev/null) || notified=
  # shellcheck disable=SC2016
  new=$(printf '%s' "$1" | jq -c --arg notified "$notified" 'map(select(.ip | IN($notified | split("\n")[]) | not))')
  [ "$new" != '[]' ] || return 0
  notify "$(printf '%s' "$new" | jq -r "$jq_message")" || return 0
  (umask 077 && printf '%s' "$new" | jq -r '.[].ip' >> "$notified_file")
}

found=$(find_bad_ips)
forget_notified
[ -n "$found" ] || exit 0

if ! allowed=$(allowed_ips); then
  say "차단하지 않았다: 예외 IP를 알아내지 못했다"
  exit 1
fi

# 맥미니의 공인 IPv6를 모르면, 같은 인터넷의 기기를 차단하지 않도록 이번에는 IPv6를 차단하지 않는다.
own_ipv6=$(public_ip -6 'https://[2606:4700:4700::1111]/cdn-cgi/trace')
skip_ipv6=false
if [ -z "$own_ipv6" ] && has_ipv6; then
  skip_ipv6=true
  if printf '%s' "$found" | grep -q '"ip":"[^"]*:'; then
    say "IPv6를 차단하지 않았다: 맥미니의 공인 IPv6를 알아내지 못했다"
  fi
fi

# 운영과 개발 서버에서 모두 걸린 IP는 이유를 합쳐 한 번만 넣는다.
# shellcheck disable=SC2016
bad=$(printf '%s\n' "$found" | jq -sc --arg allowed "$allowed
$own_ipv6" --argjson skip_ipv6 "$skip_ipv6" "$jq_ip"'
  ($allowed | split("\n") | map(select(. != "") | ip_key)) as $allowed
  | group_by(.ip) | map({ip: .[0].ip, reason: map(.reason) | join(" / ")})
  | map(select(.ip | IN($allowed[]) or ($skip_ipv6 and contains(":")) | not))')
[ "$bad" != '[]' ] || exit 0

# shellcheck disable=SC2016
items=$(printf '%s' "$bad" | jq -c --arg now "$(date '+%Y-%m-%d %H:%M:%S')" 'map({ip, comment: "\($now) \(.reason)"})')
block "$items"
say "차단했다: $(printf '%s' "$bad" | jq length)개"
notify_blocked "$bad"
