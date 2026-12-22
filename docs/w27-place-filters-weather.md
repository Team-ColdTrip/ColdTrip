# W27 · TourAPI 유형 필터·실제 날씨 표시

## API

### `GET /api/v1/places/weather?city=TOKYO&date=2026-12-22`

- 지원 도시: `BUSAN`, `FUKUOKA`, `TOKYO`, `OSAKA`, `BANGKOK`, `PARIS`
- 응답: `cityCode`, `date`, `temperatureCelsius`, `degradedMode`
- 외부 조회 실패 시 `ExternalDataPort`의 대체 기온과 `degradedMode=true` 반환

### `GET /api/v1/places?city=...&contentType=12&q=...`

- TourAPI contentType 필터: 관광지 12, 문화시설 14, 공연 15, 여행코스 25, 쇼핑 38, 숙박 32, 음식점 39
- 응답 항목에 `contentType`을 포함해 프론트 필터와 일치시킨다.

### `POST /api/v1/simulations`

- `SimulationResponse.weather`에 계산에 사용한 `temperatureCelsius`와 `degradedMode`를 포함한다.

## 화면

- `/explore` 1단계 도시 카드: 예시 기온 제거, 백엔드 예보·대체값 표시
- `/explore` 장소 검색: TourAPI contentType 필터 연결
- `/explore`·`/simulator` 리포트: 계산에 사용한 현지 최고기온과 대체값 안내
