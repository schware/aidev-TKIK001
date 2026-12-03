#!/bin/sh
# log 폴더 준비 (TKIK001-D034 결론 3·6). 처음 한 번, 소유자 계정에서 sudo로 실행한다. 다시 실행해도 된다.
#
#   sudo docker/logs/prepare.sh <데이터 폴더> <읽을 그룹 번호>
#   예(개발): sudo docker/logs/prepare.sh /srv/data/aidev-tkik001 "$(id -g)"
#   예(운영): sudo docker/logs/prepare.sh /srv/data/tkik001 "$(id -g)"
#
# 권한: 다른 사용자는 읽지 못하고(750), 그룹(소유자 계정)은 읽는다. 서비스 폴더는 그 서비스의 컨테이너 사용자가 쓴다.
#   backend  10001 (Spring Boot 이미지의 app)
#   frontend 1000  (node 이미지의 node)
#   nginx    root  (nginx 마스터 프로세스가 log 파일을 연다)
#   mysql    999   (mysql 이미지의 mysql. 오류 log는 시작 스크립트(root)가 쓴다)
# setgid(2xxx)라 새 파일의 그룹이 폴더 그룹을 따른다.
set -eu

if [ "$#" -ne 2 ]; then
  echo "usage: sudo $0 <data-dir> <reader-gid>" >&2
  exit 2
fi
DATA="$1"
GID="$2"
case "$GID" in ''|*[!0-9]*) echo "reader-gid must be a number" >&2; exit 2 ;; esac
[ -d "$DATA" ] || { echo "data dir not found: $DATA" >&2; exit 1; }

install -d -o root  -g "$GID" -m 0750 "$DATA/logs"
install -d -o 10001 -g "$GID" -m 2750 "$DATA/logs/backend"
install -d -o 1000  -g "$GID" -m 2750 "$DATA/logs/frontend"
install -d -o root  -g "$GID" -m 2750 "$DATA/logs/nginx"
install -d -o 999   -g "$GID" -m 2750 "$DATA/logs/mysql"
# 이미 있던 파일도 그룹이 읽게 맞춘다
find "$DATA/logs" -mindepth 2 -type f -exec chgrp "$GID" {} + -exec chmod g+r,o-rwx {} +
ls -ld "$DATA/logs" "$DATA"/logs/*
