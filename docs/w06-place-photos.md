# W06 · 장소 검색 사진 표시

기준: `origin/develop` 5d72674. 작업 브랜치: `feat/w06-place-photos`.

## 화면과 연결

- `/explore`의 장소 검색 결과 카드와 지도 팝업에 장소 사진을 표시한다.
- 국내 TourAPI 결과는 `firstimage2`·`firstimage`와 저작권 유형(`cpyrhtDivCd`)으로 `photo`를 채운다.
- 해외 Geoapify 결과는 검색 응답을 막지 않도록 `GET /api/v1/places/photos`로 사진을 나중에 조회한다.
  - Geoapify Place Details의 OSM `wikipedia` 태그(예: `en:Tokyo Tower`)가 있으면 그 위키백과 문서의 대표 이미지(`pageimages`)를 사용한다.
  - 태그가 없으면 장소명으로 위키백과를 검색(`ko` → `en`)해 문서 대표 이미지를 찾는다.
  - Commons `imageinfo`로 저작자·라이선스·라이선스 URL을 덧붙이고, 없으면 위키백과 문서 URL로 링크한다.
- 사진이 없거나 이미지 로드에 실패하면 장소 유형별 기본 이미지를 표시한다(별도 문구·배지 없음).

## API

### `GET /api/v1/places/photos?placeIds=...`

- `placeIds`: Geoapify 장소 ID를 쉼표로 구분해 1~6개.
- 응답 `data`: `{ "<placeId>": PlacePhoto }`. 사진을 찾지 못한 장소는 결과에서 빠진다.

| 필드 | 설명 |
| --- | --- |
| `url` | 카드·팝업용 이미지 URL(위키백과 썸네일 320px, TourAPI `firstimage2`) |
| `source` | `WIKIPEDIA` 또는 `TOUR_API` |
| `filePage` | 사진 출처 페이지(Commons 파일 문서 또는 위키백과 문서). 화면에는 표시하지 않음 |
| `artist` | 저작자(없으면 생략, 화면에는 표시하지 않음) |
| `license` | 라이선스명(없으면 생략, 화면에는 표시하지 않음) |
| `licenseUrl` | 라이선스 안내 URL(없으면 생략, 화면에는 표시하지 않음) |

### `GET /api/v1/places`, `GET /api/v1/places/autocomplete`

- TourAPI 결과는 `photo`가 함께 온다. Geoapify 결과의 `photo`는 `null`이고 위 사진 API로 따로 채운다.

DB 변경·마이그레이션은 없다.

## 핵심 요청 흐름

1. `ExploreRoute.search()` → `searchPlaces()`가 `/places`와 `/places/autocomplete`를 병렬 호출한다.
2. 해외(`/places/autocomplete`) 결과가 오면 `loadPlacePhotos()`가 `/places/photos?placeIds=...`를 호출한다.
3. `PlaceSearchService.photos()` → `GeoapifyPlaceClient.placeDetails()`(OSM `wikipedia` 태그·장소명) → `PlacePhotoClient.find()`(위키백과 `pageimages` → 필요 시 이름 검색 → Commons 크레딧).
4. 응답 받은 `photo`를 결과 객체에 채우고, 카드(`PlacePhoto`)와 지도 팝업(Teleport)이 반응형으로 갱신된다.

## 검증

- 백엔드: `./gradlew check`
- 프론트엔드: `npm run lint`, `npm run build`, `node --test tests/*.test.js`
