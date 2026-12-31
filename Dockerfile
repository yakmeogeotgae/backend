# 서버 이미지를 만드는 파일.
# 이미지를 만들기 전에 ./gradlew bootJar로 jar를 만든다.
FROM bellsoft/liberica-openjre-debian:25
# 베이스 이미지가 새로 나오기 전에도 Debian이 고친 패키지를 받는다. 빌드 캐시를 쓰면 다시 받지 않는다.
# 이미지만 새로 만든 날: 2026-12-28. 보안 수정을 받으려고 이미지만 새로 만들 때 이 날짜를 바꾼다(deploy/runbook/checkup.md).
RUN apt-get update && apt-get -y upgrade && rm -rf /var/lib/apt/lists/*
WORKDIR /app
COPY build/libs/*.jar app.jar
USER 10001:10001
EXPOSE 8080
# 힙의 최대는 컨테이너 메모리 상한의 75%다. exec 형식이라 종료 신호가 Java에 전달된다.
# 힙이 모자라면 서버가 끝나고 Docker가 다시 띄운다. 끝나지 않으면 일부 스레드만 죽은 채로 요청을 받는다.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
