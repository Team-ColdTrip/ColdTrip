# ColdTrip 외부 API 및 생성형 AI 활용 정리

> 최종 보고서 별도 산출물 · 기준 시점 2026-12-23 · 팀 ColdTrip

## 1. ColdTrip에서 외부 데이터와 AI가 맡는 역할

ColdTrip은 냉장 의약품(2~8℃) 휴대 여행자를 위한 여행 동선·귀국일 콜드체인 안전 플래너다. 외부 API는 장소·경로·기온·환율·규정 뉴스·소셜 로그인 데이터를 제공하고, 생성형 AI는 Java가 계산한 사실과 공식 문서 범위 안에서 설명·제안만 생성한다. 계산·판정은 Java 결정론 엔진이 담당하며 LLM에 위임하지 않는다.

여행자가 부산에서 야외 체류를 줄이고 싶다고 요청하면 먼저 같은 도시의 실내 장소를 찾아야 한다. 장소를 바꾼 뒤에는 이동 시간과 공항 도착 여유가 어떻게 변하는지도 확인해야 한다. ColdTrip은 장소 ID, 경로 계산값, 규정 문서의 출처를 차례로 연결해 한 화면에 보여 준다.

```mermaid
flowchart TB
    A[여행자가 저장한 동선] --> B[실내 장소 후보 검색]
    B --> C[Java 엔진의 경로 재평가]
    D[경로·날씨·환율 API] --> E[Redis 조회 또는 공급자 호출]
    E --> C
    C --> F[변경 전후 비교표]
    C --> G[Spring AI 설명 생성]
    H[공식 문서 검색] --> G
    G --> I[서버 검증을 거친 설명과 출처]
    F --> J[여행자의 변경 결정]
    I --> J
```

*도식 1. 경유지를 바꿀 때 필요한 세 가지 근거는 실제 장소, 같은 조건에서 계산한 전후 차이, 질문에 적용할 수 있는 공식 문서다.*

## 2. 외부 API 활용과 장애 대응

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

### 2.3 같은 도쿄 경로를 세 번 조회한 결과

| 호출 | 응답 시간 | 공항 도착 여유 | 관찰 결과 |
|---|---:|---:|---|
| 첫 요청 | 3,067ms | 60분 | Redis 초기 연결 지연과 경로 조회 예산 소진으로 대체값 적용 |
| 두 번째 | 1,360ms | 81분 | 공급자가 반환한 이동 시간 사용 |
| 세 번째 | 27ms | 81분 | 캐시에서 두 번째와 같은 값 조회 |

첫 번째와 두 번째의 공항 여유가 21분 차이 난 이유는 계산에 사용한 경로 시간이다. 세 번째 호출에서는 동일한 값으로 계산해 여유 시간이 유지됐다. 3초는 외부 I/O에 할당한 예산이며 표의 시간은 요청 전체를 측정한 값이다. 측정 당시 환경과 실제 TTL은 [Redis 실연동 기록](w28-external-redis-live.md)에 남겼다.

장소 검색에서는 한국어 검색어와 공급자의 영문 표기를 연결하는 작업도 필요했다. ‘오사카 난바’ 검색에서 Wikipedia 언어 연결 정보로 Namba의 한국어 이름을 복원했다. 개선 후 해당 자동완성 요청의 첫 조회 평균은 0.67초였다. [검색 재측정 기록](w51-place-search.md)

## 3. 생성형 AI 기능과 구현 구조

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

- Notion 시스템 프롬프트 설계 초안 — “검색 Tool의 실존 `placeId`만 사용, 수치는 Java 재평가 Tool 결과만 인용, 후보 없으면 `NO_CANDIDATES`, JSON 형식 출력”.
- 한 문장 조건 분석 4단계: ① 시간 표현을 출발·도착 역할로 분리, ② 이동 동사로 출발지·경유지·도착지 분리, ③ 지도에서 특정 가능한 고유 이름인지 확인, ④ 불확실한 값은 비워 두고 앱이 되묻는다.
- 동일 8개 입력 비교: 4필드 정확 일치 `5/8 → 8/8`. 일반 명사 오추출과 도착 시각 오인이 해소됐다. 단, 개발용 소규모 사례이며 전체 정확도 추정값은 아니다.

### 3.4 RAG · 자료 수집에서 답변 근거까지

발표 자료의 **「AI 데이터 수집 · 전처리 · RAG 관리」**를 기준으로 세 가지 데이터 경로를 정리했다. [발표 자료](presentation/index.html)

| 데이터 | 수집과 전처리 | 검색·생성에 쓰이는 위치 |
|---|---|---|
| 의약품 운반·기내 반입 지침 | NHS SPS, 국토교통부, CDC, FAA, TSA 자료 5건을 발췌하고 지역, 원문 URL, 검증일을 기록 | 안전 리포트·Q&A와 실내 대안 코치의 공식 출처 검색 |
| 해외 여행 소식 | GOV.UK 승인 피드에서 수집하고 HTML을 정제한 본문을 최대 12,000자로 제한 | 한국어 제목·요약 생성과 여행 소식 표시. DB에 저장한 뉴스는 별도로 벡터 색인 |
| 현장 후기 | 장소별 최근 5건을 사용하고 이메일·전화번호를 가린 뒤 변경된 묶음만 재처리 | 장소 상세에서 보관·수령 등 방문 경험을 요약 |

```mermaid
flowchart LR
    A[공식 지침 발췌] --> B[지역·URL·검증일 메타데이터]
    B --> C[GMS 임베딩 1536차원]
    C --> D[SimpleVectorStore]
    Q[질문과 여행 도시] --> E[규정 유형·도시 필터와 유사도 검색]
    D --> E
    E --> F[공식 발췌문과 출처 ID]
    J[Java 계산값] --> G[Fireworks 설명 생성]
    F --> G
    G --> H[서버 검증 후 설명과 출처 표시]
```

*도식. 자료를 벡터로 색인하는 단계와 질문에 근거를 붙이는 단계.*

서버가 시작하면 공식 문서의 제목과 발췌문을 GMS의 `text-embedding-3-small`로 벡터화한다. 질문을 받으면 `documentType=regulation`과 여행 도시 또는 `GLOBAL` 조건을 적용하고, 유사도 하한 0.2에서 최대 3건을 찾는다. 서버는 검색 결과를 등록된 출처 ID와 매칭한 뒤 Java 계산 사실과 함께 채팅 모델에 전달한다. 이 과정에서 모델이 볼 근거의 지역과 범위를 제한한다. [규정 검색 구현](../backend/src/main/java/com/ssafy/coldtrip/ai/service/SimpleVectorRegulationRetriever.java)

채팅은 Fireworks, 임베딩은 GMS를 사용했다. 실연동 과정에서 채팅에 사용한 라우터의 임베딩 요청이 HTTP 403을 반환해 두 제공자를 분리했다. 메모리 벡터 저장소는 기동할 때 다시 구축하며, 저장 뉴스 복원 실험에서는 `indexed=20, failed=0`을 확인했다. 규정 검색기는 문서 유형을 제한하므로 뉴스 색인 복원 결과는 뉴스가 규정 답변에 인용됐다는 검증과 구별된다. [실연동 및 색인 복원 기록](w29-ai-live-verification.md)

#### 화면에서 생성형 AI를 사용하는 방법

- **여행 안전 체크**에서 “집에서 숙소로 11시 도착”을 입력하면 AI가 시간의 역할과 지명을 구조화한다. ‘집’과 ‘숙소’는 후보 장소로 확정하지 않고 다시 묻는다. 11시는 도착 조건으로 다뤄 출발 시각 오인을 줄였다. [조건 추출 평가](quick-setup-prompt-evaluation.md)
- **안전 리포트와 Q&A**에서는 약 상태, 장비, 온도 곡선과 질문을 바탕으로 주의할 점을 설명한다. 장비를 바꾸면 Java가 먼저 다시 계산하고 설명도 새 결과를 기준으로 갱신한다. 질문에 사용한 공식 자료는 출처로 표시한다. [리포트 검증](w23-report-1to1.md)
- **저장 일정의 실내 대안 코치**에서는 실제 장소 검색과 동선 재평가를 순서대로 수행한다. 모델은 후보와 전후 결과를 해석한다. 부산 사례의 후보, 비교값, 출처는 4장에 정리했다.
- **장소 상세와 여행 소식**에서는 최근 후기의 보관·수령 경험을 읽기 쉽게 요약하고, 수집한 해외 뉴스를 한국어로 제공한다. 후기 입력이 같으면 기존 요약을 재사용하고 뉴스 요약에 실패하면 원문 정보를 표시한다. [뉴스 배치 검증](w37-korean-news-batch.md)

![안전 리포트에서 여행 조건에 관해 AI에게 묻고 답변과 근거를 확인하는 화면](presentation/assets/report-qna.png)

*발표 화면. 온도와 장비 조건을 살펴보면서 오른쪽에서 질문하고 근거가 붙은 답변을 읽을 수 있다.*

### 3.5 한 문장 조건 분석의 화면 결과

![오사카 예문에서 조건 4개를 확인하고 도착지를 다시 묻는 화면](screenshots/report/parsed.png)

*그림 1. 오사카 예문을 입력한 로컬 실행 화면. 기본 규칙으로 전환한 뒤 여행지·출발지·직행·출발 시각을 확인했고, 좌표를 확정할 도착지는 다시 물었다.*

조건 추출 결과는 화면에서 직접 수정할 수 있다. 지명 텍스트를 추출한 뒤 장소 검색 결과에서 좌표를 확정하므로 모델이 생성한 좌표로 동선을 구성할 위험을 줄인다. 비교에 사용한 문장과 필드별 판정 기준은 [프롬프트 비교 기록](quick-setup-prompt-evaluation.md)에 정리했다.

### 3.6 비용·호출량·개인정보 관리

- `QuickSetupController`: 동시 실행 `Semaphore(3)`, 인스턴스별 분당 30회 슬라이딩 윈도우, 입력 길이 제한(300/440자).
- AI 채팅: 응답 상한 8초, 재시도 0회, 전체 검색·설명 예산 10초.
- 후기 요약: 후기 3건 이상, 최대 15곳, 최근 5건 SHA-256 revision 변경분만 재요약. 변경이 없으면 LLM 호출 0건.
- 뉴스: 승인된 GOV.UK 피드 1개, 6시간 주기, 사용자 입력 URL 수집 금지.
- PII: 후기 요약 전 이메일·전화번호를 `[가림]`으로 마스킹, 의약품 정보·여행 일정은 계정 단위 접근 제한.
- 키·토큰은 `.env`로만 주입하고 저장소·문서·로그에 값을 남기지 않는다.


## 4. 대표 실연동 사례 · 부산에서 야외 체류 줄이기

**여행자의 질문은 “부산에서 야외 체류를 줄이고 싶어요”였다.** 12월 21일 검증에서는 부산 일정을 회원 계정에 저장한 뒤 버전 0의 계획으로 브리핑을 호출했다. 저장 API는 HTTP 201, 브리핑 API는 HTTP 200을 반환했다. [실연동 요청·응답 기록](w29-ai-live-verification.md)

```mermaid
sequenceDiagram
    participant U as 여행자
    participant S as RouteCoachService
    participant T as 검색·재평가 도구
    participant R as 규정 검색
    participant M as 채팅 모델
    U->>S: 저장한 부산 일정과 질문
    S->>T: 같은 도시의 실내 후보 검색
    T-->>S: 부산시립미술관 ID 4
    S->>T: 후보를 적용한 동선 재계산
    T-->>S: Java 변경 전후 비교
    S->>R: 질문과 일정에 적용할 근거 조회
    R-->>S: kr-cabin-medicine
    S->>M: 후보와 비교 사실 및 공식 출처
    M-->>S: 한국어 설명
    S-->>U: 검증된 설명과 비교표
```

*도식 2. 서비스의 호출 순서에 실제 응답에서 확인한 후보와 출처를 표시했다.*

| 단계 | 검증 기록에서 확인한 값 | 화면에서 읽는 의미 |
|---|---|---|
| 장소 검색 | 후보 ID 4, 부산시립미술관 | 선택하면 실제 장소를 경유지로 사용할 수 있다. |
| Java 재평가 | 기존·변경 모두 5.0~5.0℃ | 이번 계산에서 예상 온도 범위가 유지됐다. |
| 공항 마감 | 두 경로 모두 −20분, 종합 위험 | 실내 장소로 옮겨도 수속 마감에 늦는다. |
| 근거 검색 | 국토교통부 자료 ID `kr-cabin-medicine` | 응답이 참조한 기내 반입 안내를 열 수 있다. |
| 모델 설명 | `status=OK` | 후보·출처·문장에 대한 서버 검사를 통과했다. |

![부산시립미술관으로 바꾸기 전후의 온도 범위와 공항 여유를 보여 주는 화면](presentation/assets/route-coach-crop.png)

*그림 2. 부산 실연동 시연의 비교표. 실내 후보를 적용하기 전에 공항 여유가 그대로임을 확인할 수 있다.*

이 결과를 본 여행자는 야외 체류를 줄이는 효과와 공항 마감 문제를 각각 판단할 수 있다. 시간 문제를 해결하려면 체류 시간을 줄이거나 경유지를 생략한 후 다시 계산해야 한다. 당시 `comparison.degradedMode=true`였으므로 표의 수치는 대체 외부 조건으로 계산한 결과다.

## 5. 신뢰성 검증과 한계

| 실행 조건 | 서비스가 보존하는 정보 | 사용자에게 전달하는 상태 |
|---|---|---|
| 같은 도시에서 실내 후보를 찾지 못함 | 기존 일정 | `NO_CANDIDATES` |
| 설명 생성 시간 초과 또는 잘못된 JSON | 확보한 Java 비교 결과 | `FALLBACK`과 기본 안내 |
| 동선 코치 설명에 허용되지 않은 장소·출처·숫자 포함 | 서버가 계산한 수치와 후보 | 설명 검증 실패 처리 |
| 날씨·경로·환율 조회 실패 | 대체값으로 계산한 결과 | `degradedMode=true` |
| 저장 당시 또는 최신 결과가 대체 조건 | 저장한 입력과 결과 | 최신 여부 `UNKNOWN` |

![모델 설명을 생성할 수 없을 때 Java 비교 결과를 표시한 브리핑](screenshots/w11-briefing-fallback.png)

*그림 3. 기본 프로필에서 실제 저장 일정으로 확인한 대체 안내. 부산시립미술관 후보와 전후 비교를 유지한다.* [브라우저 검증 조건](w11-browser-verification.md)

**프롬프트와 검증 코드의 역할.** Notion 초안은 모델이 Java 수치만 인용하도록 제안했다. 실제 동선 코치는 설명 안의 숫자를 검출하면 기본 안내로 전환하고, 수치는 Java 비교표에서 표시한다. 리포트 Q&A는 허용한 수치와 출처 ID를 대조한다. 실제 모델이 빈 출처 목록을 반환한 사례를 확인한 뒤 사용한 출처 ID를 명시하도록 프롬프트를 보완했다. [리포트 검증 기록](w23-report-1to1.md)

**외부 전송 범위.** 한 문장 설정에 입력한 질문과 답변은 외부 AI가 처리하며 장소명은 검색 서비스에 전달될 수 있다. 입력 화면에서 집 주소 대신 가까운 역을 사용하도록 안내한다. 후기 요약은 이메일과 전화번호를 가린 뒤 처리한다.

**실검증 범위.** 부산 사례에서 Fireworks 채팅과 GMS 임베딩의 실제 호출을 확인했다. 당시 기동 로그에 남은 공식 자료는 4건이며 이후 NHS SPS 자료를 포함해 5건으로 확장했다. 소셜 로그인은 Google 실계정 왕복을 확인했고, Kakao·Naver 실계정과 Google Places 직접 호출은 추가 확인 대상으로 남는다. 개발용 문장 8개의 결과와 한 경로의 응답 시간은 해당 조건에서 관찰한 수치다.

## 6. 구현 증빙과 참고 자료

[Notion 설계·발표 증빙 계획](https://app.notion.com/p/67692ee4738f824eb7ed812e8aeee920)에서 제안한 네 종류의 자료를 아래에 연결했다.

| 증빙 | 확인할 내용 | 자료 |
|---|---|---|
| Java 코드 | 서비스가 검색 후보를 받아 재계산하고 공식 근거를 조회하는 순서 | [동선 코치](../backend/src/main/java/com/ssafy/coldtrip/ai/service/RouteCoachService.java) · [후보 검색](../backend/src/main/java/com/ssafy/coldtrip/ai/tool/SearchAlternativePlacesTool.java) · [재평가](../backend/src/main/java/com/ssafy/coldtrip/ai/tool/ReevaluateColdChainRouteTool.java) · [규정 검색](../backend/src/main/java/com/ssafy/coldtrip/ai/service/SimpleVectorRegulationRetriever.java) |
| 프롬프트 | 실내 후보와 비교 사실을 전달하는 실제 지시문, 조건 추출 개선 전후 | [동선 설명 생성 코드](../backend/src/main/java/com/ssafy/coldtrip/ai/service/SpringAiRouteCoachNarrator.java) · [조건 추출 평가](quick-setup-prompt-evaluation.md) |
| Tool 실행 결과 | 저장과 브리핑의 HTTP 상태, 후보 ID, 출처, 계산 상태. 4장의 순서도는 구현과 응답 기록을 바탕으로 재구성했다. | [실연동 설정·API 응답 발췌](w29-ai-live-verification.md) · [외부 데이터 실측](w28-external-redis-live.md) |
| UI 화면 | 실제 모델을 호출한 화면과 기본 프로필에서 비교 결과를 보존한 화면 | [실연동 브리핑 전체 화면](screenshots/w29-ai-live-briefing.png) · [공식 출처와 대체 안내](screenshots/w11-source-fallback.png) |

뉴스 수집과 한국어 요약의 입력 범위, 처리 주기 및 결과는 [뉴스 배치 검증 기록](w37-korean-news-batch.md)에서 확인할 수 있다.
