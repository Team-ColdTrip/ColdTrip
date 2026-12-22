# W25 · 핫플레이스 CRUD

## API

- `GET /api/v1/hotplaces?city=BUSAN&category=MEDICAL` — 공개 목록·필터
- `GET /api/v1/hotplaces/{id}` — 공개 상세
- `POST /api/v1/hotplaces` — 로그인 사용자 등록
- `PATCH /api/v1/hotplaces/{id}` — 작성자 본인 수정
- `DELETE /api/v1/hotplaces/{id}` — 작성자 본인 삭제

## 화면

- `/hotplaces`: 도시·유형 필터, 검색, 목록·상세
- 지도 클릭으로 위도·경도를 선택하고, 직접 입력도 가능
- 작성자 본인만 수정·삭제 버튼 표시

## 범위

- W20 선택 기능 확정 기록(PR #35)에 따라 사진 업로드 API는 포함하지 않는다.
- 이미지 URL은 선택 입력이며, 없으면 설명 중심 카드로 표시한다.
