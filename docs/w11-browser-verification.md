# W11 브라우저 검증 기록

2026-12-21 로컬 실행 환경에서 W11의 회원 계획 조회, AI 실내 대안, Java 재평가, 규정 출처, 동선 수정 저장을 브라우저로 확인했다.

## 실행 조건

- 기준 커밋: `e2e365d`
- 프론트엔드: `http://127.0.0.1:5173`, Vite 개발 서버
- 백엔드: `http://127.0.0.1:8080`, 기본 프로필
- DB: 기존 개발 DB와 분리한 임시 MySQL에 `docker/mysql/init.sql` 적용
- 회원: 브라우저에서 가입·로그인한 검증 전용 계정
- 외부 데이터: 이 실행에서는 로컬 Stub 어댑터를 사용하므로 저장 결과에 `degradedMode=true`가 표시된다. 아래 판정과 수치는 화면·저장 흐름 검증용이며 실제 날씨·환율·경로 결과가 아니다.
- AI: 기본 프로필은 `DisabledRouteCoachNarrator`와 `CuratedRegulationRetriever`를 사용한다. 모델 설명 대신 Java 비교와 `FALLBACK` 안내를 표시하는 경로를 검증했다.

## 확인한 흐름

| 화면 | 확인 내용 |
| --- | --- |
| [개발용 예시 기준 안내](screenshots/w11-fixture-notice.png) | 질문 전에 예시가 체류 70분 기준이며 화면 입력이 반영되지 않는다는 안내를 표시한다. |
| [회원 계획 저장](screenshots/w11-saved-plan.png) | 부산 동선을 회원 계획 `v0`로 저장하고 `/my-trips`에서 다시 조회한다. |
| [저장 계획 불러오기](screenshots/w11-owned-plan.png) | `동선 수정`으로 `/simulator?planId=1`에 진입하면 배지가 `내 저장 계획 · v0`로 바뀌고 개발용 예시 안내가 사라진다. |
| [일반 질문 브리핑](screenshots/w11-briefing-fallback.png) | 실제 저장 계획으로 후보 `부산시립미술관`을 찾고 Java 전후 비교를 표시한다. 적용 가능한 출처와 모델 설명이 없으면 비교를 유지하고 `FALLBACK`으로 안내한다. |
| [대안 적용](screenshots/w11-alternative-applied.png) | 추천 장소·좌표와 체류 시간을 원본 동선에 복사하고 `/my-trips/{id}` 수정 저장 폼을 표시한다. |
| [새 버전 저장](screenshots/w11-updated-plan-v1.png) | `변경 저장` 뒤 같은 계획이 `v1`로 조회된다. |
| [공식 출처 표시](screenshots/w11-source-fallback.png) | 부산 출발 국제선·액체 의약품 질문에는 국토교통부 자료가 출처로 표시된다. 기본 프로필에서는 모델 설명을 대신해 `FALLBACK` 안내를 유지한다. |

## 실제 Google OAuth 왕복 확인

저장된 Chrome 프로필의 승인된 Google 계정으로 `http://localhost:5173/login`에서 소셜 로그인을 다시 실행했다. Google 계정 선택과 동의 화면을 거쳐 `/api/auth/social/google/callback`으로 복귀한 뒤 `/account`의 로그인된 화면과 `로그아웃` 버튼을 확인했다. 같은 브라우저 세션에서 `/simulator`로 이동해 `부산 실내 대안 검증` 계획을 `v0`로 저장하고, `/my-trips`의 `동선 수정`에서 실제 저장 계획을 다시 열었다.

실제 OAuth 세션에서 확인한 화면은 다음과 같다.

| 화면 | 확인 내용 |
| --- | --- |
| [저장 계획으로 실내 대안 조회](screenshots/w11-oauth-route-coach.png) | `내 저장 계획 · 부산 실내 대안 검증 · v0` 배지, `부산시립미술관` 후보, Java 재평가 표, 실내 체류 온도 미반영 안내와 대안 적용 버튼을 확인했다. |
| [대안 적용 후 v1 저장](screenshots/w11-oauth-saved-v1.png) | `변경 저장` 뒤 `/my-trips?tripId=2`에서 같은 계획이 `v1`로 조회되고 저장 당시 판정·온도 곡선·버전이 표시됐다. |

OAuth 콜백 주소와 로그인 시작 주소는 모두 `localhost:5173`을 사용해야 한다. `127.0.0.1:5173`에서 시작하면 서버가 만든 OAuth 세션 쿠키가 `localhost` 콜백에 전달되지 않아 `social=failed`가 된다.

## DB 반영 확인

브라우저에서 대안을 적용하고 저장한 뒤 임시 MySQL의 `saved_trip`을 조회했다.

| id | version | 변경 후 장소 번호 | 변경 후 위도 | 변경 전 위도 |
| --- | ---: | ---: | ---: | ---: |
| 1 | 1 | 4 (`부산시립미술관`) | 35.1666 | 35.1587 |

같은 행의 `input_snapshot`에 변경 전 동선과 변경 후 동선이 함께 보존됐으며 `version`이 `0`에서 `1`로 증가했다. 이로써 후보 비교가 화면 표시에만 머물지 않고 회원 소유 계획의 새 버전으로 저장되는 것을 확인했다.

## 검증 범위

- 기본 프로필의 실제 회원 계획 조회·대안 적용·수정 저장·`FALLBACK` 경로를 브라우저와 DB에서 확인했다.
- `ai-live`의 실제 임베딩·벡터 검색·모델 설명은 자동 테스트와 기존 이슈 기록으로 검증됐다. 이번 실행 환경에는 별도 `GMS_API_KEY`·`GMS_BASE_URL`이 없고, 외부 API로 합성 계획과 질문을 전송하는 데 대한 승인도 없어 브라우저에서 다시 실행하지 않았다.
- 실제 Google OAuth는 계정 선택, 동의, 콜백, 로그인된 `/account` 복귀와 이후 회원 계획 저장·수정까지 한 브라우저 세션에서 확인했다.

## 리뷰 반영 확인

- 실내 체류 온도 미반영: `RouteCoach.vue`의 결과 영역에 실내 체류 온도는 계산에 반영되지 않으며 총 노출 시간이 같으면 온도 곡선이 같을 수 있다는 안내를 추가했다. `w11-source-fallback.png`에서 확인한다.
- 개발용 예시 기준: `RouteCoach.vue`의 질문 폼 위에 체류 70분 기준이며 화면 입력이 질문에 반영되지 않는다는 안내와 저장 계획 이동 링크를 추가했다. 실제 저장 계획에서는 배지가 `내 저장 계획`으로 바뀌고 이 안내가 사라진다. `w11-fixture-notice.png`, `w11-owned-plan.png`에서 확인한다.

## 재현 명령

백엔드는 프로젝트 루트의 로컬 `.env`를 읽고 `backend`에서 실행한다.

```powershell
.\gradlew.bat check --offline
.\gradlew.bat bootRun --offline
```

프론트엔드는 `frontend`에서 실행한다. OAuth를 확인할 때는 시작 주소와 승인된 콜백 주소 모두 `http://localhost:5173`을 사용한다.

```powershell
npm ci
npm run lint
npm run build
node --test tests/*.test.js
npm run dev -- --host 127.0.0.1
```
