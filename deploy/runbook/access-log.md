# 운영자의 접속 기록

운영과 개발 서버의 DB의 관리자 계정(`postgres`)이 접속하고 실행한 명령과 맥미니의 SSH 접속을 Loki에 400일 보관한다. 이유는 ADR-0029에 있다. 기록에는 회원의 정보와 IP가 있어, 티켓과 대화에 옮기지 않는다.

이 파일의 `yak`는 운영, `yakdev`는 개발 서버, `yakmon`은 수집기다([README](../README.md)의 "셸을 열 때마다").

## 기록 보기
[monitoring.md](monitoring.md)의 "노트북에서 접속하기"로 Grafana를 열고 기간을 고른 뒤 조회한다.

| 찾을 것 | 조회 |
|---|---|
| 운영 DB에서 실행한 명령. 매시간의 백업은 뺀다 | `{env="prod", service="db"} != "pg_dump"` |
| 회원 하나를 다룬 명령 | `{env="prod", service="db"} \|~ "\\b<회원 id>\\b"` |
| 개발 서버의 DB에서 실행한 명령 | `{env="dev", service="db"}` |
| 맥미니에 접속한 IP | `{service="ssh"}` |

기대 결과: DB의 기록은 아래처럼 `계정@DB [local] 프로그램`과 명령이 나온다. 줄 안의 시각은 UTC라 한국 시각보다 9시간 앞이고, Grafana가 줄 앞에 붙인 시각은 브라우저의 시각이다. SSH의 기록은 접속한 시각과 IP다.
```
2027-01-01 03:00:00.000 UTC [100] postgres@yakmeogeotgae [local] psql LOG:  statement: select * from member where id = 7
```

접속한 곳은 명령의 시각보다 앞에 있는 SSH 기록의 IP다. SSH의 기록은 접속할 때 한 번만 남아, 오래 열어 둔 접속이면 몇 시간 앞에 있다. 조건이 없는 조회는 회원 모두를 본 것으로 읽는다.

DB의 기록만 있고 SSH의 기록이 없으면 아래 가운데 하나다.
- 맥미니를 직접 썼다.
- 명령 없이 포트만 여는 접속(`ssh -N`)이다. 파일만 주고받는 접속(`sftp`)도 남지 않는다.
- 맥미니의 다른 계정으로 접속해 서버 전용 사용자로 바꿨다. SSH의 기록은 서버 전용 사용자의 것만 남는다.
- SSH의 기록이 멈췄다.

DB의 볼륨을 다른 컨테이너에 붙여 읽은 것과 256KB가 넘는 명령은 DB의 기록에도 남지 않는다.

## 매달 점검하기
운영의 DB와 맥미니의 기록만 점검한다. 개발 서버의 DB에는 운영의 회원이 없다.

Grafana의 Explore에서 Options의 Type을 Instant로 바꾸고 1과 2를 조회한다. 기록을 켠 지 31일이 지나지 않았으면 켠 때부터의 수가 나온다.

1. 맥미니에 접속한 수를 IP마다 센다.
   ```
   sum by (ip) (count_over_time({service="ssh"} | pattern "<_> <ip>" [31d]))
   ```
   기대 결과: 모두 아는 IP이고, 지금 Grafana를 보려고 접속한 IP가 있다. 없으면 SSH의 기록이 멈춘 것이라 "기록 켜기"의 1을 다시 한다.
2. DB에 접속한 수를 프로그램마다 센다.
   ```
   sum by (program) (count_over_time({env="prod", service="db"} |= "LOG:  connection authorized:" | regexp `application_name=(?P<program>\S+)` [31d]))
   ```
   맥미니에서 매시간과 배포할 때의 백업이 돈 수를 센다. 기록을 켠 지 31일이 지나지 않았으면 `from=`의 뒤를 켠 시각으로 바꾼다. 예: `from="2027-01-10 14:30:00"`
   ```bash
   cat ~/Library/Logs/yakmeogeotgae-{backup,deploy}.log 2> /dev/null | awk -v from="$(date -v-31d '+%Y-%m-%d %H:%M:%S')" '$0 >= from && /백업했다|백업하지 못했다/' | wc -l
   ```
   기대 결과: 프로그램은 `psql`과 `pg_dump`이고, 백업을 되살린 달에는 `pg_restore`도 있다. `pg_dump`의 수가 백업이 돈 수와 같다. 손으로 한 백업의 수만큼은 많아도 된다. 그보다 많으면 누가 DB를 통째로 받은 것이다. 적으면 DB를 읽기 전에 실패한 백업이 있거나 기록이 빠진 것이라, [monitoring.md](monitoring.md)의 "로그가 들어오지 않을 때"를 한다.
3. 명령의 기록이 켜져 있는지 본다.
   ```bash
   yak exec -T db psql -U postgres -Atc 'show log_statement' < /dev/null
   ```
   기대 결과: `all`이 나온다. 다르면 "기록 켜기"의 3에 있는 `ALTER ROLE`로 다시 켠다.
4. Type을 Range로 되돌리고 기간을 31일로 골라, 기록을 끈 명령을 찾는다.
   ```
   {env="prod", service="db"} |~ "(?i)log_statement|reset all"
   ```
   기대 결과: "기록 켜기"와 3에서 실행한 것 말고는 없다. 접속할 때 끄면 여기에 나오지 않는다. "기록 보기"의 첫 조회에서 `connection authorized`만 있고 명령이 없는 `psql`은 끄고 접속한 것으로 읽는다.

모르는 IP나 프로그램, 하지 않은 명령이 있으면 아래를 한다.

## 모르는 접속을 찾았을 때
1. 그때 접속한 사람과 기기를 확인한다. 설명되면 여기서 끝낸다.
2. 맥미니의 시스템 설정에서 원격 로그인을 끈다. `~/.ssh/authorized_keys`에서 모르는 키를 지우고 서버 전용 사용자의 비밀번호를 바꾼다. 이미 열린 접속도 끊는다. 맥미니 앞에서 한다.
   ```bash
   pkill -u $(id -u) sshd-session
   pgrep -lu $(id -u) sshd-session
   ```
   기대 결과: 둘째 명령의 출력이 없다.
3. 그 접속의 앞뒤 하루의 기록을 내려받아 맥미니 밖으로 옮긴다. 뚫린 계정은 맥미니의 기록을 지울 수 있다. 원격 로그인을 꺼서 노트북으로는 열지 못하므로, 맥미니의 브라우저에서 `http://localhost:8082`를 연다. Options의 Line limit을 5000으로 바꾸고 아래를 하나씩 조회한 뒤, Query inspector의 Data에서 Download logs를 누른다.
   ```
   {env="prod", service="db"} != "pg_dump"
   {env="prod", service="db"} |= "connection authorized"
   {service="ssh"}
   ```
   줄의 수가 5000이면 잘린 것이라 기간을 나눠 다시 받는다. 둘째에 매시 5분이나 배포한 때가 아닌 `pg_dump`가 있으면 그 시각의 `{env="prod", service="db"}`도 받는다.
4. [secrets.md](secrets.md)의 "유출된 때"에서 맥미니의 계정이 뚫린 경우를 따른다.
5. 3의 기록에서 그 접속이 본 회원을 찾는다. 조건이 없는 조회나 `pg_dump`가 있으면 회원 모두다.
6. 회원의 정보가 나갔거나 나갔을 수 있으면, 안 때부터 72시간 안에 회원에게 알리고 신고한다. 대상과 방법은 [개인정보 보호법](https://www.law.go.kr/법령/개인정보보호법) 제34조와 시행령 제39조, 제40조를 본다.
7. 원격 로그인을 다시 켠다.

## 기록 켜기
이미 있는 운영에 한 번 한다. 개발 서버의 DB는 아래의 "개발 서버의 DB의 기록 켜기"로 한다. 새 맥미니에서는 1과 2를 수집기보다 먼저 하고, 3은 DB를 처음 만들 때 켜져 있어 하지 않는다. `ssh-rc.sh`가 바뀌었을 때는 1만 한다.

1. SSH의 기록을 켠다. 먼저 다른 것이 쓰는 파일이 없는지 본다.
   ```bash
   cat ~/.ssh/rc
   ```
   기대 결과: 처음이면 `No such file or directory`가 나온다. 이 저장소의 것이 아닌 내용이 나오면 멈춘다.
   ```bash
   mkdir -p -m 700 ~/.ssh ~/yakmeogeotgae/access-log
   git -C ~/yakmeogeotgae/repo fetch -q origin main &&
     git -C ~/yakmeogeotgae/repo show origin/main:deploy/access-log/ssh-rc.sh > ~/.ssh/rc.new &&
     mv ~/.ssh/rc.new ~/.ssh/rc
   ```
   지금의 SSH를 끊지 않고, 노트북의 새 터미널에서 확인한다.
   ```bash
   ssh <맥미니> 'echo ok'
   printf 'hello' | ssh <맥미니> 'cat'
   ssh <맥미니> 'tail -3 ~/yakmeogeotgae/access-log/ssh.log; stat -f %Lp ~/yakmeogeotgae/access-log/ssh.log'
   ```
   기대 결과: `ok`와 `hello`만 나온다. 셋째 명령에는 방금의 시각과 노트북의 IP가 있는 세 줄과 `644`가 나온다. 접속되지 않으면 끊지 않은 SSH에서 `rm ~/.ssh/rc`를 한다.
2. 기록의 폴더를 환경 변수 파일에 적는다. 적기 전에는 `yakmon`의 명령이 모두 실패한다.
   ```bash
   echo "ACCESS_LOG_DIR=$HOME/yakmeogeotgae/access-log" >> ~/yakmeogeotgae/env
   ```
3. DB의 기록을 켠다. 기록의 설정이 든 버전을 운영에 배포하면 배포가 DB를 그 설정으로 다시 만든다. 배포한 뒤에 한다.
   ```bash
   docker inspect yakmeogeotgae-db-1 --format '{{.Config.Cmd}}'
   ```
   기대 결과: `log_connections=authorization`이 있다. 없으면 아직 배포하지 않은 것이다([prod-deploy.md](prod-deploy.md)의 "기록 보기").
   ```bash
   yak exec -T db psql -U postgres -c "ALTER ROLE postgres SET log_statement = 'all'" < /dev/null
   ```
   확인:
   ```bash
   yak exec -T db psql -U postgres -Atc 'show log_statement' < /dev/null
   yak exec -T db psql -w -U yakmeogeotgae_app -d yakmeogeotgae -c 'select 1' < /dev/null
   ```
   기대 결과: `all`이 나오고, 앱 계정은 `no pg_hba.conf entry`로 거절된다.
4. [monitoring.md](monitoring.md)의 "설정을 바꿨을 때"로 수집기를 다시 만든다.
5. "기록 보기"의 조회로 3에서 실행한 `show log_statement`와 1에서 접속한 IP가 있는지 본다. 다음 매시 10분에 `{env="prod", service="db"} |= "application_name=pg_dump"`가 한 줄 나오고, 백업이 성공했는지 본다([backup.md](backup.md)의 "기록 보기").

## 개발 서버의 DB의 기록 켜기
이미 있는 개발 서버의 DB에 한 번 한다. "DB 비우기"([dev-server.md](dev-server.md))로 새로 만든 DB에는 켜져 있어 1과 2를 하지 않는다.

1. 접속의 기록이 켜져 있는지 본다.
   ```bash
   docker inspect yakmeogeotgae-dev-db-1 --format '{{.Config.Cmd}}'
   ```
   기대 결과: `log_connections=authorization`이 있다. 없으면 아직 배포하지 않은 것이다([dev-server.md](dev-server.md)의 "기록 보기").
2. 명령의 기록을 켠다.
   ```bash
   yakdev exec -T db psql -U postgres -c "ALTER ROLE postgres SET log_statement = 'all'" < /dev/null
   ```
3. [monitoring.md](monitoring.md)의 "설정을 바꿨을 때"로 수집기를 다시 만든다. 개발 서버의 DB의 기록을 모으는 설정이 든 버전을 운영에 배포한 뒤에 한다.
4. 확인:
   ```bash
   yakdev exec -T db psql -U postgres -Atc 'show log_statement' < /dev/null
   ```
   기대 결과: `all`이 나온다. 1분 뒤에 Grafana의 `{env="dev", service="db"}`에 이 명령이 있고, `{env="prod", service="db"}`에는 이 시각의 것이 없다.
