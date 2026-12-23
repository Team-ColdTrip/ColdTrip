# W51 · 장소 검색 속도·정확도 개선

여행지·시각 화면과 지도·동선의 **장소 검색**(`/api/v1/places`, `/api/v1/places/autocomplete`)을 대상으로 한다.

## 1. 측정 기준선 (2026-12-23, 로컬 8080)

| 요청 | 응답 시간 |
| --- | --- |
| `/places?q=해운대` (도시 미지정) | 1.88s → 반복 0.72~0.83s |
| `/places?q=도톤보리` | 1.09s |
| `/places?q=에펠탑` | 1.01s |
| `/places?q=오사카 난바` | 1.76s, 결과 0건 |
| `/places?city=BUSAN&contentType=12&q=해운대` | 0.14s |
| `/places/autocomplete?q=오사카` | 0.45s (좌표 포함 0.17s) |
| `/places/autocomplete?q=오사카 난바&lat=34.6937&lng=135.5023` | 0.37s, 1건(`Namba`) |

## 2. 원인

### 속도

1. `frontend/src/api/places.js`의 `searchPlaces()`가 검색 1회마다 **국내(`/places`)와 해외(`/places/autocomplete`)를 항상 동시에** 호출한다.
   - 부산 검색에도 Google Places를, 도쿄 검색에도 TourAPI를 호출한다.
   - 도쿄 검색 시 `/places?q=오사카`는 부산·대전의 상호 "오사카"를 2건 돌려준다(클라이언트 `inCity` 필터로 버려짐).
2. `/places` 호출에 **`city` 파라미터를 보내지 않는다**. TourAPI `searchKeyword2`가 전국을 검색한 뒤 프론트 `inCity()`가 100km 반경으로 걸러낸다.
3. 백엔드 provider 체인이 직렬이다.
   - `local()`: TourAPI(5s) → 정확 일치 없으면 Geoapify `searchDomestic`(5s) → "역"이면 `findRailwaysNear`(5s)
   - `worldwide()`: Google Places(8s) → 비면 Geoapify(5s) → 한글이면 Wikipedia(2s×2) → `searchNear`(5s) → `geocodeNear`(5s)
4. 검색 결과 **캐시가 없다**. Redis는 경로·환율·기온(`CachedExternalDataAdapter`)에만 쓴다.
5. 타임아웃이 길다(Google 8s, TourAPI·Geoapify 5s, Wikipedia 2s). 프론트 15s.
6. 결과 후 `/places/photos`(Geoapify 상세 + Wikimedia)가 추가로 나간다.

### 정확도 — "오사카 난바"

1. `/places/autocomplete?q=오사카 난바&lat=34.6937&lng=135.5023` → Google Places가 1건 반환. **제목이 `Namba`(영문)** 이고 주소는 `Namba, Chuo Ward, Osaka, 542-0076 일본`.
2. `frontend/src/explore/routeCandidates.js`의 `rankPlaces()`는 `normalize(title).includes(normalize(query))`만 본다.
   - `namba`에는 `오사카난바`도 `난바`도 없다 → 후보 0건.
3. `findRoutePlaces()`는 도시 접두사(`오사카 `)를 떼고 `난바`로 한 번 더 검색하지만 결과는 같은 `Namba` → 여전히 0건.
4. → AI 정리 화면의 출발지 행이 `선택 필요`로 남고 사용자가 `검색`/`지도 지정`으로 직접 골라야 한다.
5. 백엔드 `prioritizeKoreanSearch()`(위키백과 langlink로 한국어 제목 복원)는 **Google 결과가 비었을 때만** 실행된다. `난바`는 Google 결과가 있어 실행되지 않는다.
6. `rankPlaces()`는 제목만 보고 주소는 보지 않는다.

## 3. 개선

### 3-0. 국내 검색 흐름 (변경 후)

1. `searchPlaces(..., city='BUSAN')` → `/places?city=BUSAN&q=&contentType=` 와 `/places/autocomplete?q=&lat&lng=` 를 병렬 호출
2. `PlaceSearchService.local()` → TourAPI `searchKeyword2`(`lDongRegnCd=26`) → 제목 정확 일치가 없으면 Geoapify `searchDomestic`(countrycode:kr) 보완 → `"…역"`이면 `findRailwaysNear`로 역 보정 → 최대 30건
3. `/places/autocomplete` → Google Places(도시 중심 10km bias) → 결과 제목에 한글이 없으면 위키백과 제목으로 복원
4. 프론트 `inCity()`(도시 중심 100km)로 한 번 더 거르고, 도시 카탈로그(105곳)와 합쳐 표시
5. `부산 외 지역도 검색` 토글 → `city=null` → TourAPI 지역 필터 없이 전국 + Geoapify + Google

- 국내에서 `/places/autocomplete`(Google Places)를 빼면 `서면`(서면역·서면시장), `부산 시립미술관` 같은 결과가 사라진다.
  실측: `/places?city=BUSAN&q=부산 시립미술관` 0건 vs Google 1건, `서면`은 상호만 30건 vs Google `서면시장·서면역·서면지하도상가`.
  그래서 국내는 두 엔드포인트를 모두 호출한다.
- `city` 없이 `/places?q=서울역`을 부르면 `GEOAPIFY | 서울역`이 최상단에 온다(역 보정 동작). `city=BUSAN`으로 좁히면 지역 필터로 빠지고, 토글로 전국 검색하면 다시 나온다.

### 3-1. 검색 범위에 맞는 엔드포인트만 호출 (프론트)

- `searchPlaces(query, signal, onResults, contentType, center, city)`에 `city` 인자를 추가한다.
  - `BUSAN`(국내) → `/places?city=BUSAN` + `/places/autocomplete` (둘 다 유지)
  - 그 밖의 도시 코드(해외) → `/places/autocomplete`만 호출
  - 도시를 모르면 기존처럼 둘 다 호출
- 호출부가 `cityCode`를 넘기도록 고친다: `ExploreRoute`, `PlaceAddDialog`, `routeCandidates.findRoutePlaces`.
- `/places`에 `city`가 전달되므로 TourAPI가 `lDongRegnCd`로 지역을 좁힌다(전국 검색 후 클라이언트 필터 제거).

### 3-2. 검색 결과 Redis 캐시 (백엔드)

- `PlaceSearchCache` 신설: `coldtrip:place:search:{scope}:{city}:{contentType}:{정규화 검색어}` 키, TTL 10분.
- `local()`·`worldwide()`·`photos()` 결과를 캐시한다. Redis 장애는 캐시 미스로 처리한다(기존 `CachedExternalDataAdapter` 패턴).
- 반복 검색·`findRoutePlaces` 3병렬 재검색·`ExploreRoute` 접두사 재검색이 즉시 응답한다.

### 3-3. 외부 호출 타임아웃 단축 (백엔드)

| 클라이언트 | 기존 read | 변경 |
| --- | --- | --- |
| Google Places | 8s | 2.5s |
| Geoapify | 5s | 2.5s |
| TourAPI | 5s | 3s |
| Wikipedia | 2s | 1.5s |

### 3-4. Google 결과 한국어 제목 복원 (정확도)

- `worldwide()`에서 Google 결과가 비어 있지 않아도, **검색어에 한글이 있고 결과 제목에 한글이 없으면** 위키백과 langlink로 한국어 제목을 찾아 제목·주소를 바꾼다.
  - `난바` → `Namba` → `난바`
  - 조회 순서: 도시 이름이 앞에 붙으면 마지막 낱말(`오사카 난바` → `난바`) → 전체 검색어 → `역`으로 끝나면 `역`을 뗀 이름(`난바역` → `난바`).
  `난바역`은 위키백과 영어 제목이 `Namba Station`이라 Google 결과 제목 `Namba`와 달라 `역`을 뗀 이름으로 다시 찾는다.
- 결과 제목이 한국어로 바뀐 후보를 찾을 때까지 다음 후보로 넘어간다.
- 좌표 조회 없이 제목만 가져오는 `findTitles()`를 `WikipediaPlaceClient`에 추가한다.

### 3-5. 도시명이 붙은 검색어 매칭 (정확도)

- `rankPlaces(name, city, items)`: `normalize(name)`이 도시 이름으로 시작하면 도시 이름을 뗀 `shortQuery`로도 제목을 맞춘다.
  - `오사카 난바` → `난바` → 제목 `난바`와 정확 일치 → 자동 선택.
  - `난바역` → `역`을 뗀 `난바`로 제목 `난바`와 맞춘다. 단 정확 일치 후보가 있으면 그쪽을 먼저 고른다(`부산역` → `부산역`, `부산` 아님).
- `ExploreRoute`의 카탈로그 필터도 같은 `shortQuery`를 함께 본다.

## 4. 변경 파일

- `backend/src/main/java/com/ssafy/coldtrip/place/service/PlaceSearchService.java`
- `backend/src/main/java/com/ssafy/coldtrip/place/service/PlaceSearchCache.java` (신규)
- `backend/src/main/java/com/ssafy/coldtrip/place/adapter/WikipediaPlaceClient.java`
- `backend/src/main/java/com/ssafy/coldtrip/place/adapter/GooglePlacesClient.java`
- `backend/src/main/java/com/ssafy/coldtrip/place/adapter/GeoapifyPlaceClient.java`
- `backend/src/main/java/com/ssafy/coldtrip/place/adapter/TourApiPlaceClient.java`
- `backend/src/test/java/com/ssafy/coldtrip/place/controller/PlaceSearchTest.java`
- `backend/src/test/java/com/ssafy/coldtrip/place/service/PlaceSearchCacheTest.java` (신규)
- `frontend/src/api/places.js`
- `frontend/src/explore/ExploreRoute.vue`
- `frontend/src/explore/routeCandidates.js`
- `frontend/src/components/PlaceAddDialog.vue`
- `frontend/tests/places.test.js`
- `frontend/tests/routeCandidates.test.js`

## 5. 검증

- `./gradlew check` (백엔드 단위·컨트롤러 테스트)
- `npm run lint && npm run build` (프론트 테스트 포함)
- 실서버 재측정: 동일 검색어 2회차 응답 시간(캐시 히트), "오사카 난바" 검색 결과 제목이 `난바`인지, AI 정리 화면에서 출발지가 자동 선택되는지 확인

## 6. 측정 결과 (개선 후)

측정 환경: 로컬 8080, 2026-12-23, `curl -w '%{time_total}'`. 콜드 측정은 `coldtrip:place:*` Redis 키를 지운 뒤 3회 반복했다.

| 요청 | 개선 전 | 개선 후 (콜드) | 개선 후 (캐시 히트) |
| --- | --- | --- | --- |
| `/places?city=BUSAN&q=해운대` | 0.82s | 0.81 ~ 1.01s (평균 0.90s) | 0.011 ~ 0.014s |
| `/places/autocomplete?q=오사카 난바&lat&lng` | 0.37s (제목 `Namba`) | 0.55 ~ 0.88s (평균 0.67s) | 0.010 ~ 0.013s |
| `/places?q=도톤보리` | 1.09s | 0.92s | 0.014s |
| `/places?q=에펠탑` | 1.01s | 0.67s | 0.012s |
| `/places/autocomplete?q=오사카&lat&lng` | 0.17s | 0.40s | 0.012s |
| `/places?q=해운대` (도시 미지정) | 1.88s → 0.72~0.83s | 프론트가 더 이상 호출하지 않음 | - |

캐시 TTL 확인: `coldtrip:place:search:local:-:-:도톤보리` → `TTL 586` (600초 = 10분).

### 체감 효과

| 항목 | 개선 전 | 개선 후 |
| --- | --- | --- |
| 검색 1회당 프론트 HTTP 요청 수 | 2개 (`/places` + `/places/autocomplete`) | 해외 1개 · 국내 2개 |
| "오사카 난바" 체감 대기 | 1.76s (둘 중 느린 쪽) | 0.67s (평균) · 캐시 히트 0.011s |
| 해외 도시 검색에 딸려 가던 국내 TourAPI 호출 | 1.76s (결과는 버려짐) | 0건 |
| 부산 검색에 딸려 가던 Google Places 호출 | 0.3s | 0건 |
| 동일 검색어 반복 | 0.72 ~ 0.83s | 0.010 ~ 0.014s (약 60~80배) |
| "오사카 난바" 자동 선택 | 후보 0건 → `선택 필요` | 제목 `난바` → 자동 선택 |

실제 응답 확인 (`/places/autocomplete?q=오사카 난바&lat=34.6937&lng=135.5023`):

- 개선 전: `GOOGLE_PLACES | Namba | Namba, Chuo Ward, Osaka, 542-0076 일본`
- 개선 후: `GOOGLE_PLACES | 난바 | 난바, Chuo Ward, Osaka, 542-0076 일본`

`findRoutePlaces([{ name: '오사카 난바' }], 'OSAKA', [], ...)` 결과: `place = 난바` (개선 전에는 `미해결`).

### 검증 명령

- 백엔드: `./gradlew test --tests "com.ssafy.coldtrip.place.*"` 통과 (장소·캐시 테스트)
  - 전체 `./gradlew check`는 기존부터 실패하던 `TripTokenFlowTest.customCoolantRoundTripsThroughTripStorageAndRecalculation`(샘플 시각 226 vs 225) 1건을 제외하면 통과. 이번 변경 전 기준 브랜치에서도 동일하게 실패함을 확인했다.
- 프론트: `node --test tests/*.test.js` 178건 통과, `npm run lint`, `npm run build` 통과
