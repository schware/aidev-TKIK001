#!/bin/bash
# 서버에 Java를 설치하지 않고 컨테이너 안에서 Gradle Wrapper를 실행한다.
# 사용 예: src/backend/scripts/gradle.sh test                 # DB 없는 테스트만 통과 (DB 테스트는 실패)
#          src/backend/scripts/gradle.sh --with-docker test   # Testcontainers로 DB 테스트까지
#          src/backend/scripts/gradle.sh bootJar
# - 현재 사용자 uid/gid로 실행해 build/ 파일이 root 소유가 되지 않게 한다.
# - Gradle 캐시는 src/backend/.gradle-home/ 에 둔다(.gitignore).
# - --with-docker: Testcontainers가 MySQL 컨테이너를 띄우도록 Docker 소켓을 넘긴다(TKIK001-D015).
#   소켓을 받은 컨테이너는 서버 root와 같은 권한을 얻을 수 있으므로 테스트할 때만 쓴다.
set -euo pipefail

BACKEND_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
# JDK + git 이미지 (scripts/gradle-jdk.Dockerfile, TKIK001-D028). 없으면 처음 한 번 만든다.
JDK_IMAGE="${JDK_IMAGE:-tkik001/gradle-jdk:25-git}"
DOCKER_SOCKET=/var/run/docker.sock

if [[ "${JDK_IMAGE}" == tkik001/gradle-jdk:* ]] && ! docker image inspect "${JDK_IMAGE}" > /dev/null 2>&1; then
  echo "building ${JDK_IMAGE} (JDK + git)" >&2
  docker build -q -t "${JDK_IMAGE}" -f "${BACKEND_DIR}/scripts/gradle-jdk.Dockerfile" "${BACKEND_DIR}/scripts" >&2
fi

extra_args=()
if [[ "${1:-}" == "--with-docker" ]]; then
  shift
  # 소켓 그룹을 더해 root가 아닌 사용자로도 소켓을 쓸 수 있게 한다.
  # 호스트 네트워크를 써서 Testcontainers가 띄운 MySQL의 포트에 localhost로 닿게 한다.
  extra_args+=(
    -v "${DOCKER_SOCKET}:${DOCKER_SOCKET}"
    --group-add "$(stat -c %g "${DOCKER_SOCKET}")"
    --network host
    -e TESTCONTAINERS_HOST_OVERRIDE=localhost
  )
fi

exec docker run --rm \
  -u "$(id -u):$(id -g)" \
  -e HOME=/tmp \
  -e GRADLE_USER_HOME=/work/.gradle-home \
  "${extra_args[@]}" \
  -v "${BACKEND_DIR}:/work" \
  -w /work \
  "${JDK_IMAGE}" \
  ./gradlew --no-daemon "$@"
