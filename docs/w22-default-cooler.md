# W22 · 로그인 기본 보냉 키트 설정

> ⚿ 폐기됨(2026-12-23): `내 정보`의 기본 보냉 키트 설정과 관련 코드(`coolerPreference.js`, `applyCoolerPreference`, `coolerTouched`)를 모두 제거했습니다. 아래 내용은 기록용입니다.

## 범위

README·DEV_ROADMAP의 "로그인 및 기본 보냉 장비 설정"과 구현을 맞춘다.

- 로그인·회원가입 화면에서 `기본 보냉 키트`를 선택할 수 있다(기본값 `ice`).
  - 이메일을 입력하면 그 계정에 저장된 기본 보냉 키트를 불러온다.
  - 로그인/회원가입 성공 시 선택한 값을 그 이메일의 기본값으로 저장한다.
- `내 정보`(`/account`)에서 로그인 사용자의 기본 보냉 키트를 변경·저장할 수 있다.
- `여행 안전 체크`(`/explore`)는 로그인 사용자의 기본 보냉 키트를 초기값으로 적용한다.
  - 사용자가 직접 보냉 키트를 바꾼 뒤에는 덮어쓰지 않는다(`coolerTouched`).
  - 로그인 리다이렉트로 복원한 초안(`restoreExploreDraft`)이 있으면 덮어쓰지 않는다.
- 저장은 브라우저 `localStorage`에 이메일별로 보관한다(`coldtrip.cooler.<email>`). 백엔드·DB 변경 없음.

## 변경 파일

- `frontend/src/explore/coolers.js` (신규) — 보냉 키트 목록을 이미지 의존성 없는 모듈로 분리, `prototypeOptions.js`에서 재노출
- `frontend/src/explore/coolerPreference.js` (신규) — 이메일별 기본 보냉 키트 읽기·저장
- `frontend/src/auth/EmailAuthView.vue` — 로그인·회원가입 폼의 `기본 보냉 키트` 선택과 저장
- `frontend/src/auth/AccountView.vue` — `내 정보`의 `기본 보냉 키트` 섹션
- `frontend/src/explore/useExplorePlan.js` — `coolerTouched`, `applyCoolerPreference`
- `frontend/src/views/ExploreView.vue` — 로그인 사용자 기본 보냉 키트 적용
- `frontend/src/auth/auth.css` — `select` 폼 스타일
- `frontend/tests/coolerPreference.test.js` (신규), `frontend/tests/exploreState.test.js` — 테스트

## 검증

- `node --test tests/*.test.js`
- `npm run lint`
- `npm run build`
