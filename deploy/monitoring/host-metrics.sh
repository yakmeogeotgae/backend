#!/bin/sh
# 맥미니: 이 서비스의 컨테이너와 맥미니의 메모리, CPU, 디스크를 재서 Prometheus의 텍스트 형식으로 파일에 적는다.
# Alloy가 이 파일을 읽는다(config.alloy). 컨테이너 안에서는 맥미니가 아니라 Docker 가상 머신의 값이 보여 맥미니에서 잰다.
# launchd(yakmeogeotgae-metrics.plist)가 1분마다 실행한다. 사용법은 ../README.md의 "로그와 지표 보기"에 있다.
# 저장소 폴더는 배포할 때 바뀌어, 이 파일을 ~/.local/bin/yak-metrics로 복사해 실행한다.
set -eu
# launchd의 PATH에는 OrbStack의 docker가 없다.
PATH="$HOME/.orbstack/bin:$PATH"

# 수집기의 HOST_METRICS_DIR과 같은 폴더다.
dir="$HOME/yakmeogeotgae/metrics"
file="$dir/host.prom"

say() {
  echo "$(date '+%Y-%m-%d %H:%M:%S') $1"
}

# docker stats의 "512.3MiB / 2GiB"를 바이트 둘로 바꾼다.
# shellcheck disable=SC2016 # $는 awk의 변수다.
awk_bytes='
function bytes(value,    number, unit) {
  number = value + 0
  unit = value
  sub(/^[0-9.]+/, "", unit)
  if (unit == "KiB") return number * 1024
  if (unit == "MiB") return number * 1024 ^ 2
  if (unit == "GiB") return number * 1024 ^ 3
  if (unit == "TiB") return number * 1024 ^ 4
  if (unit == "kB") return number * 1000
  if (unit == "MB") return number * 1000 ^ 2
  if (unit == "GB") return number * 1000 ^ 3
  if (unit == "TB") return number * 1000 ^ 4
  return number
}
'

# 운영과 개발 서버의 서버, nginx, DB, 터널만 고른다. 다른 서비스와 수집기의 컨테이너는 적지 않는다.
# 상한을 두지 않은 컨테이너의 상한은 Docker 가상 머신의 메모리다.
container_metrics() {
  stats=$(docker stats --no-stream --format '{{.Name}} {{.CPUPerc}} {{.MemUsage}}') || return 1
  printf '%s\n' "$stats" |
    awk "$awk_bytes"'
      match($1, /^yakmeogeotgae(-dev)?-(server|nginx|db|tunnel)-1$/) {
        env = ($1 ~ /^yakmeogeotgae-dev-/) ? "dev" : "prod"
        service = $1
        sub(/^yakmeogeotgae(-dev)?-/, "", service)
        sub(/-1$/, "", service)
        labels = "{env=\"" env "\",service=\"" service "\"}"
        cpu = $2
        sub(/%$/, "", cpu)
        # docker stats의 CPU는 코어 하나가 100%다.
        printf "yak_container_cpu_cores%s %.4f\n", labels, cpu / 100
        printf "yak_container_memory_bytes%s %.0f\n", labels, bytes($3)
        printf "yak_container_memory_limit_bytes%s %.0f\n", labels, bytes($5)
      }'
}

# 값을 읽지 못한 지표는 적지 않는다. 빈 값을 0으로 적으면 다 쓴 것이나 하나도 안 쓴 것으로 보인다.
host_metrics() {
  # 활성 상태 보기의 메모리 압력과 같은 값이다. 파일 캐시처럼 바로 비울 수 있는 메모리는 남은 것으로 센다.
  free_percent=$(memory_pressure -Q | sed -n 's/^System-wide memory free percentage: \([0-9]*\)%$/\1/p')
  if [ -n "$free_percent" ]; then
    echo "yak_host_memory_used_ratio $(echo "$free_percent" | awk '{printf "%.2f", 1 - $1 / 100}')"
  else
    say "맥미니의 메모리를 읽지 못했다" >&2
  fi
  echo "yak_host_memory_total_bytes $(sysctl -n hw.memsize)"

  # 첫 번째 값은 켠 뒤의 평균이라, 1초 동안 잰 두 번째 값을 쓴다.
  idle=$(top -l 2 -n 0 -s 1 | sed -n 's/^CPU usage: .* \([0-9.]*\)% idle.*/\1/p' | tail -n 1)
  if [ -n "$idle" ]; then
    echo "yak_host_cpu_used_ratio $(echo "$idle" | awk '{printf "%.4f", 1 - $1 / 100}')"
  else
    say "맥미니의 CPU를 읽지 못했다" >&2
  fi

  # 데이터가 있는 볼륨이다. /는 읽기 전용인 시스템 볼륨이다. 볼륨들이 공간을 함께 쓰여, 크기에서 남은 것을 빼면 모두가 쓴 양이다.
  df -k /System/Volumes/Data | awk 'NR == 2 {
    printf "yak_host_disk_size_bytes %.0f\n", $2 * 1024
    printf "yak_host_disk_available_bytes %.0f\n", $4 * 1024
  }'
}

mkdir -p "$dir"
tmp="$file.tmp"
host_metrics > "$tmp"
# Docker가 멈춰도 맥미니의 값은 적는다. 컨테이너의 값은 빠져 화면에서 사라진다.
if ! containers=$(container_metrics); then
  say "컨테이너의 지표를 읽지 못했다"
fi
[ -z "$containers" ] || printf '%s\n' "$containers" >> "$tmp"
# Alloy가 쓰다 만 파일을 읽지 않게 다 쓴 뒤에 이름을 바꾼다. Alloy는 .prom으로 끝나는 파일만 읽는다.
mv "$tmp" "$file"
