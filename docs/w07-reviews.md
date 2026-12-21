# W07 · 장소 찾기와 현장 후기

기준: `origin/develop` ae9a95b. 작업 브랜치: `feat/w07-reviews`.
레퍼런스: https://coldtrip.medandro.workers.dev/reviews

## 화면과 연결

- `/reviews`와 기존 `/hotplaces`는 같은 목록을 제공한다. 원본의 19개 장소, 사진 4종, Pretendard 글꼴, 3열 카드와 모바일 1열 배치를 Vue로 구현했다.
- 검색, 도시, 장소 유형, 주의 제보 필터를 조합한다. URL 쿼리로 필터를 보존하고 목록 → 상세 → 목록 이동과 로그인 후 상세 복귀에 전달한다.
- `/places/:placeId`에서 공개 후기 조회와 로그인 회원의 작성, 본인 수정·삭제를 제공한다. 본인 여부는 화면 표시 외에 서버와 SQL에서도 검사한다.
- 공통 메뉴에는 현장 후기 링크만 추가한다. 안전 리포트·내 일정·여행 안전 체크의 화면과 메뉴는 변경하지 않는다. 글꼴·레이아웃 스타일도 후기 화면에만 적용한다. 후기 화면의 기존 여행 안전 체크 링크는 `/explore`로 이동한다.
- 장소 AI 요약과 기존 예시 후기는 프로토타입 고정 데이터이다. 예시 후기는 상세에서 표시를 붙이며 실제 회원의 후기와 분리한다. 실시간 AI 생성·자동 태그 기능은 이 변경에 포함하지 않는다.

## API

| 요청 | 인증 | 동작 |
| --- | --- | --- |
| `GET /api/v1/place-reviews?placeId=tyo-haneda` | 공개 | 장소별 최근 후기 |
| `GET /api/v1/place-reviews/summary` | 공개 | 장소별 실제 후기 수와 최신 내용 |
| `POST /api/v1/place-reviews` | JWT | `{ "placeId": "tyo-haneda", "content": "후기" }` |
| `PATCH /api/v1/place-reviews/{id}` | 작성자 JWT | `{ "content": "수정 후기" }` |
| `DELETE /api/v1/place-reviews/{id}` | 작성자 JWT | 삭제, 204 |

잘못된 내용은 400, 인증 없음은 401, 타인 변경은 403, 없는 장소·후기는 404를 반환한다. 내용은 공백만 허용하지 않고 최대 2,000자이다. Vue 보간으로 표시하고 MyBatis 바인딩으로 저장한다.

## DB 적용

새 DB는 `docker/mysql/init.sql`을 사용한다. 기존 DB는 **백업 후** `docker/mysql/migrations/004-place-reviews.sql`을 해당 스키마에 한 번 적용한다. 기존 평점 데이터는 보존하며, 별점 없는 원본 입력 폼에 맞춰 `rating`에 NULL을 허용한다.

`REVIEW_PRESET` 출처의 장소 19개를 별도로 등록하여 기존 `SEED`·외부 장소 식별자를 보존한다. 이 장소의 좌표는 도시 수준 근삿값이며 동선 계산용으로 사용하지 않는다. `REVIEW_PRESET` 장소의 `category`는 `REVIEW_ONLY`로 저장해 W11 실내 대안 후보 조회(`category = INDOOR`)와 분리한다. 시연용 후기는 DB의 회원 작성 데이터에 섞지 않는다.

사진은 사용자가 지정한 레퍼런스의 공개 장소 이미지이며 로컬 파일로 제공한다. Pretendard 글꼴은 `frontend/public/fonts/Pretendard-LICENSE.txt`를 함께 배포한다.

## 핵심 요청 흐름

1. Vue 화면이 공개 후기 조회 또는 현재 JWT를 붙인 작성·변경 요청을 보낸다.
2. SecurityConfig가 공개 GET과 인증이 필요한 변경 요청을 분리하고 ReviewController가 입력을 받는다.
3. ReviewService가 장소 존재, 2,000자 제한과 작성자 번호를 검사한다.
4. ReviewMapper/XML이 spot·member·place_review를 조회하고 트랜잭션 안에서 작성자 조건으로 저장한다.
5. ApiResponse로 저장 결과를 돌려주고 상세 화면 및 목록 재조회에 최신 내용을 반영한다.

## 검증

- JDK 21의 `cd backend && ./gradlew check`: 통과. 148개 중 144개 통과, 기존 4개 skipped. 신규 10개 모두 통과.
- Node 24의 `cd frontend && npm run lint && npm run build`: 통과.
- `node --test tests/*.test.js`: 전체 55개 통과. 장소 상세 로그인 복귀·외부 경로 거부 검증 포함.
- 별도 임시 MySQL 8.4에서 초기 스키마와 기존 DB 마이그레이션을 모두 적용하고 장소 19개·nullable rating을 확인했다.
- 실제 HTTP/JWT 회원 2명으로 저장 → 재조회 → 수정 → 삭제, 요약 갱신, 타인 수정·삭제 403, 미인증 401, 잘못된 내용 400, 없는 장소·후기 404를 확인했다.
- 브라우저에서 도시·유형·주의 필터, 검색 결과 수, 상세 연결, 로그인 복귀, 작성·수정·삭제, 검색 없음·초기화와 390px 모바일 1열 배치를 확인했다.

## 범위 정정

사용자 요청에 따라 공통 헤더에 추가했던 여행 안전 체크·안전 리포트·내 일정 메뉴를 제거했다. 공통 스타일과 전역 글꼴 변경도 제거하고 후기 컴포넌트에서만 전용 글꼴·스타일을 사용한다. 안전 리포트·내 일정 화면 파일과 API는 develop 기준으로 변경하지 않았다.
