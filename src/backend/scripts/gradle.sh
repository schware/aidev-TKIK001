#!/bin/bash
# 서버에 Java를 설치하지 않고 컨테이너 안에서 Gradle Wrapper를 실행한다.
# 사용 예: src/backend/scripts/gradle.sh test
#          src/backend/scripts/gradle.sh bootJar
# - 현재 사용자 uid/gid로 실행해 build/ 파일이 root 소유가 되지 않게 한다.
# - Gradle 캐시는 src/backend/.gradle-home/ 에 둔다(.gitignore).
set -euo pipefail

BACKEND_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
JDK_IMAGE="${JDK_IMAGE:-eclipse-temurin:25-jdk}"

exec docker run --rm \
  -u "$(id -u):$(id -g)" \
  -e HOME=/tmp \
  -e GRADLE_USER_HOME=/work/.gradle-home \
  -v "${BACKEND_DIR}:/work" \
  -w /work \
  "${JDK_IMAGE}" \
  ./gradlew --no-daemon "$@"
