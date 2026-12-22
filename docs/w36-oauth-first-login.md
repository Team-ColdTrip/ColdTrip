# W36 · OAuth 첫 로그인·다중 탭 보완

## 원인

기존 구현은 세션의 단일 `PENDING_LOGIN`에만 state를 보관했다. 다른 탭에서 새 로그인을 시작하면 기존 state가 덮어써져 첫 번째 요청이 실패할 수 있다. 서버 재시작·세션 만료도 같은 일반 오류 화면으로 이동했다.

## 수정

- 세션에 state별 `PendingLogin`을 LinkedHashMap으로 보관하고 최대 5개만 유지한다.
- 콜백에서는 사용한 state만 제거하므로 다른 탭의 요청은 남는다.
- PKCE verifier·제공자·발급 시각은 각 state에 그대로 연결한다.
- 잘못되었거나 만료된 요청은 `/login?social=expired`로 이동하고, 사용자에게 같은 브라우저에서 다시 시도하도록 안내한다.
- 기존 CSRF·state 검증과 1회용 exchange code는 유지한다.

## 검증

`AccountFlowTest`에 두 탭이 연속으로 로그인을 시작하고 두 콜백이 모두 exchange 코드를 받는 회귀 테스트를 추가했다. 잘못된 state·반복 콜백·기존 exchange 검증도 유지했다. `./gradlew check`가 성공했다.
