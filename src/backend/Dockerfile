# archive-api 이미지. 빌드도 컨테이너 안에서 한다(서버에 Java 없음).
# - 실행은 root가 아닌 사용자로 한다(TKIK001-D009 위험 완화, D010).

FROM eclipse-temurin:25-jdk AS build
WORKDIR /work
# Wrapper와 빌드 설정을 먼저 복사해 의존성 다운로드를 캐시한다.
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
RUN ./gradlew --no-daemon dependencies > /dev/null
COPY src ./src
RUN ./gradlew --no-daemon bootJar -x test

FROM eclipse-temurin:25-jre
# 문서 변경 이력을 git 명령으로 commit한다(TKIK001-D027, D028).
RUN apt-get update \
 && apt-get install -y --no-install-recommends git \
 && rm -rf /var/lib/apt/lists/*
RUN groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app
WORKDIR /app
COPY --from=build /work/build/libs/archive-api-*.jar /app/archive-api.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/archive-api.jar"]
