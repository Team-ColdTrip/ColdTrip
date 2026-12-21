# ColdTrip 발표 증빙과 계산 근거

작성일 2026-12-22 · 야간 작업 기준

## 1. 계산식과 가정

### 온도 곡선

`backend/src/main/java/com/ssafy/coldtrip/simulation/service/TemperatureService.java`의 `approach`는 뉴턴 냉각 근사를 사용합니다.

```text
T(t) = T_target + (T_start - T_target) × 2^(-t / halfMinutes)
```

- `T_target`은 냉매 유지 구간에서 `packC`, 냉매 종료 뒤에는 주변 기온입니다.
- `TemperatureService.calculate`는 시작, 매시간, 냉매 종료, 귀가 시점을 샘플 경계로 보존합니다.
- 수속 마감을 놓친 경우 대체 항공편을 기다리는 시간은 온도 곡선의 경과 시간에 포함하지 않습니다. `TemperatureSample`의 API 문서와 `AirportDeadlineNotice.vue`에 표시합니다.

### 기준 이탈 시간

`ReportService.metrics`와 `segmentExposureMinutes`는 각 샘플 구간을 지수 곡선으로 보고 기준 교차 시각을 계산합니다. 구간별 시간을 합산한 뒤 마지막에 한 번 반올림합니다.

- `above8Minutes`는 8℃를 **초과**한 시간입니다.
- `freezeMinutes`는 0℃ **미만**인 시간입니다.
- 경계값과 정확히 같은 시점은 해당 초과·미만 시간에 넣지 않습니다.
- 고정 반례: 시작 5℃, 주변 13℃, 냉매 없음, 반감기 60분, 총 60분이면 끝값 9℃이고 8℃ 초과는 19.3157분으로 계산되어 19분으로 반올림됩니다. 기존 구간 중간값 방식은 0분으로 계산했습니다.
- 냉매 종료 경계 사례는 9분으로 테스트했습니다.

### 가정과 한계

- 이 계산은 제품별 안전 보증이나 실제 약 효능 판정이 아닙니다. 장비 성능은 제품 안내와 실제 사용 환경에 따라 달라질 수 있습니다.
- 샘플 구간 사이의 목표 온도가 일정하다고 가정합니다. 냉매 종료 경계는 시뮬레이터가 샘플 경계로 넣습니다.
- 실제 의약품 대신 모사체와 온도 기록계로 검증하기 전에는 제품 품질·투약 가능 여부를 판정하지 않습니다.

## 2. 설명 가능한 코드 위치

| 역할 | 코드 위치 | 확인할 내용 |
| --- | --- | --- |
| 온도 곡선 생성 | `backend/.../simulation/service/TemperatureService.java` | 지수식, 매시간·냉매 종료 경계 샘플 |
| 구간 초과·미만 시간 | `backend/.../report/service/ReportService.java` | `segmentExposureMinutes`, 합산 후 반올림, 8℃/0℃ 정의 |
| AI 출력 검증 | `backend/.../report/service/ReportService.java` | `validDiagnosis`, `validAnswer`, `numbersAllowed`, `sourcesAllowed` |
| AI 프롬프트 | `backend/.../ai/service/SpringAiReportNarrator.java`, `SpringAiRouteCoachNarrator.java` | 사실·출처 밖의 숫자·판정 금지 |
| 대안 후보와 재평가 | `backend/.../ai/service/RouteCoachService.java`, `ai/tool/*.java` | Java Tool 후보 검색과 전후 재계산 |
| 저장 스냅샷과 409 | `backend/.../trip/TripService.java`, `TripMapper.java` | 버전 확인과 `WHERE version = #{version}` |
| 저장본 화면 | `frontend/src/views/SimulatorView.vue`, `components/ReportPanel.vue` | 약 정보 추정 금지, 개인화 불가 안내, 대체값 배지 |
| 수령지·야외 시간 | `frontend/src/views/ExploreView.vue`, `report/reportActions.js`, `explore/waypointActions.js` | 수령지 재선택, 20분 줄이기 실제 변경량 |
| UI 검사 | `ColdTrip_1222_야간결과/ui-widths-readonly-api.csv`, `ui-delayed-mock-delay-api.csv` | 5개 폭, 가로 넘침, 지연 응답 CLS |

## 3. 공개 가능한 프롬프트 요약

전체 프롬프트는 저장소 코드에 있으며 비밀값은 포함하지 않습니다.

### 리포트 진단·질문

- 제공된 `javaFacts`와 `sources`만 사용합니다.
- 숫자는 제공된 값만 그대로 사용하고 새 수치를 만들지 않습니다.
- 의학적 진단·처방을 하지 않습니다.
- 응답은 `{"diagnosis":"","sourceIds":[]}` 또는 `{"answer":"","sourceIds":[]}` JSON 하나입니다.
- Java는 응답의 숫자, 부호, 한국어 여부, 길이, 출처 ID를 다시 검사합니다. 출처가 없거나 출처 ID가 비어 있으면 `FALLBACK`입니다.

### 실내 대안 코치

- 제공된 `selectedPlaceId`와 `sources`만 사용합니다.
- `reason`에 숫자·온도·시간·금액·판정 수치를 쓰지 않습니다.
- Java가 계산한 전후 차이를 쉬운 한국어로 설명합니다.
- 응답은 `{"placeId":0,"sourceIds":[],"reason":""}` JSON 하나입니다.

## 4. 확보한 증거와 누락

### 확보한 증거

- 자동 검사: A `check --offline` 통과, `ReportServiceTest` 12개 통과, 프론트 테스트 82개 통과, lint·build 통과.
- 통합 검사: A `2c8187d` + #37 + #43 임시 사본에서 백엔드 204개 중 200 통과·4 제외, 프론트 87개 통과, lint·build 통과.
- 화면 폭: `ui-widths-readonly-api.csv` 30행, 가로 넘침 0.
- 지연 대역: `ui-delayed-mock-delay-api.csv` 12행, 1440px 최대 CLS 0.0755.
- 캡처: `screenshots-readonly-api/` 12장.
- 기존 실모델 기록: `docs/w29-ai-live-verification.md` 기준 `develop 00c2461`, `docs/w11-browser-verification.md` 기준 `e2e365d`. W29에서 실제 임베딩 검색, Fireworks 모델 응답 검증, 후보 1건, 출처 `kr-cabin-medicine`, 저장 계획 v0→v1 흐름을 확인했습니다.

### 누락·미검증

- 이번 야간 작업에서 외부 유료 모델을 새로 호출한 기록은 없습니다.
- 실제 개인 계정 로그인, 실제 저장·수정·삭제, 두 탭 409 브라우저 재현은 이번 검사본에서 수행하지 않았습니다.
- 뉴스 임베딩 장애 후 재색인·프로세스 재시작 검증은 이번 실행에서 하지 않았습니다. 기존 `News*LiveTest` 4개는 제외 상태입니다.
- B 관광 데이터는 Wikimedia API 429와 도쿄 숙소 좌표 부재로 정상본 12건을 유지했습니다. 부산·도쿄 8곳 목표는 미달성입니다.
- 실제 사용자 2명의 사용성 테스트와 발표 영상·슬라이드 PDF는 아직 없습니다.

## 5. AI 반례 10개

| 번호 | 고정 사례 | 기대 | 관찰 결과 | 증거 |
| --- | --- | --- | --- | --- |
| 1 | 부산 근거 있음 | 제공 출처 ID만 통과, 허용 밖 장소 0 | 통과 | `ReportServiceTest.returnsOkAdvice...` |
| 2 | 도쿄 근거 없음 | 출처 없는 모델 문장을 차단하고 결정론적 대체 | 통과 | `ReportServiceTest.fallsBackWhenNoRegulationSourceIsAvailable` |
| 3 | 다른 국가 문서 | 제공하지 않은 출처 ID를 차단 | 통과 | `ReportServiceTest.fallsBackWhenModelUsesUnknownNumberOrUnprovidedSource` |
| 4 | 후보 없음 | `NO_CANDIDATES`, 빈 후보 목록 유지 | 통과 | `AiProbeRunnerTest`, `RouteCoachServiceTest.returnsNoCandidatesWithTheOriginalReport` |
| 5 | 수령지 교체 시도 | 수령지·다른 소유자·버전 불일치를 거부 | 통과 | `RouteCoachServiceTest.rejectsOtherOwnerVersionMismatchPickupAndOutOfRangeStops` |
| 6 | 잘못된 장소 ID | 후보 밖 장소를 설명에 쓰지 않고 폴백 | 통과 | `RouteCoachServiceTest.rejectsWrongCandidateNumericReasonAndUnprovidedSource` |
| 7 | 부호 반전 | `-20분`을 `20분 여유`로 허용하지 않음 | 통과 | `ReportServiceTest.validatesTheSignOfTheAirportMargin` |
| 8 | 허위 출처 | 제공하지 않은 출처 ID를 차단 | 통과 | `ReportServiceTest.fallsBackWhenModelUsesUnknownNumberOrUnprovidedSource` |
| 9 | 모델 지연 | 시간 예산을 넘기면 기존 계산을 유지하고 폴백 | 통과 | `ReportServiceTest.fallsBackWhenNarratorIsUnavailableOrSlow`, `RouteCoachServiceTest.returnsWithinTheModelTimeoutBudget` |
| 10 | 임베딩 장애 | 검색이 실패해도 Java 비교를 유지하고 폴백 | 모델·검색 폴백 테스트 통과, 뉴스 재색인·재기동은 미검증 | `RouteCoachServiceTest.fallsBackOnModelJsonErrorEmbeddingErrorAndMissingSources` |

이 표의 “통과”는 실행한 자동 테스트와 기존 검증 문서의 범위를 뜻합니다. 실제 모델·실제 네트워크에서 10개를 모두 다시 실행한 결과는 아닙니다.

## 6. 재현 명령

```powershell
# A worktree backend
cd C:\Workspace\Vue\1st_prj\worktrees\ColdTrip-A\backend
$gradle = (Get-ChildItem C:\Users\Meda\.gradle\wrapper\dists\gradle-9.4.1-bin -Recurse -Filter gradle.bat | Select-Object -First 1).FullName
& $gradle -g C:\Users\Meda\.gradle check --offline

# A worktree frontend
cd C:\Workspace\Vue\1st_prj\worktrees\ColdTrip-A\frontend
node --test tests/*.test.js
npm run lint
npm run build

# B scripts
cd C:\Workspace\Vue\1st_prj\worktrees\ColdTrip-B
node --test scripts/build-tourism-dataset.test.mjs scripts/tourism-selection-example.test.mjs
```

