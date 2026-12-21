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

## 이번 커밋 범위

W23 착수용 분석·계획 문서만. 구현은 다음 커밋부터 이 문서의 순서를 따른다.
