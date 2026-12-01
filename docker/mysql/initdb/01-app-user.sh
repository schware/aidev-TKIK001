#!/bin/bash
# 빈 볼륨으로 MySQL이 처음 시작될 때 한 번만 실행된다(공식 이미지의 docker-entrypoint-initdb.d).
# 애플리케이션 계정을 만들고 데이터 조작(DML) 권한만 준다. 스키마 변경은 Flyway 계정이 한다(Tech §2.5).
# 비밀번호는 환경 변수로 받고 log에 남기지 않는다.
set -euo pipefail

: "${MYSQL_APP_USER:?MYSQL_APP_USER가 필요합니다}"
: "${MYSQL_APP_PASSWORD:?MYSQL_APP_PASSWORD가 필요합니다}"
: "${MYSQL_DATABASE:?MYSQL_DATABASE가 필요합니다}"

echo "[initdb] creating application user '${MYSQL_APP_USER}' with DML privileges on '${MYSQL_DATABASE}'"

mysql --protocol=socket -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CREATE USER IF NOT EXISTS '${MYSQL_APP_USER}'@'%' IDENTIFIED BY '${MYSQL_APP_PASSWORD}';
GRANT SELECT, INSERT, UPDATE, DELETE ON \`${MYSQL_DATABASE}\`.* TO '${MYSQL_APP_USER}'@'%';
FLUSH PRIVILEGES;
SQL

echo "[initdb] application user ready"
