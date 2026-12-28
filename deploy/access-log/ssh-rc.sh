# 맥미니: SSH로 접속할 때마다 시각과 접속한 IP를 한 줄 적는다. Alloy가 읽어 Loki에 보관한다(../monitoring/config.alloy).
# ~/.ssh/rc로 복사하면 sshd가 셸이나 명령을 실행하기 전에 sh로 실행한다. 설치하는 순서는 ../runbook/access-log.md에 있다.
# 표준 출력에 쓰지 않는다. 쓰면 접속한 쪽이 받는 명령의 출력에 섞인다. 적지 못해도 접속은 된다.
{
  umask 022 # Alloy는 권한을 뺀 root라 주인만 읽는 파일을 읽지 못한다.
  echo "$(date '+%Y-%m-%dT%H:%M:%S%z') ${SSH_CONNECTION%% *}" >> "$HOME/yakmeogeotgae/access-log/ssh.log"
} > /dev/null 2>&1
exit 0
