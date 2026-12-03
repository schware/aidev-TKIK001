# log 정리 컨테이너 (TKIK001-D034 결론 2·4)
# - nginx·MySQL·frontend의 log 파일을 날짜(UTC)별로 나누고, 보관 일수·크기 상한을 넘은 파일을 지운다.
# - backend 파일은 logback이 직접 나누고 지운다. 여기서는 크기 상한만 한 번 더 본다.
# - 설명: docs/design/dev-environment.md "Log"
FROM alpine:3.22
RUN apk add --no-cache logrotate
COPY run.sh /usr/local/bin/run.sh
RUN chmod 755 /usr/local/bin/run.sh
ENTRYPOINT ["/usr/local/bin/run.sh"]
