# ColdTrip 4분 발표·시연 대본

작성일 2026-12-22 · 대상 12/22 통합 리허설, 12/23 발표·시연 영상

한 줄 메시지: 냉장 의약품 여행에서 판정과 숫자는 Java가 계산하고, AI는 근거 안에서 설명하며, 장애가 나도 저장된 결과와 다음 행동이 남습니다.

## 장면 1 · 0:00~0:55 도쿄 체류 25분 차이

- 화면: `/simulator` 도쿄 예시 일정
- 조작: 기존 60분을 35분으로 바꾸고 `변경 전후 비교`를 누릅니다.
- 예상 결과: 공항 여유와 약을 휴대하는 시간이 25분 늘어납니다. 냉매 유지 시간 안의 입력이면 약 온도는 5.0℃로 같게 계산됩니다. 체류 시간을 줄이면 공항에는 여유가 생기지만 약을 더 오래 들고 다녀야 한다는 점을 먼저 설명합니다.
- 온도 곡선이 달라지는 사례: 냉매가 도중에 끝나는 별도 입력에서만 곡선이 상승합니다. 예시 화면의 곡선을 모든 입력의 결과로 설명하지 않습니다.
- 대사: “수령지에서 25분 일찍 나오면 공항 수속에는 여유가 생깁니다. 그만큼 약을 더 오래 들고 있어야 합니다. 콜드트립은 두 시간을 함께 보여 주고, 냉매가 충분하면 온도가 그대로인 이유도 설명합니다.”
- 검증 캡처: `docs/screenshots/w09-simulator.png` (기존 60→10 예시), `screenshots-readonly-api/1440-compare.png`, `screenshots-readonly-api/390-compare.png`
- 실패 시 대체 장면: 비교 버튼이 응답하지 않으면 `w09-simulator.png`와 아래 계산 코드 위치를 보여 주고, “실시간 비교는 저장된 계획을 불러온 뒤 다시 시도합니다”라고 안내합니다.
- 코드 위치: `frontend/src/views/SimulatorView.vue`, `frontend/src/simulator/useSimulator.js`, `backend/src/main/java/com/ssafy/coldtrip/simulation/service/TemperatureService.java`

## 장면 2 · 0:55~1:45 저장본과 두 탭 409 복구

- 화면: `/simulator` 저장 → `/my-trips` 목록·상세
- 조작: 비교 결과를 저장하고 `내 일정`에서 같은 계획을 엽니다. 두 탭에서 같은 버전을 연 뒤 A 탭에서 제목을 바꾸고, B 탭에서 오래된 버전으로 삭제 또는 저장을 시도합니다.
- 예상 결과: 먼저 저장한 탭은 v0→v1이 됩니다. 늦은 탭은 409를 받고 “다른 화면에서 먼저 수정했어요. 최신 계획을 다시 불러와 주세요”라는 안내를 봅니다. `최신 버전 불러오기` 뒤 다시 시도하면 v1 위에서 처리됩니다.
- 대사: “저장 결과는 그 순간의 판정과 온도 곡선을 보관합니다. 두 탭이 동시에 고치면 오래된 버전을 409로 막고, 최신 버전을 다시 읽은 뒤 이어서 처리하게 합니다.”
- 검증 캡처: `docs/screenshots/w11-saved-plan.png`, `docs/screenshots/w11-updated-plan-v1.png`, `docs/screenshots/w11-oauth-saved-v1.png`
- 검증 범위: 자동 테스트 `frontend/tests/trips.test.js`의 409 재조회·수정·삭제 시나리오는 통과했습니다. 실제 브라우저 두 탭 409는 기존 W11 문서에 기록된 범위이며, 이번 야간 검사에서 새로 실행하지 않았습니다.
- 실패 시 대체 장면: 두 탭을 열 수 없으면 저장본 상세 화면과 `TripService`의 버전 검증 코드, 409 오류 문구를 보여 줍니다.
- 코드 위치: `backend/src/main/java/com/ssafy/coldtrip/trip/TripService.java`, `backend/src/main/java/com/ssafy/coldtrip/trip/TripMapper.java`, `frontend/src/simulator/useTrips.js`, `frontend/src/views/MyTripsView.vue`

## 장면 3 · 1:45~3:05 부산 실내 대안과 출처

- 화면: `/simulator` 부산 실내 대안 → AI 실내 대안 코치
- 조작: 저장한 부산 계획에서 `실내 대안 찾기`를 누르고 후보 장소, Java 재평가 표, 출처 링크를 확인합니다. 대안을 적용한 뒤 `변경 저장`을 누릅니다.
- 예상 결과: 후보는 Java Tool이 같은 도시·실내 조건으로 찾고, Java가 변경 전후를 다시 계산합니다. 모델은 후보 ID와 검색된 출처 안에서 설명만 작성합니다. 출처가 없으면 비교표는 유지하고 설명은 `FALLBACK`으로 내려갑니다. 실내 체류는 총 노출 시간이 같으면 온도 곡선이 같을 수 있다는 안내를 함께 보여 줍니다.
- 대사: “AI가 장소를 지어내거나 판정을 바꾸지 않습니다. 후보 검색과 재계산은 Java가 하고, 모델은 근거 안의 설명만 맡습니다. 출처가 없으면 비교 결과를 유지한 채 확인이 필요하다고 안내합니다.”
- 검증 캡처: `docs/screenshots/w11-alternative-applied.png`, `docs/screenshots/w11-briefing-fallback.png`, `docs/screenshots/w11-source-fallback.png`, `docs/screenshots/w29-ai-live-briefing.png`
- 실모델 기록: `docs/w29-ai-live-verification.md`의 기준 `develop 00c2461`, `docs/w11-browser-verification.md`의 기준 `e2e365d`. 이번 야간 검사에서는 외부 유료 모델을 새로 호출하지 않았습니다.
- 실패 시 대체 장면: 모델 호출이 실패하면 `w11-briefing-fallback.png`와 `w11-source-fallback.png`를 보여 주고, Java 비교표가 남는 점을 설명합니다.
- 코드 위치: `backend/src/main/java/com/ssafy/coldtrip/ai/service/RouteCoachService.java`, `backend/src/main/java/com/ssafy/coldtrip/ai/tool/SearchAlternativePlacesTool.java`, `backend/src/main/java/com/ssafy/coldtrip/ai/tool/ReevaluateColdChainRouteTool.java`, `frontend/src/components/RouteCoach.vue`

## 장면 4 · 3:05~4:00 장애 때 남는 정보

- 화면: `/simulator` 또는 `/explore` 리포트, `/my-trips` 상세
- 조작: 대체값 배지, 저장본 `UNKNOWN`·`STALE` 상태, AI `대체 문구` 배지를 차례로 보여 줍니다.
- 예상 결과: `degradedMode`는 AI 응답과 별개로 표시됩니다. 저장본은 `CURRENT`, `STALE`, `UNKNOWN`으로 나뉘고, AI가 실패하면 판정·온도 곡선·비교표·출처는 남으며 설명만 결정론적 문구로 바뀝니다.
- 대사: “장애가 나도 모든 정보를 숨기지 않습니다. 대체값을 썼다는 사실, 다시 확인해야 하는 상태, AI 대신 남는 계산 결과와 다음 행동을 함께 보여 줍니다.”
- 검증 캡처: `docs/screenshots/w11-briefing-fallback.png`, `docs/screenshots/w11-source-fallback.png`, `screenshots-readonly-api/390-compare.png`
- 실패 시 대체 장면: 장애 화면을 재현하지 못하면 자동 테스트 결과와 `ReportPanel`의 대체값 배지 코드를 보여 줍니다.
- 코드 위치: `frontend/src/components/ReportPanel.vue`, `frontend/src/views/MyTripsView.vue`, `backend/src/main/java/com/ssafy/coldtrip/report/service/ReportService.java`

## 발표 슬라이드 구성

1. 문제: 냉장 의약품 여행에서 놓치기 쉬운 온도 이탈
2. 해결: 판정은 Java, 설명은 AI, 장애 때도 남는 정보
3. 장면 1: 체류 시간 25분 차이와 냉매 유지 시간
4. 장면 2: 저장 스냅샷과 409 복구
5. 장면 3: 부산 실내 대안과 출처
6. 장면 4: 장애 때 남는 정보와 한계
7. 구조: Java 엔진, 외부 데이터, Redis, AI, 폴백
8. 범위: F12 포함, F13·F14 제외, 공유게시판·what-if 토글 후속 과제
9. 검증: 통과한 자동 검사와 미검증 항목을 분리한 표
