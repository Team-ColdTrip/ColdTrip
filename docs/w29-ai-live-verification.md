# W29 · Spring AI `ai-live` 실동작 검증

기준: `origin/develop` 00c2461. 작업 브랜치: `feat/w29-ai-live-verification`. 검증일: 2026-12-21 (KST).

## 제공자 구성

| 용도 | 제공자 | 환경변수 | 값 |
| --- | --- | --- | --- |
| 채팅(브리핑 설명) | Fireworks AI (OpenAI 호환) | `OPENAI_BASE_URL` | `https://api.fireworks.ai/inference/v1` |
| 채팅 모델 | Fireworks Nexus 라우터 | `OPENAI_MODEL` | `accounts/fireworks/routers/deepseek-v4p1-flash-1214-ultrafast` |
| 추론 강도 | Fireworks | `OPENAI_REASONING_EFFORT` | `none` (기본값, `low`·`high`·`max`로 변경 가능) |
| 임베딩 | GMS (OpenAI 호환) | `GMS_BASE_URL` | `https://gms.ssafy.io/gmsapi/api.openai.com/v1` |
| 임베딩 모델 | GMS | `EMBEDDING_MODEL` | `text-embedding-3-small` (1536차원) |

- `ai-live` 채팅은 `.env`의 `OPENAI_API_KEY`·`OPENAI_BASE_URL`·`OPENAI_MODEL`·`OPENAI_REASONING_EFFORT`를 사용한다. 응답 상한은 8초, 재시도는 0회다.
- Fireworks Nexus 플랜은 `/embeddings`를 포함하지 않는다. 키로 직접 호출하면 `403 FORBIDDEN`(`Your Nexus plan includes chat completions, completions, responses and messages through the Nexus router. This endpoint is not included.`)이 온다. 그래서 임베딩은 GMS를 기본값으로 유지했고, `EMBEDDING_API_KEY`·`EMBEDDING_BASE_URL`·`EMBEDDING_MODEL`을 지정하면 다른 OpenAI 호환 임베딩 제공자로 바꿀 수 있다.
- 실제 키·토큰 값은 이 문서와 로그에 남기지 않는다.

## 검증 환경

- Windows, Eclipse Adoptium JDK 21.0.13, Gradle 9.4.1, Spring Boot 4.2.0, Spring AI 2.1.0
- Docker Desktop의 MySQL 8.4(3306)·Redis 7.4(6379)
- 백엔드 실행: `SPRING_PROFILES_ACTIVE=ai-live`, `--server.port=8082`
- 프론트 확인: W29 작업 트리 Vite 7.3.8 `http://localhost:5174` (`COLDTRIP_BACKEND_URL=http://127.0.0.1:8082`로 프록시)

## 기동 확인

- `SimpleVectorStore`가 규정 문서 4건(`kr-cabin-medicine`, `cdc-vaccine-storage`, `faa-pack-safe`, `tsa-what-can-i-bring`)에 대해 `Calling EmbeddingModel`을 호출했다.
- `StoredNewsIndexStartup`: `Stored news index restore: indexed=0, failed=0` (로컬 DB에 저장된 뉴스 없음).
- `Tomcat started on port 8082 (http)`, `Started ColdTripApplication in 13.405 seconds`.
- 기동과 브리핑 호출 사이에 `WARN`·`ERROR`·재시도·`FALLBACK` 로그가 없었다.

## API 실동작 흐름

실제 8082 서버에 HTTP 요청을 보내 회원가입부터 AI 브리핑까지 확인했다.

| 순서 | 요청 | 결과 |
| --- | --- | --- |
| 1 | `POST /api/auth/signup` | 201, 회원 id 9 |
| 2 | `POST /api/auth/login` | 200, `data.accessToken` 발급 |
| 3 | `POST /api/v1/my-trips` | 201, `planId=8`, `version=0` |
| 4 | `POST /api/v1/plans/8/ai-briefings` (Bearer JWT) | 200, `status=OK` |

4번 응답의 핵심 값:

- `status`: `OK` (Java 검증 통과, 폴백 아님)
- `candidates`: `[{ "placeId": 4, "title": "부산시립미술관" }]` (Java가 고른 실내 후보)
- `sources`: `["kr-cabin-medicine"]` (국토교통부 기내 반입 기준, `SimpleVectorStore` 검색 결과)
- `comparison.degradedMode`: `true` (W28 외부 API가 기본 비활성이라 기온·환율은 폴백값. AI 호출 결과와 별개)
- `reason`: Fireworks 모델이 출처와 Java 전후 비교만 사용해 만든 한국어 설명. 숫자·온도·시간 수치가 없고 300자 이내이며 검증을 통과했다.

예시 `reason`:

> 선택한 장소는 부산시립미술관입니다. 부산 출발 국제선에서 액체 의약품을 기내에 들고 가려면 증빙서류를 제시하고 본인 사용 여부를 확인받아야 하며 도착국 규정도 따로 확인해야 합니다. 변경 전후를 비교해 보면 냉동 위험, 열 위험, 통관 적합성, 공항 위험 등 주요 판단은 모두 같아서 상태가 달라진 부분이 없습니다. 따라서 실내 미술관 체류로 야외 노출을 줄이는 방향은 유지하되, 공항 위험은 여전히 위험 수준으로 남아 있으니 의약품 반입 준비를 미리 갖추는 것이 좋습니다.

## 브라우저 확인

`http://localhost:5174/simulator?planId=8`에서 테스트 회원으로 로그인한 뒤 저장 계획(`W29 부산 실내 대안 검증`, v0)을 열고 **AI 실내 대안 코치 → 실내 대안 찾기**를 실행했다.

- 결과 배지: `검증 완료` (`status=OK`)
- 추천 장소: `부산시립미술관`
- 설명: Fireworks 모델이 출처와 Java 재평가만 사용해 만든 한국어 문장. 숫자 없음.
- Java 재평가 표: 종합 판정 `위험 → 위험`, 온도 범위 `5.0 ~ 5.0°C → 5.0 ~ 5.0°C`, 공항 여유 `-20분 → -20분`
- 확인한 자료: `국토교통부 · 액체·분무·겔류 등 항공기내 휴대 반입 금지물질 운영기준`(기내 반입, 기준일 2026-12-19)
- 화면 캡처: [docs/screenshots/w29-ai-live-briefing.png](screenshots/w29-ai-live-briefing.png)

로컬 DB의 `spot` 시드 제목이 이중 인코딩으로 깨져 있어, `docker/mysql/init.sql` 값으로 로컬 DB 제목만 복구한 뒤 캡처했다. 저장소의 시드 파일은 원래 정상이며 이번 변경에 포함하지 않았다.

## 브라우저 확인 중 고친 저장 계획 화면

저장 계획을 `/simulator?planId=8`로 열면 렌더 오류(`Cannot read properties of null (reading 'samples')`)가 났다. 저장 API 응답은 `report.before`와 `request.before`가 `null`인 스냅샷인데 `SimulatorView`·`SimulationComparison`이 비교 전 결과가 항상 있다고 가정했기 때문이다. `MyTripsView`는 이미 `before?.samples ?? []`로 처리하고 있었다.

- `SimulatorView`: `report.before?.degradedMode`, `report.before?.samples ?? []`로 null을 허용한다.
- `SimulationComparison`: 비교 전 결과가 없으면 "저장 당시" 한 열만 표시한다. 행 계산은 `simulationComparisonRows.js`로 분리해 단위 테스트한다.
- `useSimulator`: 저장 계획을 처음 열 때 "기존 N분"은 저장된 동선의 체류 시간을 쓴다. 비교 전 동선이 없으면 80/60분 기본값으로 떨어지던 문제를 고쳤다.
- 테스트: `savedPlan.test.js` 픽스처를 실제 API 응답(`before: null`)에 맞추고 `simulationComparison.test.js`를 추가했다. `node --test tests/*.test.js` 71개 통과, `npm run lint`·`npm run build` 통과.
## 라이브 테스트

- `COLDTRIP_LIVE_AI_CHECK=true ./gradlew test --tests "*RouteCoachLiveTest"` → `BUILD SUCCESSFUL` (27초). 고정한 계획·후보로 실제 임베딩 검색, Fireworks 호출, 응답 검증까지 실행한다.
- `./gradlew check` → `BUILD SUCCESSFUL` (22초).

## Fireworks API 직접 확인

| 호출 | 결과 |
| --- | --- |
| `GET https://api.fireworks.ai/inference/v1/models` | 200. 라우터 모델 `accounts/fireworks/routers/deepseek-v4p1-flash-1214-ultrafast`와 임베딩 모델 `accounts/fireworks/models/qwen3-embedding-8b`가 목록에 있다 |
| `POST /chat/completions` (기본 추론 강도) | 200, 1.7초, `finish_reason=stop`, 요청한 JSON 형식 응답 |
| `POST /chat/completions` (`reasoning_effort=none`) | 200, 0.83초, 추론 토큰 0, 요청한 JSON 형식 응답 |
| `POST /embeddings` (Nexus 키) | 403 `FORBIDDEN`, Nexus 플랜에 `/embeddings` 미포함 |
| GMS `POST /embeddings` (`text-embedding-3-small`) | 200, 1536차원 |

## 폴백 조건

임베딩 검색부터 설명 생성까지 10초를 넘기거나, 잘못된 JSON, 제공하지 않은 장소 ID, 허용되지 않은 출처 ID, 설명 안의 숫자, 한국어가 아닌 설명이 나오면 Java 비교를 유지하고 `FALLBACK`을 반환한다. 기본 프로필은 외부 모델을 호출하지 않는다. 이 폴백과 타임아웃 예산은 `RouteCoachServiceTest`(모델 JSON 오류·임베딩 오류·출처 없음·모델 타임아웃·검색 지연 예산)에 포함되어 `./gradlew check`에서 통과한다.

## 재현

1. `.env.example`을 `.env`로 복사한다.
2. `OPENAI_API_KEY`에 Fireworks 키를, `GMS_API_KEY`·`GMS_BASE_URL`에 임베딩 제공자 값을 넣는다.
3. `SPRING_PROFILES_ACTIVE=ai-live`로 백엔드를 실행한다(예: `./gradlew bootRun --args='--server.port=8082'`).
4. 회원가입·로그인 후 계획을 저장하고 `POST /api/v1/plans/{planId}/ai-briefings`를 호출한다.
### 2026-12-22 현재 리포트 화면 재확인

- 로컬 8082 백엔드를 `SPRING_PROFILES_ACTIVE=ai-live`로 재시작해 활성 프로필과 실제 GMS 임베딩 호출을 확인했다.
- 시작 시 저장된 여행 소식 20건을 `travel-news:{id}`로 복원했고 `indexed=20, failed=0`을 확인했다. 빈 저장소일 때는 같은 백그라운드 실행기가 GOV.UK 승인 피드를 먼저 수집한다.
- `/simulator`의 `ReportPanel`도 `/explore`와 같은 `useReportAdvice`·`/api/v1/reports/advice` 경로를 사용하며 `OK`·`FALLBACK` 상태를 화면에 표시한다. 볼냉 장비 변경 후 저장 폼이 상단에 생기던 레이아웃 이동은 하단 저장 영역으로 일원화해 제거했다.
