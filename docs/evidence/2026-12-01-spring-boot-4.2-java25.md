# Spring Boot 4.2 지원 기간과 Java 25 호환 확인

- 확인: 2026-12-01, AI Agent (claude_code)
- 관련: TKIK001-D008 미해결 질문 1, TKIK001-D012, 이슈 schware/aidev-TKIK001#1
- drafted_by: ai_agent

## 결과

| 항목 | 결과 | 출처 |
|---|---|---|
| 4.2.x 최초 출시 | 2026-11-30 | spring.io API `generations` |
| 4.2.x 무상(OSS) 지원 종료 | 2027-12-31 | spring.io API `generations` |
| 4.2.x 유상 지원 종료 | 2028-12-31 | spring.io API `generations` |
| 현재 GA 버전 | 4.2.0 (`current: true`) | spring.io API `releases` |
| Java 요구 | Java 17 이상, Java 27까지 호환 → Java 25 사용 가능 | Spring Boot 4.2 System Requirements |
| Spring Framework | 7.1.0 이상 | 같은 문서 |
| Gradle | 8.x(8.14 이상), 9.x | 같은 문서 |
| start.spring.io 기본값 | Spring Boot 4.2.0, 프로젝트 형식 `gradle-project`, Java 27·25·21·17 선택 가능 | start.spring.io 메타데이터 API |

비교용 (같은 API): 4.0.x 무상 지원 종료 2026-12-31, 4.1.x 2027-07-31. D008의 비교표와 같다.

## D008과 다른 점

- D008은 4.2 출시일을 2026-11-19로 적었다(웹 검색, 유료 지원 업체 페이지). spring.io API의 `initialReleaseDate`는 2026-11-30이다.
- API의 다른 세대도 모두 월말 날짜(예: 4.0.x 2025-11-30)라서, 이 값은 실제 출시일이 아니라 출시 월을 나타낼 수 있다(가정, 미확인).
- 무상 지원 종료일(2027-12-31)과 Java 25 사용 가능 여부는 D008과 같다. 결론에 영향은 없다.

## 실행한 명령

```bash
curl -s https://api.spring.io/projects/spring-boot/generations
curl -s https://api.spring.io/projects/spring-boot/releases
curl -sL https://docs.spring.io/spring-boot/4.2/system-requirements.html
curl -s -H 'Accept: application/vnd.initializr.v2.2+json' https://start.spring.io
```

## 출처

- https://api.spring.io/projects/spring-boot/generations
- https://api.spring.io/projects/spring-boot/releases
- https://docs.spring.io/spring-boot/4.2/system-requirements.html
- https://start.spring.io
