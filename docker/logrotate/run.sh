#!/bin/sh
# log 정리 (TKIK001-D034). 한 시간마다:
#   1. logrotate: 날짜(UTC)가 바뀌었으면 access.log → access-YYYY-MM-DD.log (어제 날짜). copytruncate라 앱에 신호를 보내지 않는다.
#   2. 보관 일수가 지난 날짜 파일을 지운다.
#   3. 서비스 폴더가 크기 상한을 넘으면 오래된 날짜 파일부터 지운다(지금 쓰는 파일은 지우지 않는다).
# 값: LOG_RETENTION_DAYS(기본 10), LOG_MAX_SIZE_MB(기본 1024), LOG_CHECK_INTERVAL_SECONDS(기본 3600)
set -eu

DAYS="${LOG_RETENTION_DAYS:-10}"
MAX_MB="${LOG_MAX_SIZE_MB:-1024}"
INTERVAL="${LOG_CHECK_INTERVAL_SECONDS:-3600}"
for v in "$DAYS" "$MAX_MB" "$INTERVAL"; do
  case "$v" in
    ''|*[!0-9]*|0) echo "[logrotate] ERROR settings must be positive integers days=$DAYS maxMb=$MAX_MB interval=$INTERVAL"; exit 1 ;;
  esac
done

LOGS=/logs
SERVICES="backend frontend nginx mysql"
DATED='*-[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9].log'
CONF=/tmp/logrotate.conf

# 지금 쓰는 파일만 적는다(*.log로 쓰면 날짜 파일까지 다시 나눈다). backend는 logback이 한다.
cat > "$CONF" <<CONF
$LOGS/nginx/access.log $LOGS/nginx/error.log $LOGS/mysql/error.log $LOGS/mysql/slow.log $LOGS/frontend/app.log {
    daily
    rotate $DAYS
    dateext
    dateyesterday
    dateformat -%Y-%m-%d
    extension .log
    copytruncate
    missingok
    notifempty
    nocompress
}
CONF

# 보관 일수가 지난 날짜 파일 (backend 포함, logback이 놓친 것까지)
remove_old() {
  for s in $SERVICES; do
    [ -d "$LOGS/$s" ] || continue
    find "$LOGS/$s" -maxdepth 1 -type f -name "$DATED" -mtime +"$DAYS" | while read -r f; do
      rm -f "$f" && echo "[logrotate] removed reason=age file=$f"
    done
  done
}

# 크기 상한: 오래된 날짜 파일부터 지운다
cap_size() {
  for s in $SERVICES; do
    dir="$LOGS/$s"
    [ -d "$dir" ] || continue
    while [ "$(du -sk "$dir" | cut -f1)" -gt $((MAX_MB * 1024)) ]; do
      oldest=$(ls -1tr "$dir"/$DATED 2>/dev/null | head -n 1 || true)
      if [ -z "$oldest" ]; then
        echo "[logrotate] WARN over size limit but only current files left dir=$dir limitMb=$MAX_MB"
        break
      fi
      rm -f "$oldest" && echo "[logrotate] removed reason=size file=$oldest"
    done
  done
}

trap 'echo "[logrotate] stopping"; exit 0' TERM INT
echo "[logrotate] starting retentionDays=$DAYS maxSizeMb=$MAX_MB intervalSeconds=$INTERVAL"
while true; do
  logrotate -s "$LOGS/.logrotate.status" "$CONF" || echo "[logrotate] WARN logrotate failed"
  remove_old
  cap_size
  sleep "$INTERVAL" &
  wait $!
done
