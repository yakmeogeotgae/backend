# Plan: 서버 이미지의 보안 수정 반영

- 상태: 승인
- spec: `docs/spec/322-image-security-updates.md`

| # | 작업 | 검증할 내용 |
|---|---|---|
| 1 | `deploy/runbook/checkup.md`의 "취약점과 버전"에 5를 더한다 | AC-1, AC-2, AC-3, AC-4, AC-6 |
| 2 | `Dockerfile`의 `RUN` 위에 날짜의 주석을 더한다 | AC-5 |
| 3 | 병합한 뒤 개발 서버의 이미지를 확인한다 | AC-5 |

## 구조
자바 코드, 워크플로, 배포 스크립트는 바꾸지 않는다.

### Dockerfile
```dockerfile
# 이미지만 새로 만든 날: <PR을 만드는 날>. 보안 수정을 받으려고 이미지만 새로 만들 때 이 날짜를 바꾼다(deploy/runbook/checkup.md).
```
- `cd-dev.yml`은 `Dockerfile`이 바뀌면 이미지를 만든다. `docker build --no-cache --pull`이라 주석만 바뀌어도 패키지를 새로 받는다.
- 커밋이 새로 생겨야 한다. 이미지의 태그가 커밋의 SHA라, 같은 커밋으로 다시 만들면 맥미니가 새 이미지로 보지 않는다. `main`으로 보낼 PR에도 새 커밋이 필요하다.

### 점검 명령
맥미니에서 실행한다. 떠 있는 컨테이너에 들어가지 않고 같은 이미지로 임시 컨테이너를 띄운다.
```bash
for server in server dev-server; do
  image=$(docker inspect yakmeogeotgae-$server-1 --format '{{.Config.Image}}')
  echo "$image"
  docker run --rm -u 0 --entrypoint sh "$image" -c 'java -version 2>&1 | sed -n 2p; apt-get update -qq -o APT::Update::Error-Mode=any && echo "빠진 수정: $(apt-get -s upgrade | grep -c "^Inst")"'
done
curl -s 'https://hub.docker.com/v2/repositories/bellsoft/liberica-openjre-debian/tags?name=25.&page_size=100' | jq -r '.results[].name | select(test("^25[0-9.]*-[0-9]+$"))' | sort -V | tail -1
```
- `APT::Update::Error-Mode=any`가 없으면 저장소에 접속하지 못해도 성공으로 끝나 0으로 보인다.
- `apt-get upgrade`가 올리는 것만 센다. `Dockerfile`도 같은 명령을 쓰므로, 새로 만들면 0이 된다.
- Java는 `25.0.5.1+5`, Liberica의 태그는 `25.0.5.1-5`의 모양이다. 런북에 이 짝을 적는다.

## 확인하는 방법
- AC-1부터 AC-4까지는 노트북에서 런북의 명령으로 확인한다. 빠진 수정이 있는 이미지는 `bellsoft/liberica-openjre-debian:25`, 없는 이미지는 마지막 서버 이미지를 쓴다. 접속하지 못하는 상태는 `docker run`에 `--network none`을 더해 만든다. 서로 기다리지 않아 동시에 실행한다.
- 런북의 명령을 그대로 맥미니에서도 한 번 실행한다. 읽기만 한다.
- AC-5는 이 PR이 `Dockerfile`을 바꾸므로 이 PR을 병합한 뒤에 확인한다. 승인 ②에서 "병합 뒤 확인"으로 알린다.
