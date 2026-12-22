# W24 · 장소 상세 1:1

## 범위

W20 선택 기능 확정 기록(`docs/w20-scope-decision.md`, PR #35)에 맞춰 사진 업로드 API는 이번 범위에서 제외하고, W06 관광지 사진과 `spot.image_url`을 장소 상세에 표시한다.

- 검색 결과·프리셋·실제 `spot`에서 `/places/:placeId` 진입
- 장소 사진·주소·좌표·지도 표시
- AI 장소 종합 평가: `ai-live` 모델 설명 + Java 근거, 실패 시 규칙 기반 폴백
- 후기 등록·수정 시 자동 태그·주의 제보 분류: `ai-live` 분류 + 규칙 기반 폴백
- 기존 후기 CRUD·작성자 권한 유지

## API

### `GET /api/v1/places/{placeId}`

- `placeId`: `tyo-haneda`(REVIEW_PRESET), `TOUR_API:123`, `GEOAPIFY:abc`, 숫자 `spot.id`
- 응답: 장소 기본 정보, 사진, AI 평가, 후기 통계

### `POST /api/v1/places/resolve`

검색 결과처럼 아직 `spot`에 없는 장소를 공개 장소 레코드로 등록하고 상세를 반환한다.

- 허용 `source`: `TOUR_API`, `GEOAPIFY`, `PRESET`, `REVIEW_PRESET`, `SEED`
- 좌표·도시 코드·이미지 URL 형식 검증
- `spot (source, source_id)` 유니크 키로 upsert

## DB

`docker/mysql/migrations/005-place-detail.sql`

- `place_review.tags`: 자동 태그(쉼표 구분)
- `place_review.warning_flag`: 주의 제보 여부
- `place_review.classification_source`: `AI` 또는 `RULE`

## 폴백

- AI 평가 호출 실패·숫자 포함 응답·허용되지 않은 근거 키는 규칙 기반 평가로 대체
- AI 후기 분류 실패·허용되지 않은 태그는 규칙 기반 분류로 대체
- 이미지 로드 실패 시 장소 유형별 기본 이미지 표시
