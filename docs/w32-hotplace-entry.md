# W32 · 핫플레이스 등록 진입점 정리

## 범위

- 핫플레이스 목록(`/hotplaces`) 오른쪽 위에 `핫플레이스 등록` 버튼을 항상 노출한다.
  - 로그인 상태: 같은 화면에서 등록 폼을 바로 연다.
  - 비로그인 상태: 로그인/회원가입 후 `new=1` 쿼리로 돌아와 등록 폼을 자동으로 연다.
- 장소 상세(`/places/:placeId`)에 `핫플레이스로 등록` 버튼을 추가해 **현재 장소가 선택된 상태**로 같은 등록 폼을 연다.
  - 장소 이름·도시 코드·유형·위도·경도·이미지 URL을 프리필한다.
  - 유형 매핑: `AIRPORT→AIRPORT`, `HOTEL/STAY→STAY`, `MEDICAL/PICKUP→MEDICAL`, `ATTRACTION→ATTRACTION`, `SHOPPING→SHOPPING`, `FOOD→FOOD`.
  - 좌표가 없는 프리셋 폴백 장소는 도시 중심 좌표를 사용한다.
- 핫플레이스 목록을 `현장 후기`(`/reviews`) 유형 필터 행의 `핫플레이스` 탭으로 합친다.
  - `핫플레이스` 탭은 장소를 **후기 수가 많은 순**으로 정렬해 보여준다(동점은 기존 순서 유지, 카드에 `1위`·`2위` 배지 표시).
  - 도시·검색·주의 제보 필터는 그대로 적용된다.
  - 별도 `핫플레이스` 공통 메뉴 링크는 제거하고, 등록·수정·삭제 화면(`/hotplaces`)과 장소 상세의 `핫플레이스로 등록` 버튼은 유지한다.
- 등록·수정·삭제는 기존 `POST/PATCH/DELETE /api/v1/hotplaces` API를 그대로 사용한다(백엔드 변경 없음).

## 프리필 쿼리

| 키 | 의미 |
| --- | --- |
| `new` | 등록 폼 자동 열기 |
| `prefillTitle` | 장소 이름 |
| `prefillDescription` | 설명 |
| `prefillCity` | 도시 코드 (`TOKYO` 등) |
| `prefillCategory` | 핫플레이스 유형 (`MEDICAL` 등) |
| `prefillLat`, `prefillLng` | 위도·경도 |
| `prefillImage` | 이미지 URL |

- 목록 필터(`city`, `category`, `q`, `id`)와 겹치지 않도록 `prefill*` 키를 사용한다.
- 로그인 리다이렉트(`tripReturn`)가 전체 쿼리를 보존하므로 로그인 후에도 프리필 값이 유지된다.
- 등록 폼을 닫으면 프리필 키만 제거하고 목록 필터는 유지한다.

## 변경 파일

- `frontend/src/reviews/hotplaceEntry.js` — 프리필 쿼리·폼 값 변환, `sortByReviewCount` 정렬 유틸
- `frontend/src/explore/travelCities.js` — `cityCenter` 도시 중심 좌표
- `frontend/src/views/HotplacesView.vue` — 목록 상단 등록 버튼, 프리필 폼 열기, 로그인 후 복귀
- `frontend/src/views/PlaceDetailView.vue` — `핫플레이스로 등록` 버튼
- `frontend/src/App.vue` — 별도 `핫플레이스` 메뉴 링크 제거 (현장 후기 탭으로 통합)
- `frontend/src/views/ReviewsView.vue` — `핫플레이스` 탭·후기 많은 순 정렬·순위 배지
- `frontend/src/reviews/reviews.css` — 장소 상세 상단 액션 정렬
- `frontend/tests/hotplaceEntry.test.js` — 프리필 변환·진입점 테스트

## 검증

- `node --test tests/*.test.js`
- `npm run lint`
- `npm run build`
