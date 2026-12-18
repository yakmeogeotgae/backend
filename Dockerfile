# 서버 이미지를 만드는 파일.
# 이미지를 만들기 전에 ./gradlew bootJar로 jar를 만든다.
FROM bellsoft/liberica-openjre-debian:25
WORKDIR /app
COPY build/libs/*.jar app.jar
USER 10001:10001
EXPOSE 8080
# 힙의 최대는 컨테이너 메모리 상한의 75%다. exec 형식이라 종료 신호가 Java에 전달된다.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
