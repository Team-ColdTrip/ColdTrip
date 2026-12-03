# AGENTS.md

## 검증 명령 (해당 영역 코드 변경 시에만 실행, 설정 존재 시)
- 백엔드 코드 변경: `./gradlew check` (린트 미설정 시 `./gradlew test`)
- 프론트 코드 변경: `npm run lint && npm run build` (린트 미설정 시 `npm run build`)

## 작업 방식 (AI 페어 프로그래밍)
- DB·API 구조 변경이나 3개 이상 파일에 걸친 기능·리팩토링 전에는 수정 파일과 간단한 계획을 먼저 공유하고 승인 후 진행한다.
- 빌드·테스트 실패 시 원인 진단부터 설명하고 확인 후 수정한다. `@Disabled` 추가나 검증 완화로 테스트를 억지 통과시키지 않는다.

## 프로젝트 고유 제약 (대안 우선)
- 영속성은 JPA(`@Entity`, `@Version`) 대신 `MyBatis`를, 외부 HTTP 호출은 `RestTemplate` 대신 `RestClient`를 사용한다.
- 온도·시간·규정 판정은 결정론적 Java 코드로만 처리한다(LLM에 수치·규정 판정 위임 금지).
- 단위 테스트에서는 실제 외부 API나 실 LLM 대신 Mock/Fake를 사용한다.

## 절대 금지 경계
- `main`, `develop` 직접 커밋·push 금지 (`type/kebab-case` 브랜치 사용, 커밋은 `type: 한글 작업 내용`).
- 승인 없이 `git push`, 신규 의존성 추가, `docker compose down -v` 실행 금지.
- `.env`·API 키 등 민감 정보 커밋 및 출력 금지.
