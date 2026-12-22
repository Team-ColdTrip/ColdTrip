# W40 · 내 일정 UNKNOWN 상시 표시 조사와 해소

## 원인

로컬 `.env`에 `COLDTRIP_EXTERNAL_ENABLED`가 없어 기본값 `false`를 사용했다. 날씨·경로·환율은 Stub 대체값으로 계산되고, `TripDto.Result.compare`는 저장 또는 최신 결과가 `degradedMode`이면 `UNKNOWN`을 반환한다. 따라서 `다시 확인`을 눌러도 같은 대체값이 반복돼 UNKNOWN이 유지됐다.

## 적용

로컬 기본 체크아웃과 현재 작업 체크아웃의 `.env`에만 `COLDTRIP_EXTERNAL_ENABLED=true`를 설정했다. `.env`는 커밋하지 않는다. 기존 UNKNOWN 상태 자체는 외부 장애 시 필요한 폴 back이므로 코드에서 제거하지 않았다.

## 실제 검증

- `GET /api/v1/places/weather?city=TOKYO&date=2026-12-22`가 대체 28℃ 대신 실제 9.9℃, `degradedMode=false`를 반환했다.
- 로컬 임시 회원으로 실제 외부 날씨·환율·경로를 사용하는 일정을 저장하고 재조회했다.
- 응답은 HTTP 200, `status=CURRENT`, `degradedMode=false`였다.
- 검증 후 저장 일정과 회원을 삭제하고 잔여 0건을 확인했다.

외부 제공자가 다시 실패하면 저장 결과는 그대로 유지하고 UNKNOWN과 재확인 동작을 사용한다.
