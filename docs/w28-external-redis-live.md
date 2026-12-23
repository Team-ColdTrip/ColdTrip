# W28 · 실환경 활성화: Redis TTL·외부 실데이터·W09 재검증

기준: `origin/develop` 5bb5b05. 작업 브랜치: `feat/w28-external-redis-live`. 검증일: 2026-12-21 (KST).

## 실행 조건

- `.env`: `COLDTRIP_EXTERNAL_ENABLED=true`, `REDIS_PORT=16379`, `MYSQL_PORT=3306`
- Redis 7.4는 `docker-compose.yml`의 `127.0.0.1:${REDIS_PORT}:6379` 매핑으로 16379에서 대기한다(컨테이너 `coldtrip-redis-1`).
- 백엔드는 기본 프로필로 실행했다: `./gradlew bootRun --args='--server.port=8084'` (8082·8083은 다른 세션 사용 중이라 8084를 사용).
- 외부 공급자는 키 없이 호출한다. Open-Meteo `https://api.open-meteo.com`, Frankfurter `https://api.frankfurter.app`, OSRM `https://router.project-osrm.org`.

## 실데이터 호출 확인

`POST /api/v1/simulations`에 도쿄 예시 요청(2026-12-16 출발, `packMinutes=30`)을 JWT로 호출했다.

| 호출 | 시간 | `degradedMode` | 관측값 |
| --- | --- | --- | --- |
| 1차(콜드) | 3,067ms | `true` | Redis 100ms 캐시 타임아웃 + ROUTE 예산 소진으로 대체값. `arrivalAt=11:00:00`, `airportMarginMin=60` |
| 2차 | 1,360ms | `false` | `arrivalAt=10:39:00`, `airportMarginMin=81`, `maxTempC=8.0467` |
| 3차 | 27ms | `false` | 캐시 히트, 2차와 동일 |

- `maxTempC=8.0467`은 Open-Meteo가 돌려준 도쿄 2026-12-16 일 최고 8.4℃를 외기온으로 계산한 값이다. 스텁(28℃)이면 같은 요청에서 `25.61`이 나온다.
- `arrivalAt=10:39:00`은 OSRM 경로 4분 + 체류 10분 + 25분이다. 스텁(20분 고정)이면 11:00:00이 된다.

## Redis TTL 실측 (16379)

| 키 | 값 | TTL(초) | 정책 |
| --- | --- | --- | --- |
| `coldtrip:route:35.68000:139.76000:35.67000:139.77000` | `4` | 86,274 | 24시간 |
| `coldtrip:route:35.67000:139.77000:35.55000:139.78000` | `25` | 86,274 | 24시간 |
| `coldtrip:weather:TOKYO:2026-12-16` | `8.4` | 3,473 | 1시간 |
| `coldtrip:exchange:JPY:USD` | `0.00619195` | 10,673 | 3시간 |

- TTL은 조회(히트)로 갱신되지 않고 감소한다. `86,274 → 86,120 → 85,974`처럼 줄었다.
- 웜 상태의 호출은 19~36ms로 끝났다.

## 만료 실측

1. `EXPIRE`로 weather·exchange·route 키의 TTL을 2초로 줄였다.
2. 3초 뒤 `EXISTS`가 모두 `0`임을 확인했다.
3. 다음 시뮬레이션 호출: 2,723ms, `degradedMode=false` — 만료된 값을 다시 조회해 채웠다.
4. 재설정된 TTL: weather `3,598`(1h), exchange `10,799`(3h), route `86,399`(24h).
5. 그다음 호출: 36ms (다시 캐시 히트).

## 장애 폴백 실측

### 외부 공급자 장애

날씨 공급자 주소를 죽은 주소로 바꾼 인스턴스(8085, `COLDTRIP_EXTERNAL_WEATHER_BASE_URL=http://127.0.0.1:9`)에 캐시가 없는 날짜(2026-12-15)로 호출했다.

- 1차: 2,509ms, `degradedMode=true`, `maxTempC=25.61`(대체 외기온 28℃), 로그 `provider=WEATHER, reason=ExecutionException`
- 2차: 79ms, `degradedMode=true` — 실패한 공급자는 대체값을 계속 사용하고 캐시에 쓰지 않았다.
- exchange·route는 정상 캐시값을 그대로 사용했다.

### Redis 장애

Redis 포트를 존재하지 않는 16380으로 지정한 인스턴스(8086)에 캐시가 없는 날짜(2026-12-14)로 호출했다.

- 로그: `현재 요청에서 Redis 접근을 건너뜁니다. reason=TimeoutException` → `reason=ExecutionException`
- 1차: 3,144ms, `degradedMode=true` (콜드 스타트 + 예산 소진)
- 2차: 1,792ms, `degradedMode=false`, `maxTempC=8.3155`, `arrivalAt=10:39:00`
- 3차: 1,759ms, `degradedMode=false`
- Redis가 없어도 원격 공급자 조회로 정상 계산을 이어 갔다.

## W09 CURRENT/STALE/UNKNOWN·409 재검증 (8084)

| 단계 | 요청 | 결과 |
| --- | --- | --- |
| 저장 | `POST /api/v1/my-trips` (도쿄, 2026-12-16, `packMinutes=30`) | 201, id 9, v0, `status=CURRENT`, `degradedMode=false`, `maxTempC=8.0467` |
| 재조회 | `GET /api/v1/my-trips/9` | 200, `status=CURRENT` |
| 조건 변경 | Redis `coldtrip:weather:TOKYO:2026-12-16`을 `20.0`으로 임시 변경 | — |
| 재확인 | `GET /api/v1/my-trips/9` | 200, `status=STALE` |
| 복구 | 변경한 weather 키 삭제 후 재조회 | 200, `status=CURRENT` (324ms, Open-Meteo 8.4 재조회) |
| 버전 불일치 | `PATCH /api/v1/my-trips/9` (`version=999`) | 409, `ERR_OPTIMISTIC_LOCK_CONFLICT` |
| 정상 수정 | `PATCH /api/v1/my-trips/9` (`version=0`) | 200, `version=1`, `status=CURRENT` |
| 두 번째 탭 | 같은 `version=0`으로 다시 `PATCH` | 409, `ERR_OPTIMISTIC_LOCK_CONFLICT` |
| 오래된 삭제 | `DELETE /api/v1/my-trips/9?version=0` | 409, `ERR_OPTIMISTIC_LOCK_CONFLICT` |
| 장애 저장 | 8085(날씨 장애)에서 2026-12-15로 `POST /api/v1/my-trips` | 201, id 10, `status=UNKNOWN`, `degradedMode=true` |
| 장애 계획 조회 | 8084에서 `GET /api/v1/my-trips/10` | 200, `status=UNKNOWN` |
| 정리 | `DELETE /api/v1/my-trips/9?version=1` | 204 |

- 상태 판정은 `TripDto.Result.compare`를 따랐다. 저장·최신 계산 중 하나라도 `degradedMode=true`이면 `UNKNOWN`, 기온·환율·리포트가 같으면 `CURRENT`, 다르면 `STALE`이다.
- 409 코드는 `ERR_OPTIMISTIC_LOCK_CONFLICT`다.

## 화면 확인

5176 Vite 개발 서버를 `COLDTRIP_BACKEND_URL=http://127.0.0.1:8084`로 띄우고 `/my-trips`에서 한 계정의 세 계획을 확인했다.

- `도쿄 최신 확인 일정`: `최신 조건과 일치` — "지금 다시 계산해도 같은 조건이에요"
- `도쿄 재확인 필요 일정`: `재확인 필요` — "날씨나 조건이 바뀌었어요", `같은 일정으로 다시 확인` 버튼
- `도쿄 확인 불가 일정`: `재확인 필요` — "최신 조건을 확인할 수 없어요"

화면 캡처: [current](screenshots/w28-my-trips-current.png) · [stale](screenshots/w28-my-trips-stale.png) · [unknown](screenshots/w28-my-trips-unknown.png)

## 검증 명령

- `./gradlew check` → `BUILD SUCCESSFUL` (32초)

## 재현 절차

1. `.env`에 `COLDTRIP_EXTERNAL_ENABLED=true`, `REDIS_PORT=16379`을 설정하고 MySQL·Redis 컨테이너를 띄운다.
2. `cd backend && ./gradlew bootRun --args='--server.port=8084'`로 실행한다.
3. 회원가입·로그인 후 `POST /api/v1/simulations` 또는 화면 `/simulator`로 시뮬레이션을 요청한다.
4. Redis 16379에서 `KEYS coldtrip:*`, `TTL <key>`, `GET <key>`로 캐시를 확인한다.
5. `/my-trips`에서 저장 계획을 다시 조회해 `CURRENT`/`STALE`/`UNKNOWN` 배지를 확인한다.

## 참고

- 서버 기동 후 첫 요청은 Redis 첫 연결(Lettuce)이 100ms 캐시 타임아웃을 넘어 `degradedMode=true`로 폴백할 수 있다. 두 번째 요청부터는 정상 캐시를 사용한다(설계된 폴백 경로).
- STALE 검증을 위해 Redis weather 키를 임시로 `20.0`으로 바꿨고, 검증 후 삭제해 실제 값으로 복구했다. DB의 저장 스냅샷은 바꾸지 않았다.
- 이번 검증은 문서·캡처만 추가했으며 제품 코드는 바꾸지 않았다.
