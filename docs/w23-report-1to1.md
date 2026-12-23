# W23 · 리포트 1:1: AI 안전 가이드·체크리스트·장비 추천

기준: `origin/develop` 00c2461. 작업 브랜치: `feat/w23-report-1to1`. 착수일: 2026-12-21.

## 목표 (WBS W23 완료 기준)

프로토타입 `ReportPage`의 AI 여정 진단(모델 설명+Java 근거), 가장 추천 보냉 장비 비교, 타임라인 편집(장소 썸네일), AI 안전 가이드·원클릭 수정, 출발 전 체크리스트, 주의 제보, 저장을 `/explore` 결과·`/simulator`에서 1:1로 제공한다. 프로토타입의 브라우저 Hive 키 모달은 서버 Spring AI(`ai-live`)로 대체하고 AI 출처·폴백 상태를 표시한다. `ai-live` 실패 시 결정론적 대체 문구를 유지하고 브라우저·테스트 검증 후 PR을 올린다.

## 프로토타입 ReportPage 구성 (`ColdTrip-Prototype/src/pages/ReportPage.tsx`)

- 상단: "{도시} 여행 맞춤 안전 리포트" 제목, 약 이름·상태·수량·수령 모드·보냉 장비 요약, `조건 다시 고르기`, `내 일정에 안전 리포트 저장하기`
- AI 평가·상태 요약 카드: `StatusStamp`, 상태 헤드라인, 예상 약 온도, AI 여정 진단(`다시 평가`), 보냉 장비 빠른 전환
  - `COOLING_GEAR_SPECS` 4종: `medical_pcm` 가장 추천, `standard_ice` 과냉각 주의, `none` 단거리만 안전, 장거리·폭염용
- `ThermalCorridorChart`와 "만약에?" 토글: 비행기 2시간 연착, 날씨 +5℃, 보안검색 40분
- 사실 카드 3종: 안전 보관 여유 시간, 8℃ 초과/동결 위험 시간, 총 이동 시간 등
- `내 이동 순서 조절하기`: 타임라인 편집(장소 썸네일, 순서 위/아래, 구간 삭제, 냉장고 보관 전환)
- `ColdTrip AI 안전 가이드`: 원클릭 안전 개선, 출발 전 꼭 챙길 체크리스트, 다녀온 여행자 주의 제보
- `궁금한 점 AI에게 물어보기`: 질문·답변 최근 4개
- `내 리포트에 장소 바로 추가하기` 모달

## 현재 구현 상태 (origin/develop 00c2461)

| 영역 | 현재 | 프로토타입과 차이 |
| --- | --- | --- |
| `/explore` 5단계 결과 | 시뮬레이션 요약(판정·공항 여유·동결/상한·면세), `TemperatureCurve`, `AirportDeadlineNotice`, 저장 | 리포트 카드·장비 비교·AI 가이드·Q&A·체크리스트·주의 제보·타임라인 편집 없음 |
| `/simulator` | 예시/저장 계획 비교, `TemperatureCurve`, `SimulationComparison`, `RouteCoach`, 저장 | 저장 계획의 `before: null` 처리 수정(PR #30). 리포트 1:1 요소는 아직 없음 |
| AI | `POST /api/v1/plans/{planId}/ai-briefings`(실내 대안 코치), 규정 RAG | 리포트 진단·안전 가이드·Q&A API 없음 |
| 장비 | 선택 UI만 존재(프론트 상수) | 서버 장비 추천·비교 없음 |
| 체크리스트·주의 제보 | 없음 | 결정론 생성 + 후기/신고 흐름 재사용 필요 |

### 이미 있는 백엔드 API

`POST /api/v1/simulations`, `/api/v1/my-trips`(CRUD), `POST /api/v1/plans/{planId}/ai-briefings`, `/api/v1/places`, `/api/v1/place-reviews`, `/api/v1/news`, `/api/auth`.

## 구현 순서

1. **계약 정리**: `SimulationResponse`에 리포트용 파생 값(안전 보관 여유, 8℃ 초과·동결 시간, 총 이동 시간 등)이 있는지 확인하고 부족하면 Java 엔진에서 계산해 추가한다. what-if 토글은 엔진 입력으로 다룰 수 있는 범위를 정한다.
2. **장비 추천**: 4종 장비 스펙을 서버 Java 결정론 규칙으로 추천·비교한다(LLM에 판정 위임 금지). 시뮬레이션 응답에 포함하거나 별도 조회 API로 제공한다.
3. **AI 리포트 진단·안전 가이드·Q&A**: Spring AI(`ai-live`)가 Java 계산과 규정 출처 안에서만 설명한다. 실패 시 결정론적 대체 문구와 폴백 상태를 내려준다. 프로토타입의 브라우저 Hive 키 모달은 만들지 않는다.
4. **체크리스트·주의 제보**: 체크리스트는 계산 결과 기반으로 결정론 생성하고, 주의 제보는 기존 `place-reviews` 흐름을 재사용할 수 있는지 확인한다.
5. **프론트 컴포넌트 분해**: `ReportHeader`, `AiDiagnosisCard`, `GearComparison`, `WhatIfToggles`, `FactCards`, `TimelineEditor`, `SafetyGuide`, `QnaPanel`, `ChecklistCard`, `CautionReports`, `AddPlaceModal`을 만들고 `/explore` 5단계와 `/simulator`에서 공유한다.
6. **검증**: 백엔드 단위·통합 테스트, 프론트 `node --test tests/*.test.js`, `npm run lint`, `npm run build`, `ai-live` 브라우저 확인·캐처.

## 구현 결과 (2026-12-21)

### 백엔드

- `POST /api/v1/reports/advice`: 시뮬레이션 요청과 약·개봉·수량·보냉 장비를 받아 서버가 `SimulateTrip`으로 다시 계산하고 Java 사실(판정, 최저·최고 온도, 공항 여유, 총 시간, 8℃ 초과·동결 시간)과 AI 진단, 출처, 장비 추천 4종, 원클릭 수정, 체크리스트를 돌려준다.
- `POST /api/v1/reports/questions`: 같은 사실·출처로 질문에 답한다.
- `ReportService`: `ReportNarrator`(`SpringAiReportNarrator`는 `ai-live`, `DisabledReportNarrator`는 기본 프로필)와 기존 `RegulationRetriever`(RAG)를 재사용한다. 10초 예산 초과, 모델 오류, 빈 응답, 허용되지 않은 출처 ID, Java 계산값·보관 조건·출처·장비 안내에 없는 숫자를 쓰면 결정론적 대체 문구와 `FALLBACK`을 반환한다.
- 모델에는 소수 1자리로 반올림한 사실을 넘기고, 모델이 쓴 모든 숫자 토큰이 허용 집합에 있어야 `OK`로 인정한다.
- `GearCatalog`: `none`·`ice`·`medical`·`tumbler` 스펙과 배지(단거리만 안전·과냉각 주의·가장 추천·장거리·폭염용)를 두고, 12시간 이상 일정은 `tumbler`를 추천한다.
- `ReportController`는 `/api/v1/reports/**`로 인증된 회원만 호출한다.

### 프론트

- `ReportPanel.vue`: 리포트 헤더, 상태·AI 진단(다시 평가, `AI 진단`·`대체 문구` 배지, 출처 링크), 온도 곡선·공항 마감 안내, 장비 4종 비교·전환, AI 안전 가이드·원클릭 수정, 출발 전 체크리스트, 내 이동 순서 조절하기(장소 썸네일·위아래·삭제), 다녀온 여행자 주의 제보, 궁금한 점 AI에게 물어보기, 일정 저장.
- `/explore` 5단계 결과를 `ReportPanel`로 교체했다. 장비 전환은 `setCooler` 뒤 재시뮬레이션, 야외 관광 시간 줄이기는 가장 긴 야외 경유지를 60분(최소 10분) 줄인 뒤 재계산, 순서 변경·삭제도 재계산한다. 저장은 기존 `SaveTrip`을 재사용한다.
- `/simulator`에도 같은 `ReportPanel`을 연결했다. 현재는 장비 비교·체크리스트·질문 답변뿐 아니라 경유지 편집과 저장도 지원하며 `RouteCoach`를 유지한다.
- 프로토타입의 브라우저 Hive 키 모달은 두지 않았다. 서버 Spring AI(`ai-live`)가 대체한다.

### 검증

- 백엔드: `./gradlew check` `BUILD SUCCESSFUL` (`ReportServiceTest` 6개 포함).
- 프론트: `node --test tests/*.test.js` 74개 통과, `npm run lint`, `npm run build` 통과.
- API(8083, `ai-live`): `/reports/advice` → `status=OK`, 예: "도쿄 왕복 일정에서 … 최고 21.1°C까지 올라가 8°C 초과 시간이 60분 … 위험(DANGER) …". 장비 추천 `medical`, 액션 `switch_gear`·`trim_outdoor`, 체크리스트 4개. `/reports/questions` → `status=OK`.
- 브라우저(5175): `/explore` 5단계에서 리포트 생성 후 장비를 의료용 보냉백으로 바꾸면 재계산 뒤 AI 진단이 "4.1~5.0도, 8도 초과 0분, 주의(CAUTION)"로 갱신됐다. "위탁 수하물로 보내도 되나요?" 질문에 `AI 답변`이 표시됐다. `/simulator?planId=8`에서도 부산 리포트와 RAG 출처가 표시됐다.
- 화면 캡처: [docs/screenshots/w23-report-explore.png](screenshots/w23-report-explore.png)

### 범위 참고

- `/simulator`의 리포트는 읽기 전용이다. 장비 전환·타임라인 편집은 `/explore`에서 한다.
- 주의 제보는 현재 도시의 리뷰 프리셋 장소에 달린 실제 후기 요약(`/api/v1/place-reviews/summary`)에서 가져오며, 후기가 없으면 빈 상태 문구를 보여준다.
- 프로토타입의 "만약에?" 토글(비행기 연착·폭염·보안 대기)은 엔진 입력 계약 확장이 필요해 이번 범위에서 제외했다.

### 2026-12-22 프로토타입 정합성 확장 (이슈 #58)

- `/simulator` 초기·실제 비교·저장 계획에도 `ReportPanel`의 개인화·경유지·편집 이벤트를 연결하고, 상단의 중복 제목·비교 폼·비교표를 제거했다.
- 저장 스냅샷은 `request`와 `personalization`을 함께 보존한다. 기존 `SimulationRequest` 단독 JSON 저장본도 읽을 수 있다.
- 경유지 `Stop`에 제목·유형·사진 URL을 추가해 저장 후에도 타임라인을 복원한다.
- `ScenarioModifiers`로 연착·폭염·보안 대기를 Java 계산에 반영한다. 실제 API 검증에서 노출 420분, 공항 여유 10분, 폭염 반영 기온 33℃를 확인했다.
- 장소 추가는 실제 장소 검색 모달을 사용하고, 장비·시간·순서·삭제·추가·what-if 변경 후 같은 요청으로 다시 계산한다.
- 1440px와 390px에서 확인했고, 모바일에서는 차트의 최소 너비를 내부 스크롤로 제한해 페이지 가로 넘침이 없다.
### 2026-12-22 저장 레이아웃·AI 표시 연결 보정

- `/simulator` 상단에 별도로 렌더링하던 `SaveTrip`을 제거하고 `ReportPanel` 하단의 기존 저장 영역만 사용한다. 볼냉 장비를 변경해 저장 가능 상태가 돼도 저장 폼이 리포트 본문 위에 삽입되지 않으므로 차트·장비 선택·질문 영역의 세로 위치가 유지된다.
- `/my-trips` 제목과 `/simulator`의 이동 링크를 `내 콜드트립 일정`으로 통일했다. 진한 배경의 버튼형 링크는 전역 링크 규칙보다 우선하는 흰색 글자 규칙을 적용했다.
- 현재 AI 표시 경로는 `ReportPanel` → `useReportAdvice` → `POST /api/v1/reports/advice` → `ReportController` → `ReportService` → `ReportNarrator`다. `ReportService`가 `SimulateTrip`으로 수치를 재계산하고 `RegulationRetriever`로 출처를 찾는다. `ai-live`에서는 `SpringAiReportNarrator`가 ChatClient로 설명을 만들고, 기본 프로필의 `DisabledReportNarrator`는 외부 모델 없이 빈 설명을 반환해 결정론적 대체 문구를 사용한다.
- `ReportPanel`은 리포트가 바뀌면 개인화가 있는 경우 진단을 다시 불러오고, 응답 `status=OK`는 `AI 진단`, `FALLBACK`은 `대체 문구`로 표시한다. 질문 응답도 같은 상태 배지를 사용한다.
### 2026-12-22 AI 근거·Q&A 후속 개선 (이슈 #68)

- AI 안전 가이드의 `사용 데이터와 판정 방식`에서 현재 도시·예상 약 온도·볼냉 장비·안전 보관 여유·공항 수속 여유와 연결된 공식 출처 수를 실제 응답 기준으로 보여준다.
- Q&A는 같은 Java 계산 결과와 공식 출처를 사용함을 표시하고, 한 줄 입력 대신 여러 줄 textarea·글자 수·독립된 전송 버튼을 제공한다. Ctrl/Cmd+Enter도 지원한다.
- 실제 모델 응답에서 `sourceIds=[]`이 반환돼 대체 문구로 전환된 로그를 확인하고, 진단·질문 프롬프트에 실제 사용한 출처 ID를 1개 이상 반환하라는 규칙을 추가했다. 출처가 없거나 허용되지 않은 ID는 기존 검증대로 FALLBACK을 유지한다.
