# ColdTrip 외부 API 및 생성형 AI 활용 정리

> 최종 보고서 별도 산출물 · 기준 시점 2026-12-23 · 팀 ColdTrip

## 1. 개요

ColdTrip은 냉장 의약품(2~8℃) 휴대 여행자를 위한 여행 동선·귀국일 콜드체인 안전 플래너다. 외부 API는 장소·경로·기온·환율·규정 뉴스·소셜 로그인 데이터를 제공하고, 생성형 AI는 Java가 계산한 사실과 공식 문서 범위 안에서 설명·제안만 생성한다. 계산·판정은 Java 결정론 엔진이 담당하며 LLM에 위임하지 않는다.

## 2. 외부 API 사용 표

| 공급자 | 용도 | 호출 방식 | 캐시·주기 | 실패 시 Fallback | 코드 |
|---|---|---|---|---|---|
| 한국관광공사 TourAPI | 국내(부산) 장소 검색 | `KorService2` 키워드 검색, 지역 코드 `lDongRegnCd=26` | 검색 결과 Redis 10분 | Geoapify 국내 검색 보완 | `TourApiPlaceClient` |
| Google Places API(New) | 해외·국내 장소 텍스트/주변 검색 | `places:searchText`, `places:searchNearby`, `X-Goog-FieldMask` | 검색 결과 Redis 10분 | Geoapify | `GooglePlacesClient` |
| Geoapify | 해외 자동완성, 국내 보완, 주변 검색 | Places/Autocomplete API | 검색 결과 Redis 10분 | Wikipedia·빈 결과 | `GeoapifyPlaceClient` |
| Wikipedia / Wikimedia Commons | 영문 지명의 한국어 제목 복원, 장소 사진 | MediaWiki API, langlink | 검색 결과 Redis 10분 | 장소 유형별 기본 이미지 | `WikipediaPlaceClient`, `PlacePhotoClient` |
| Open-Meteo | 도시·날짜 일 최고 기온 | REST | Redis 1시간 | 대체 기온 + `degradedMode=true` | `OpenMeteoWeatherClient` |
| Frankfurter | JPY→USD 환율 | REST | Redis 3시간 | 대체 환율 + `degradedMode=true` | `FrankfurterExchangeClient` |
| OSRM | 구간 이동 시간 | REST | Redis 24시간 | 대체 이동 시간 + `degradedMode=true` | `OsrmRouteClient` |
| GOV.UK Foreign Travel Advice | 여행·규정 뉴스 수집 | Atom 피드 + 본문 API | Spring Batch 6시간, DB `travel_news` | 원문 제목·매체·발행 시각·URL 유지 | `NewsFeedClient`, `GovUkNewsContentClient` |
| Google / Kakao / Naver OAuth | 소셜 로그인 | OAuth2 Authorization Code + CSRF + 일회용 `socialCode` | 세션 쿠키·1분 일회용 코드 | 로그인 실패 안내 | `SocialLoginClient` |
| Fireworks AI | AI 채팅·설명 생성 | OpenAI 호환 `/chat/completions` | 캐시 없음, 10초 예산 | `FALLBACK` + Java 비교 유지 | `SpringAiConfig`, `SpringAi*Narrator` |
| GMS | 임베딩 | OpenAI 호환 `/embeddings`, `text-embedding-3-small`(1536차원) | `SimpleVectorStore` 기동 시 재색인 | 검색 실패 시 `FALLBACK` | `SpringAiConfig`, `SimpleVectorRegulationRetriever` |

### 2.1 외부 API 공통 제어

- 시뮬레이션 한 건의 기온·환율·모든 경로 조회는 before/after 포함 총 3초 예산을 공유한다.
- 개별 API 최대 1.5초, Redis 접근 최대 100ms를 기다리며 남은 총예산을 우선한다.
- 예산 소진 시 남은 외부 I/O를 시작하지 않고 `degradedMode=true`로 계산을 이어간다.
- 공급자 실패는 현재 요청에서만 재호출을 건너뛰고 다음 요청은 즉시 재시도한다. 전역 cooldown은 사용하지 않는다.
- 폴백 값은 Redis에 저장하지 않으며 정상 데이터만 TTL을 가진다.
- Redis 장애 시 해당 요청의 캐시 접근을 건너뛰고 외부 공급자를 호출한다.
- I/O 작업 스레드는 프로세스당 최대 16개, 대기열 0개로 제한한다.

### 2.2 캐시 키·TTL

| 데이터 | 키 | TTL |
|---|---|---:|
| 경로 | `coldtrip:route:{lat1}:{lng1}:{lat2}:{lng2}` | 24시간 |
| 환율 | `coldtrip:exchange:JPY:USD` | 3시간 |
| 기온 | `coldtrip:weather:{CITY}:{yyyy-MM-dd}` | 1시간 |
| 장소 검색 | `coldtrip:place:search:{scope}:{city}:{contentType}:{정규화 검색어}[:lat:lng]` | 10분 |

## 3. 생성형 AI 활용

### 3.1 3대 원칙

1. 계산·판정은 Java만 수행한다.
2. AI는 Java 사실(`javaFacts`)과 검색된 공식 출처(`sources`) 안에서 설명·제안만 생성한다.
3. AI 오류·타임아웃 시 `FALLBACK`과 Java 기본 리포트를 유지한다.

### 3.2 기능별 활용

| 기능 | 입력 | 출력 | 서버 검증 | 실패 시 |
|---|---|---|---|---|
| AI 안전 리포트(`/reports/advice`) | 시뮬레이션 요청, 약·개봉·수량·장비, Java 재계산 사실 | 진단 설명, 장비 4종 추천, 원클릭 수정, 체크리스트 | 허용 숫자·출처 ID·한국어·길이 | 결정론적 대체 문구, Java 사실·출처 유지 |
| 리포트 Q&A(`/reports/questions`) | 질문, Java 사실, 공식 출처 | 답변 | 출처 ID 1개 이상, 허용 숫자·출처 | `FALLBACK` 답변 |
| 실내 대안 연쇄 Tool(`/ai-briefings`) | 저장 계획, 질문, 교체 경유지 번호, 버전 | 후보 `placeId`, 전후 비교, 출처, 설명 | 후보 ID·수치·출처·한국어·10초 예산 | `NO_CANDIDATES` 또는 `FALLBACK` |
| 장소 AI 종합 평가 | 장소 정보, 최근 후기 5건·건당 200자 | 장소 평가 요약 | 허용 태그·출처·숫자 | 규칙 기반 평가 |
| 후기 자동 태그·주의 제보 | 후기 본문 | 태그, `warningFlag` | 허용 태그 목록 | 규칙 기반 분류(`RULE`) |
| 후기 요약 배치 | 후기 3건 이상 장소의 최근 5건 | 300자 이내 요약 | 이메일·전화번호 `[가림]`, revision 일치 | 기존 요약 유지 |
| 뉴스 한국어 요약 | GOV.UK 공개 본문(최대 12,000자) | `titleKo`, `summaryKo` | 한국어·길이 검증 | 원문 제목·URL 유지 |
| 한 문장 조건 분석(`/quick-setup`) | 사용자 문장(최대 300자, 재질문 440자) | 구조화 조건(JSON) | 원문 포함 여부, 허용 코드·수량·시각, 좌표 생성 금지 | 규칙 기반 브라우저 분석, `fallbackReason=BUSY` |

### 3.3 프롬프트 엔지니어링

- 시스템 프롬프트: “검색 Tool의 실존 `placeId`만 사용, 수치는 Java 재평가 Tool 결과만 인용, 후보 없으면 `NO_CANDIDATES`, JSON 형식 출력”.
- 한 문장 조건 분석 4단계: ① 시간 표현을 출발·도착 역할로 분리, ② 이동 동사로 출발지·경유지·도착지 분리, ③ 지도에서 특정 가능한 고유 이름인지 확인, ④ 불확실한 값은 비워 두고 앱이 되묻는다.
- 동일 8개 입력 비교: 4필드 정확 일치 `5/8 → 8/8`. 일반 명사 오추출과 도착 시각 오인이 해소됐다. 단, 개발용 소규모 사례이며 전체 정확도 추정값은 아니다.

### 3.4 RAG

- `SimpleVectorStore`에 공식 규정 5건을 색인한다: `nhs-sps-medicine-transport`, `kr-cabin-medicine`, `cdc-vaccine-storage`, `faa-pack-safe`, `tsa-what-can-i-bring`.
- 앱 기동 시 규정 5건을 다시 임베딩하고, 저장된 뉴스는 `travel-news:{id}` ID로 전용 백그라운드 실행기에서 복원한다. 2026-12-22 기준 20건 복원(`indexed=20, failed=0`)을 확인했다.
- `RouteCoachService`는 10초 예산 안에서 후보 검색 → Java 재평가 → RAG 검색 → 모델 설명 순으로 동작한다.

### 3.5 비용·남용·개인정보 통제

- `QuickSetupController`: 동시 실행 `Semaphore(3)`, 인스턴스별 분당 30회 슬라이딩 윈도우, 입력 길이 제한(300/440자).
- AI 채팅: 응답 상한 8초, 재시도 0회, 전체 검색·설명 예산 10초.
- 후기 요약: 후기 3건 이상, 최대 15곳, 최근 5건 SHA-256 revision 변경분만 재요약. 변경이 없으면 LLM 호출 0건.
- 뉴스: 승인된 GOV.UK 피드 1개, 6시간 주기, 사용자 입력 URL 수집 금지.
- PII: 후기 요약 전 이메일·전화번호를 `[가림]`으로 마스킹, 의약품 정보·여행 일정은 계정 단위 접근 제한.
- 키·토큰은 `.env`로만 주입하고 저장소·문서·로그에 값을 남기지 않는다.

## 4. 증빙 4종

| 증빙 | 내용 | 경로 |
|---|---|---|
| 1. Java 코드 | `SpringAiConfig`, `RouteCoachService`, `SearchAlternativePlacesTool`, `ReevaluateColdChainRouteTool`, `SimpleVectorRegulationRetriever`, `SpringAiReportNarrator`, `QuickSetupController` | `backend/src/main/java/com/ssafy/coldtrip/ai/**` |
| 2. 프롬프트 | 시스템 프롬프트, 한 문장 조건 4단계 규칙, 전후 비교 | Notion `6. Spring AI 설계`, `docs/quick-setup-prompt-evaluation.md` |
| 3. Tool 로그·API 응답 | `status=OK`, `candidates=[{placeId:4, title:"부산시립미술관"}]`, `sources=["kr-cabin-medicine"]` | `docs/w29-ai-live-verification.md`, `docs/w11-browser-verification.md` |
| 4. UI·폴백 | `OK`/`FALLBACK` 배지, 출처 링크, `degradedMode`, `UNKNOWN`, 대체 문구 | `docs/screenshots/w29-ai-live-briefing.png`, `w23-report-explore.png`, `w28-my-trips-unknown.png`, `w11-briefing-fallback.png`, `w11-source-fallback.png` |

## 5. 근거

- `README.md`
- `backend/src/main/java/com/ssafy/coldtrip/external/**`
- `backend/src/main/java/com/ssafy/coldtrip/place/adapter/**`
- `backend/src/main/java/com/ssafy/coldtrip/news/client/**`
- `backend/src/main/java/com/ssafy/coldtrip/ai/**`
- `backend/src/main/resources/ai/regulations.json`
- `docs/w23-report-1to1.md`, `docs/w28-external-redis-live.md`, `docs/w29-ai-live-verification.md`
- `docs/w37-korean-news-batch.md`, `docs/quick-setup-prompt-evaluation.md`, `docs/quick-trip-ai.md`
- Notion `6. Spring AI 설계 · 대표 사례 및 발표 증빙 계획`

## 6. 미확인 항목

- [확인 필요] Fireworks AI·GMS 실제 키·모델 설정값은 `.env` 기준이며, 제출 전 실제 환경과 문서가 일치하는지 확인해야 한다.
- [확인 필요] AI 응답의 한국어·숫자·출처 검증은 서버 코드 기준이며, 모델별 전체 정확도 벤치마크는 없다.
- [확인 필요] `5/8 → 8/8`은 개발용 8개 입력 비교이며 통계적 유의성 검정은 수행되지 않았다.
- [확인 필요] Tool 로그 원문은 개인정보·키·세션 값을 마스킹한 뒤 제출해야 한다.
