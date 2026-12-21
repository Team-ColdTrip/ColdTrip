# W28 Redis·외부 실데이터 활성화 검증 기록

- 브랜치: `feat/w28-external-redis`
- 실행: `COLDTRIP_EXTERNAL_ENABLED=true`, `SERVER_PORT=8081`, `./gradlew --offline bootRun`
- 검증 일시: 2026-12-21 (로컬, Redis `coldtrip-redis-1`, MySQL `coldtrip`)

## 1. 실호출 확인 (Open-Meteo / Frankfurter / OSRM)

`POST /api/v1/simulations` (TOKYO, 다중 경유지, additionalJpy 포함) 호출 후 Redis 키 생성 확인 — 세 공급자 모두 실호출 성공.

| 공급자 | 캐시 키 | 관측 TTL | 기대 TTL | 결과 |
|---|---|---|---|---|
| OSRM (경로) | `coldtrip:route:*` (3개 구간) | 86320s | 24h (86400s) | ✅ |
| Frankfurter (환율) | `coldtrip:exchange:JPY:USD` | ~10782s | 3h (10800s) | ✅ |
| Open-Meteo (기온) | `coldtrip:weather:TOKYO:2026-12-22` | ~3581s | 1h (3600s) | ✅ |

※ Frankfurter는 `api.frankfurter.app` → `api.frankfurter.dev` 301 리다이렉트가 있으나 RestClient가 따라가 정상 동작. 코드 수정 불필요.

## 2. TTL 히트 / 만료 / 장애 폴백

| 시나리오 | 방법 | 결과 |
|---|---|---|
| 캐시 히트 | 동일 요청 2회차 | 1.8s 응답, `degradedMode=false`, TTL 감소폭만큼만 경과 ✅ |
| 캐시 만료 | `EXPIRE coldtrip:weather:... 1` 후 재호출 | 재조회 후 TTL 3600으로 재생성 ✅ |
| 장애 폴백 (경로) | 최초 호출 시 OSRM 예산 초과 | WARN `provider=ROUTE, reason=TimeoutException`, `degradedMode=true` ✅ |
| 장애 폴백 (기온) | Open-Meteo 간헐적 지연(>1.5s) | WARN `provider=WEATHER, reason=TimeoutException`, `degradedMode=true`, 다음 호출 정상 복구 ✅ |

- 폴백 시 대체값으로 판정 계속, 응답에 `degradedMode=true` 표시됨.
- Open-Meteo 실응답이 ~1초대라 호출당 1.5초 타임아웃 부근에서 간헐적 타임아웃 발생 가능 — 폴백이 정상 동작하는 것이며 버그 아님.

## 3. 장지형 인계

- **W09 재검증**: `COLDTRIP_EXTERNAL_ENABLED=true` 상태에서 위 요청으로 재현 가능. 외부 장애 시에도 `degradedMode=true`로 응답이 오는지 함께 확인.
- **W27 날씨 표시**: 기온 데이터는 `coldtrip:weather:{CITY}:{yyyy-MM-dd}` 키, TTL 1h. `degradedMode=true`면 대체(폴백) 데이터이므로 화면에 구분 표시 권장.
- 재현 명령: `SERVER_PORT=8081 COLDTRIP_EXTERNAL_ENABLED=true ./gradlew --offline bootRun`
- 로그 근거: `/tmp/coldtrip-w28-boot.log`의 `ExternalCallGuard` WARN 라인.
