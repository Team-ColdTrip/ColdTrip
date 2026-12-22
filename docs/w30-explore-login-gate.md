# W30 · 여행 안전 체크 로그인 게이트 개선

## 동작

1. 로그인 상태에서 `내 맞춤 안전 리포트 보기`를 누르면 기존처럼 즉시 리포트를 계산한다.
2. 비로그인 상태에서 누르면 현재 여행 입력(도시·모드·약·보냉 장비·동선)과 5단계 상태를 `sessionStorage`에 저장하고 로그인 화면으로 이동한다.
3. 로그인·회원가입 완료 후 `tripReturn`으로 `/explore`에 복귀하면 저장한 입력을 Pinia store에 복원하고 리포트를 자동 계산한다.
4. 로그인 화면에는 `로그인하면 작성한 여행 정보로 안전 리포트를 바로 만들어 드려요.` 안내를 표시한다.

## 저장 키

- `coldtrip.explorePendingReport`
- 성공적으로 리포트를 계산하면 초안을 삭제한다.

## 변경 파일

- `frontend/src/explore/exploreDraft.js`
- `frontend/src/views/ExploreView.vue`
- `frontend/src/auth/EmailAuthView.vue`
- `frontend/tests/exploreLoginGate.test.js`
