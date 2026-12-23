# ColdTrip 최종 발표 대사 · 참고 자료 · Q&A 가이드

> 대상 발표 자료: [index.html](./index.html) (`20장 · 16:9 · Pretendard Variable · Cobalt Slate`)  
> 권장 발표 시간: **영상 포함 총 9분 45초** (`발표 4분 58초` + `시연 영상 4분 47초`, 10분 기준 15초 여유)  
> 핵심 한 줄 메시지: **“판정과 숫자는 Java가 계산하고, AI는 공식 근거 안에서 설명만 하며, 장애가 나도 다음 행동이 남습니다.”**

---

## 1. 평가표 100점 대응 매핑

| 구분 (배점) | 세부 항목 (10점) | 발표 자료에서 증명하는 슬라이드 · 근거 |
| --- | --- | --- |
| **완성도 (40)** | 초기 아이디어 구현도 | Slide 1, 3, 6, 7 — 2~8℃ 냉장 의약품 여행 전 과정 구현 (6개 도시, 630곳, 4중 판정) |
| | 명세서 요구사항 충족도 | Slide 6, 19 — `F01~F04`, `F06~F09`, `F11~F12`, `CT01~CT04`, `NF1~NF4` 충족 및 `F05`/`F10`/`F13`/`F14` 범위 결정 정리 |
| | 테스트·에러 없는 정상 동작 | Slide 13 — FE `185`건·BE `255`건 통과, ESLint `0 warnings`·빌드·CI PASS |
| | 기능·구성요소 간 원활한 연계 | Slide 8, 9 — 현장 후기 AI 요약 → 동선 검색 배지 연동, 비회원 초안 → 로그인 복원 → 안전 리포트 → 내 일정 스냅샷 |
| **사용성 (20)** | 사용자 중심 UI·동작성 | Slide 7, 9 — AI 한 문장/직접 선택 2트랙, 단일 노란 누락 안내바, 4블록 핵심 리포트, Pretendard + `tabular-nums` + `keep-all` |
| | 유용한 정보의 쉽고 편리한 제공 | Slide 7, 9, 12 — 보냉 장비 4종 비교, What-if 토글, 출처 링크 동반 AI Q&A, `CURRENT/STALE/UNKNOWN` 상태 배지 |
| **AI 활용성 (20)** | AI 데이터 수집·전처리·관리 | Slide 15, 16, 18 — `SimpleVectorStore`(공식 근거 5건 + `travel-news:{id}` 복원), `Spring Batch` 뉴스·후기 수집, PII 마스킹, `SHA-256` 해시 |
| | 프롬프트 엔지니어링·Agent 설계 | Slide 16, 17, 18 — `QuickSetupController` 4단계 해석 규칙(`5/8 → 8/8`), `RouteCoachService` 연쇄 Tool, Structured Output & 서버 수치 검증 |
| **발표 (10)** | 자료·전달력 | 전체 20장 — 이전 기수 10개 목차 구조 계승, ColdTrip 브랜드 디자인 일원화, 실제 캡처 및 공식 아이콘 기반 시스템 구조도, 독립 엔딩 슬라이드 |
| **팀워크 (10)** | 협력 및 역할 분담 | Slide 1, 4, 14 — Track 1+2 병행 일정, `장지형` / `심수민` 명확한 모듈 분리, `AGENTS.md` 및 PR 상호 리뷰 |

---

## 2. 슬라이드별 발표 대사 & 시간 배분 (영상 포함 총 9분 45초)

| # | 슬라이드 | 시간 | 핵심 대사 초안 |
| --- | --- | :---: | --- |
| 01 | **표지** | 10초 | "안녕하세요. 냉장 의약품 휴대 여행자를 위한 안전 플래너, **ColdTrip** 발표를 시작하겠습니다. 팀원은 장지형, 심수민이며 영상(4분 47초) 포함 총 10분 이내로 핵심만 소개하겠습니다." |
| 02 | **목차** | 8초 | "기획 배경·구조·흐름을 짚은 뒤 4분 47초 시연 영상을 보고, 핵심 알고리즘·검증 지표·AI 설계 전략 순으로 마무리하겠습니다." |
| 03 | **01 기획 배경 & 목표** | 22초 | "2~8℃ 냉장 주사제는 일찍 찾으면 온도가 오르고, 일반 아이스팩에 닿으면 얼며, 늦게 찾으면 공항 수속을 놓칩니다. 판정·숫자는 Java, 설명은 근거 검증 AI가 맡습니다." |
| 04 | **02 추진 계획** | 12초 | "평일 11일간 판정·AI 트랙과 외부 연동·캐시·지도 트랙을 병행 개발해 기한 내 실배포까지 마쳤습니다." |
| 05 | **03 시장 분석** | 18초 | "일반 여행 앱은 온도 제약을 모르고, 범용 챗봇은 출처 없는 수치를 지어낼 위험이 있습니다. ColdTrip은 계산·공식 근거·장애 대응·현장 후기를 한 흐름으로 묶었습니다." |
| 06 | **04 개발 결과 — 핵심 기술** | 20초 | "인증, Redis 차등 캐시, 4중 판정과 409 스냅샷, Spring AI RAG, Spring Batch 자동 요약 5대 모듈과 630곳 데이터를 완성했습니다." |
| 07 | **04 개발 결과 — 주요 화면** | 12초 | "홈부터 5단계 안전 체크, 온도 곡선, 공식 근거 Q&A까지 이어지며 자세한 동작은 곧 영상으로 보여드리겠습니다." |
| 08 | **05 개발 환경 & 시스템 구조** | 22초 | "Vue 3·Leaflet에서 Spring Boot 4.2로 연결되고, MySQL·Redis·SimpleVectorStore·외부 API·Spring AI/Batch를 계층별로 분리했습니다." |
| 09 | **06 화면 흐름도** | 14초 | "AI 대화 입력과 직접 설정 2트랙으로 시작합니다. 바로 오사카 실사용 시연 영상을 함께 보시겠습니다." |
| 10 | **06 시연 영상** | **4분 47초** | *(영상 재생: `assets/coldtrip-demo.mp4` — 멀티턴 7→9→10/10 → 연속 경로·항공편 → 보냉 비교 → RAG Q&A → 스냅샷·공지·현장 후기)* |
| 11 | **07 적용 패턴 & 알고리즘** | 25초 | "외부 장애 격리, 결정론 엔진·LLM 분리, 불변 스냅샷+409 낙관적 락, 변경분만 갱신하는 배치 4대 신뢰 패턴을 적용했습니다." |
| 12 | **07 핵심 알고리즘 심화** | 25초 | "뉴턴 냉각 모델로 정각·냉매 종료 시점을 모두 샘플링해 극값을 보존하고, 후기 요약은 SHA-256 해시가 바뀐 곳만 재생성합니다." |
| 13 | **08 기대 효과 & 검증 지표** | 22초 | "FE 185건·BE 255건 통과, Redis 캐시 히트 27~36ms, 프롬프트 5/8→8/8 개선, 라이브 AI 요약까지 실환경에서 검증했습니다." |
| 14 | **09 개발 후기** | 18초 | "2주간 두 명이 핵심 엔진과 외부 연동·지도/후기를 분담해 경계 조건과 장애 대응을 직접 해결했습니다." |
| 15 | **10 AI 사용 보고서 — 전략** | 15초 | "수치·판정은 Java에 고정하고, 데이터 수집·전처리 3종과 추론·설명 3종으로 역할을 명확히 분리했습니다." |
| 16 | **10 AI 보고서 ① 데이터·RAG** | 15초 | "공식 규정 5건과 해외 뉴스 20건을 벡터 저장소에 복원하고, 개인정보는 `[가림]` 처리 후 요약합니다." |
| 17 | **10 AI 보고서 ② 프롬프트** | 18초 | "일반 명사 오추출과 도착·출발 시각 혼동을 4단계 해석 규칙으로 바로잡아 동일 8건 비교 전부를 통과시켰습니다." |
| 18 | **10 AI 보고서 ③ 검증·최적화** | 12초 | "숫자·출처 검증 실패 시 안전 안내문으로 대체하고, 타임아웃·예비 모델 자동 전환으로 안정성을 확보했습니다." |
| 19 | **부록 — 요구사항 현황** | 5초 | "명세서 충족 현황은 Q&A 참고용 부록으로 두었습니다." |
| 20 | **감사합니다 · Q&A** | 5초 | "경청해 주셔서 감사합니다. 질문 있으시면 편하게 말씀해 주세요." |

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
- 평가 문서(`docs/quick-setup-prompt-evaluation.md`)의 동일 8건 사례 비교 결과입니다.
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
