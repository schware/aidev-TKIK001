# 테스트·빌드용 Gradle 실행 이미지. JDK + git (TKIK001-D028: Git commit 테스트에 git이 필요하다).
# scripts/gradle.sh가 이미지가 없으면 처음 한 번 만든다.
FROM eclipse-temurin:25-jdk
RUN apt-get update \
 && apt-get install -y --no-install-recommends git \
 && rm -rf /var/lib/apt/lists/*
