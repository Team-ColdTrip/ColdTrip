# ColdTrip 최종 발표 대사 · 참고 자료 · Q&A 가이드

> 대상 발표 자료: [index.html](./index.html) (`20장 · 16:9 · Pretendard Variable · Cobalt Slate`)  
> 권장 발표 시간: **약 9~10분** (시연 영상 별도 약 2~3분)  
> 핵심 한 줄 메시지: **“판정과 숫자는 Java가 계산하고, AI는 공식 근거 안에서 설명만 하며, 장애가 나도 다음 행동이 남습니다.”**

---

## 1. 평가표 100점 대응 매핑

| 구분 (배점) | 세부 항목 (10점) | 발표 자료에서 증명하는 슬라이드 · 근거 |
| --- | --- | --- |
| **완성도 (40)** | 초기 아이디어 구현도 | Slide 1, 3, 6, 7 — 2~8℃ 냉장 의약품 여행 전 과정 구현 (6개 도시, 630곳, 4중 판정) |
| | 명세서 요구사항 충족도 | Slide 6, 19 — `F01~F04`, `F06~F09`, `F11~F12`, `CT01~CT04`, `NF1~NF4` 충족 및 `F05`/`F10`/`F13`/`F14` 범위 결정 투명 명시 |
| | 테스트·에러 없는 정상 동작 | Slide 13 — FE `165/165` 테스트·ESLint `0 warnings`·빌드, BE `57`개 테스트 클래스(`251`건 통과), PR #103 CI PASS |
| | 기능·구성요소 간 원활한 연계 | Slide 8, 9 — 현장 후기 AI 요약 → 동선 검색 배지 연동, 비회원 초안 → 로그인 복원 → 안전 리포트 → 내 일정 스냅샷 |
| **사용성 (20)** | 사용자 중심 UI·동작성 | Slide 7, 9 — AI 한 문장/직접 선택 2트랙, 단일 노란 누락 안내바, 4블록 핵심 리포트, Pretendard + `tabular-nums` + `keep-all` |
| | 유용한 정보의 쉽고 편리한 제공 | Slide 7, 9, 12 — 보냉 장비 4종 비교, What-if 토글, 출처 링크 동반 AI Q&A, `CURRENT/STALE/UNKNOWN` 상태 배지 |
| **AI 활용성 (20)** | AI 데이터 수집·전처리·관리 | Slide 15, 16, 18 — `SimpleVectorStore`(공식 근거 5건 + `travel-news:{id}` 복원), `Spring Batch` 뉴스·후기 수집, PII 마스킹, `SHA-256` 해시 |
| | 프롬프트 엔지니어링·Agent 설계 | Slide 16, 17, 18 — `QuickSetupController` 4단계 해석 규칙(`5/8 → 8/8`), `RouteCoachService` 연쇄 Tool, Structured Output & 서버 수치 검증 |
| **발표 (10)** | 자료·전달력 | 전체 20장 — 이전 기수 10개 목차 구조 계승, ColdTrip 브랜드 디자인 일원화, 실제 캡처 및 공식 아이콘 기반 시스템 구조도, 독립 엔딩 슬라이드 |
| **팀워크 (10)** | 협력 및 역할 분담 | Slide 1, 4, 14 — Track 1+2 병행 일정, `장지형` / `심수민` 명확한 모듈 분리, `AGENTS.md` 및 PR 상호 리뷰 |

---

## 2. 슬라이드별 발표 대사 & 시간 배분 (총 약 9분 30초)

| # | 슬라이드 | 시간 | 핵심 대사 초안 |
| --- | --- | :---: | --- |
| 01 | **표지** | 25초 | "안녕하세요. 마운자로·인슐린 같은 냉장 의약품 여행자를 위한 안전 플래너, **ColdTrip** 발표를 시작하겠습니다. 팀원은 장지형, 심수민이며, EnjoyTrip 주제를 실생활 콜드체인 안전 문제로 확장했습니다." |
| 02 | **목차** | 15초 | "발표는 기획 배경부터 시스템 구조, 화면 흐름, 핵심 패턴과 알고리즘, 그리고 AI 사용 보고서까지 총 10개 순서로 진행하겠습니다." |
| 03 | **01 기획 배경 & 목표** | 35초 | "냉장 주사제는 2~8℃ 유지가 필수입니다. 여름철 8℃ 초과뿐 아니라 일반 아이스팩 접촉으로 인한 0℃ 이하 동결도 문제입니다. 여기에 보안검색 규정과 현지 기온 변동까지 겹칩니다. 저희의 핵심 원칙은 단순합니다. **판정과 숫자는 Java가 계산하고, AI는 공식 근거 안에서 설명만 하며, 장애가 나도 다음 행동이 남는 서비스**입니다." |
| 04 | **02 추진 계획** | 35초 | "12월 10일부터 24일까지 주말 제외 평일 11일간 개발했습니다. 행사가 있던 주에는 저녁 시간에 Track 1(핵심 엔진·연동)과 Track 2(커뮤니티·배치)를 병행해 리스크를 분산했습니다. 장지형은 판정 엔진·스냅샷·Spring AI·배치를, 심수민은 인증·외부 API·Redis 캐시·지도·현장 후기를 담당했습니다." |
| 05 | **03 시장 분석** | 30초 | "일반 여행 앱은 온도 제약을 모르고, 범용 AI 챗봇은 출처 없는 온도 수치를 지어낼 위험이 있습니다. ColdTrip은 뉴턴 냉각 곡선 계산, 공식 규정 검증, 장애 폴백, 현장 후기 연동을 한 흐름에 묶어 차별화했습니다." |
| 06 | **04 개발 결과 — 핵심 기술** | 40초 | "다섯 가지 핵심 모듈로 완성했습니다. OAuth2와 `auth_version` 즉시 무효화를 포함한 인증, 24h·3h·1h Redis 차등 TTL 캐시, 4중 판정과 409 낙관적 락 스냅샷, Spring AI RAG·연쇄 Tool, 그리고 Spring Batch 뉴스·후기 요약 파이프라인입니다. 하단에 명세서 F01~F14 범위 결정도 투명하게 정리했습니다." |
| 07 | **04 개발 결과 — 주요 화면** | 25초 | "실제 구현 화면입니다. 홈 랜딩에서 도시를 고르고, 5단계 지도 화면에서 도톤보리 같은 장소를 검색하면 현장 후기 AI 요약 배지가 바로 보입니다. 리포트 화면에서는 보냉 장비 비교와 공식 출처가 붙은 AI Q&A를 제공합니다." |
| 08 | **05 개발 환경 & 시스템 구조** | 35초 | "Vue 3.5와 Leaflet 프론트엔드, Java 21·Spring Boot 4.2·Spring AI 2.1.0 백엔드, MySQL 8.4·Redis 7.4·SimpleVectorStore 데이터 계층, 그리고 Open-Meteo·OSRM·Frankfurter·TourAPI·GOV.UK RSS·LLM API로 계층을 분리해 테스트와 교체가 쉽도록 설계했습니다." |
| 09 | **06 화면 흐름도** | 30초 | "사용자는 AI 한 문장 대화나 직접 선택 두 트랙으로 시작할 수 있습니다. 비로그인 상태여도 초안을 세션에 보관했다가 로그인 직후 리포트로 복원합니다. 출발지·도착지가 빠지면 단일 노란 안내바로 즉시 원인을 알립니다." |
| 10 | **06 시연 영상** | (영상) | "시연 영상입니다. *(추후 촬영본 삽입 — AI 한 문장 설정 → 리포트·Q&A → 내 일정 스냅샷 → 현장 후기 연동 순)*" |
| 11 | **07 적용 패턴 & 알고리즘** | 35초 | "신뢰성을 위해 네 가지 패턴을 적용했습니다. Port-Adapter + Redis 차등 캐시, 결정론 엔진과 LLM 분리, 불변 스냅샷 + 409 낙관적 락, 그리고 ResourcelessJobRepository와 SHA-256 버전 해시를 쓴 장애 격리 배치입니다." |
| 12 | **07 핵심 알고리즘 심화** | 35초 | "`TemperatureService`는 뉴턴 냉각 모델로 매 정각·냉매 종료·귀가 시점을 모두 샘플링해 극값을 보존하고, `ReportService`가 8℃ 초과·0℃ 이하 교차 시각을 정밀 계산합니다. 후기 요약은 최근 5건 ID·수정시각·집계를 SHA-256으로 해시해 변경분만 재요약합니다." |
| 13 | **08 기대 효과 & 검증 지표** | 30초 | "실제 측정한 검증 결과입니다. 프론트엔드 테스트 165건, 백엔드 테스트 클래스 57개(251건 통과)와 CI 통과, Redis 캐시 히트 36ms, 프롬프트 5/8에서 8/8 개선, 라이브 AI 요약 11건 생성까지 모두 실제 환경에서 확인했습니다." |
| 14 | **09 개발 후기** | 25초 | "짧은 기간이었지만 각자 도메인의 장애와 경계 조건을 직접 겪으며 해결했습니다. AI 도구는 계획 검토와 테스트 보조로 활용하고, 설계와 병합 판단은 사람이 책임지는 원칙을 지켰습니다." |
| 15 | **10 AI 사용 보고서 — 전략** | 25초 | "AI 사용 보고서는 총 4장입니다. 수치·판정은 Java에 고정하고, 데이터 수집·전처리 3종과 프롬프트·Agent 3종의 입력→출력 역할 및 4단계 안전 파이프라인을 한눈에 정리했습니다." |
| 16 | **10 AI 보고서 ① 데이터·RAG** | 35초 | "공식 규정 5건은 임베딩으로 벡터화하고, 해외 뉴스는 HTML을 정제해 12,000자 안에서 요약하며, 현장 후기는 이메일·전화번호를 `[가림]` 처리한 뒤 변경분만 재생성합니다. 각 열 하단에 실제 처리 예시를 담았습니다." |
| 17 | **10 AI 보고서 ② 프롬프트** | 40초 | "'집에서 숙소로 오전 11시 도착'이라고 쓰면 기존 모델은 일반 명사를 검색어로 넘기고 도착 시각을 출발로 오인했습니다. 4단계 해석 규칙과 대조 예시를 추가해 동일 8건 평가에서 **5/8 → 8/8**로 개선했습니다." |
| 18 | **10 AI 보고서 ③ 검증·최적화** | 35초 | "실제 라이브 서버의 AI 실내 대안 코치 응답 화면입니다. 정형 JSON 출력 강제, SHA-256 중복 호출 차단, 비회원 분당 30회 상한, 10초 초과 안전 대체문으로 신뢰성과 비용을 동시에 지켰습니다." |
| 19 | **부록 — 요구사항 현황** | 15초 | "EnjoyTrip 명세서와 콜드체인 확장 요구사항 충족 현황을 정리했습니다. F05는 장소 상세와 현장 후기를 하나의 탐색 경험으로 설계해 동선 검색과 연결했고, F10·F13·F14는 후속 과제로 분리했습니다." |
| 20 | **감사합니다 · Q&A** | 10초 | "경청해 주셔서 감사합니다. 궁금하신 점이나 피드백이 있으시면 편하게 질문해 주세요." |

---

## 3. 예상 Q&A & 모범 답변

### Q1. 왜 AI에게 온도나 안전 판정을 맡기지 않았나요?
- 의약품의 2~8℃ 이탈이나 동결은 1℃ 차이로도 위험 판단이 바뀝니다. LLM은 확률적 모델이라 동일한 입력에도 수치가 흔들리거나 없는 기준을 만들 수 있습니다.
- 그래서 **`TemperatureService`와 `ReportService`가 모든 수치·위험도·교차 노출 시간을 계산**하고, AI는 그 사실(`javaFacts`)과 검색된 공식 근거(`sources`) 안에서 설명과 다음 행동만 쓰도록 강제했습니다.

### Q2. `F05` 핫플레이스, `F10` 공유게시판, `F13`/`F14`는 어떤 기준으로 범위를 잡았나요?
- **`F13`(일출·일몰)·`F14`(전기차 충전소)**는 초기 요구사항 명세서(`01-requirements.md`)에서 `Won't Have`로 분류했습니다.
- **`F05`(핫플레이스)**는 냉장 의약품 여행자의 실제 핵심 니즈에 맞춰 ‘장소 상세·현장 후기’(`/reviews`, `/places/:id`) 중심으로 설계하고, 여행 안전 체크의 장소 검색 카드와 바로 연동했습니다.
- **`F10`(공유게시판)**은 현재 커뮤니티 요구를 현장 후기와 관리자 공지로 충족하고, 별도 자유게시판 CRUD는 후속 과제로 분리했습니다(`docs/w20-scope-decision.md`).

### Q3. AI 환각이나 외부 장애가 발생하면 화면에 무엇이 남나요?
- **AI 환각/타임아웃(10초)**: `ReportService`·`RouteCoachService`가 허용되지 않은 숫자나 `sourceId`를 발견하면 응답을 버리고 `FALLBACK` 배지와 함께 **Java 계산 결과 + 결정론적 대체 문구 + 공식 출처**를 유지합니다.
- **외부 API / Redis 장애**: 요청당 총 3초(개별 1.5초, Redis 100ms) 예산 안에 응답하지 못하면 폴백값과 `degradedMode=true`를 표시하고, 폴백값은 Redis에 저장하지 않습니다. 저장된 일정은 `UNKNOWN`으로 표시해 재확인을 안내합니다.

### Q4. 프롬프트 개선 수치 `5/8 → 8/8`은 신뢰할 수 있나요?
- 발표 자료와 문서에 명시했듯 **전체 정확도 추정치가 아닌 개발용 소규모 사례 8건 비교**입니다(`docs/quick-setup-prompt-evaluation.md`).
- 동일한 GMS `gpt-6-luna` 모델에 같은 8개 문장을 변경 전후 1회씩 보내 `origin/stops/destination/time` 4개 필드를 비교했고, 일반 명사(‘집’, ‘숙소’, ‘우리 집’) 오추출과 도착 시각 오인이 실제로 해소된 것을 확인했습니다.

### Q5. 비회원도 `QuickSetup` API를 부를 수 있는데 비용 폭탄 위험은 없나요?
- `QuickSetupController`에 **동시 실행 `Semaphore(3)`**과 **인스턴스별 분당 30회 슬라이딩 윈도우 상한**, 입력 길이 제한(일반 300자 / 재질문 440자)을 두었습니다. 한도를 넘기면 `fallbackReason="BUSY"`를 반환하고 프론트엔드의 규칙 분석으로 자연스럽게 전환됩니다.

### Q6. 후기 AI 요약 배치가 매분 돌면 LLM 비용이 계속 나가지 않나요?
- **아닙니다.** `ReviewMapper.xml`의 `pendingSummaries` 쿼리가 ① `r.total >= 3`(후기 3건 이상)이고 ② 최근 5건 ID·수정시각·전체 집계로 만든 **SHA-256 `revision` 해시가 기존 요약과 다른 장소만** 최대 15곳 조회합니다. 변경이 없으면 LLM 호출이 **0건**입니다.

### Q7. Google 외에 Kakao·Naver 소셜 로그인도 동작하나요?
- 코드와 콜백/CSRF/일회용 `socialCode` 교환 구조는 3개 제공자 모두 구현되어 있습니다. 다만 실제 계정 왕복 검증을 완료한 것은 **Google**이며, Kakao·Naver는 콘솔 승인 및 실계정 왕복 검증 전이므로 발표 시연 범위에서는 Google과 이메일 로그인을 기준으로 안내합니다.

### Q8. `SimpleVectorStore`는 재기동하면 초기화되지 않나요?
- 맞습니다. 메모리 벡터 저장소이므로 앱 기동 시 공식 규정 5건(`regulations.json`)을 다시 임베딩하고, DB에 저장된 `travel_news` 행을 전용 백그라운드 실행기(`news-index-restore`)에서 `travel-news:{id}` ID로 자동 복원합니다. 서버 준비나 뉴스 조회 API를 막지 않도록 비동기 복원으로 설계했습니다.

---

## 4. 인용 근거 파일 & 검증 명령어

### 핵심 문서
- 기획·WBS·간트: `../프로젝트 계획/docs/01-requirements.md`, `02-wbs.md`, `03-gantt.md`
- 디자인 가이드: [`../design-skill.md`](../design-skill.md), `../ColdTrip-Prototype/DESIGN.md`
- 범위 결정: [`../w20-scope-decision.md`](../w20-scope-decision.md)
- 실환경 Redis/외부 API/409 검증: [`../w28-external-redis-live.md`](../w28-external-redis-live.md)
- Spring AI `ai-live` 검증: [`../w29-ai-live-verification.md`](../w29-ai-live-verification.md)
- Spring Batch 한국어 뉴스 요약: [`../w37-korean-news-batch.md`](../w37-korean-news-batch.md)
- 프롬프트 전후 비교(5/8 → 8/8): [`../quick-setup-prompt-evaluation.md`](../quick-setup-prompt-evaluation.md)
- 현장 후기·리포트 흐름: [`../review-report-flow.md`](../review-report-flow.md)

### 핵심 소스 코드
- 온도·4중 판정: `backend/src/main/java/com/ssafy/coldtrip/simulation/service/TemperatureService.java`
- 리포트·근거 검증: `backend/src/main/java/com/ssafy/coldtrip/report/service/ReportService.java`
- 스냅샷·낙관적 락: `backend/src/main/java/com/ssafy/coldtrip/trip/TripService.java`
- 외부 API 캐시·예산: `backend/src/main/java/com/ssafy/coldtrip/external/adapter/CachedExternalDataAdapter.java`
- 한 문장 조건 추출: `backend/src/main/java/com/ssafy/coldtrip/ai/QuickSetupController.java`
- 리포트 AI 서술: `backend/src/main/java/com/ssafy/coldtrip/ai/service/SpringAiReportNarrator.java`
- 실내 대안 연쇄 Tool: `backend/src/main/java/com/ssafy/coldtrip/ai/service/RouteCoachService.java`
- 후기 배치 요약·해시: `backend/src/main/java/com/ssafy/coldtrip/community/service/ReviewSummaryBatch.java`, `backend/src/main/resources/mapper/ReviewMapper.xml`
- 큐레이션 장소 630곳: `frontend/src/data/curated-places.json`

### 발표 전 확인 사항 체크리스트
- [ ] Slide 10 시연 영상 영역에 최종 촬영본 삽입 (또는 발표 중 별도 창 재생)
- [ ] Slide 14 개인별 회고 문구 팀원(`장지형`, `심수민`) 최종 확인
- [ ] PDF 제출이 필요한 경우 Chrome/Edge에서 `docs/presentation/index.html` 열기 → `PDF` 버튼(`Ctrl+P`) → 배경 그래픽 켜기 → 가로 저장
- [ ] 발표장 해상도에서 `F` 키(전체 화면), `N` 키(발표 노트), `G` 키(전체 목차), `←`/`→` 방향키 동작 확인

### 디자인 스킬 적용 메모
- **Impeccable (`distill → clarify → layout → polish`)**: 슬라이드당 핵심 메시지 1개 원칙, 내부 개발자 용어를 사용자/평가자 언어로 정돈, 일정한 여백 스케일(`44~64px`).
- **Emil Design Eng**: 1px 헤어라인 보더(`#E2E8F0`), 절제된 그림자, `cubic-bezier(0.22, 1, 0.36, 1)` 전환.
- **Fix Layout Shift**: 고정 `1440 × 810` 16:9 캔버스와 이미지 `object-fit: cover` 영역 사전 예약으로 전환·리사이즈 튐 없음.
- **Oil UI & Web Design Guidelines**: ColdTrip cobalt slate 팔레트(`#0F4C81`, `#0F766E`, `#92400E`, `#B91C1C`) 일관 사용, Pretendard Variable + `word-break: keep-all` + `tabular-nums`, 키보드 내비게이션과 `aria-label`/`focus-visible` 확보.
