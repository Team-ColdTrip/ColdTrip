# ColdTrip REST API 명세

2026-12-23 기준 12개 Controller, 48개 엔드포인트다. 공통 응답은 성공 `{"data": ...}`, 삭제 `204`, 오류 `{code, message}`이다.

| # | 도메인 | 메서드·경로 | 인증 | 설명 |
|---:|---|---|---|---|
| 1 | 인증 | `POST /api/auth/signup` | 공개 | 이메일 회원가입 |
| 2 | 인증 | `POST /api/auth/login` | 공개 | 이메일 로그인, JWT 발급 |
| 3 | 인증 | `POST /api/auth/logout` | 회원 | 로그아웃 |
| 4 | 인증 | `GET /api/auth/me` | 회원 | 내 정보 조회 |
| 5 | 인증 | `PATCH /api/auth/me` | 회원 | 이름 수정 |
| 6 | 인증 | `PATCH /api/auth/me/password` | 회원 | 비밀번호 변경, `auth_version` 증가 |
| 7 | 인증 | `DELETE /api/auth/me` | 회원 | 탈퇴(인증 시점 5분 이내) |
| 8 | 인증 | `GET /api/auth/csrf` | 공개 | 소셜 로그인 CSRF 토큰 |
| 9 | 인증 | `GET /api/auth/social/providers` | 공개 | 활성 소셜 제공자 |
| 10 | 인증 | `POST /api/auth/social/{key}/start` | 공개 | 소셜 인증 시작 |
| 11 | 인증 | `GET /api/auth/social/{key}/callback` | 공개 | 소셜 콜백 |
| 12 | 인증 | `POST /api/auth/social/exchange` | 공개 | 일회용 `socialCode` → JWT |
| 13 | 장소 | `GET /api/v1/places` | 공개 | 국내 장소 검색 |
| 14 | 장소 | `GET /api/v1/places/autocomplete` | 공개 | 해외 장소·주소 자동완성 |
| 15 | 장소 | `GET /api/v1/places/nearby` | 공개 | 주변 10km 장소(최대 12곳) |
| 16 | 장소 | `GET /api/v1/places/photos` | 공개 | 장소 사진 최대 6곳 |
| 17 | 장소 | `GET /api/v1/places/weather` | 공개 | 도시·날짜 기온·`degradedMode` |
| 18 | 장소 | `GET /api/v1/places/{placeId}` | 공개 | 장소 상세·AI 평가·후기 통계 |
| 19 | 장소 | `GET /api/v1/places/{placeId}/assessment` | 공개 | 장소 AI 종합 평가 |
| 20 | 장소 | `POST /api/v1/places/resolve` | 공개 | 검색 장소를 `spot`에 등록 |
| 21 | 시뮬레이션 | `POST /api/v1/simulations` | 공개 | 4중 판정·온도 곡선·전후 비교 |
| 22 | 내 일정 | `POST /api/v1/my-trips` | 회원 | 스냅샷 저장 |
| 23 | 내 일정 | `GET /api/v1/my-trips` | 회원 | 내 일정 목록 |
| 24 | 내 일정 | `GET /api/v1/my-trips/{id}` | 회원 | 스냅샷 상세·상태 판정 |
| 25 | 내 일정 | `PATCH /api/v1/my-trips/{id}` | 회원 | 제목·동선 수정, `version` 검사 |
| 26 | 내 일정 | `DELETE /api/v1/my-trips/{id}` | 회원 | 버전 검사 후 삭제 |
| 27 | 리포트 | `POST /api/v1/reports/advice` | 공개 | AI 진단·장비 추천·체크리스트 |
| 28 | 리포트 | `POST /api/v1/reports/questions` | 공개 | 사실·출처 기반 Q&A |
| 29 | AI 브리핑 | `POST /api/v1/plans/{planId}/ai-briefings` | 회원 | 실내 대안 연쇄 Tool·RAG |
| 30 | AI 조건 분석 | `POST /api/v1/quick-setup` | 공개 | 한 문장 여행 조건 구조화 |
| 31 | 뉴스 | `GET /api/v1/news` | 회원 | 도시·공통 뉴스 |
| 32 | 공지 | `GET /api/v1/notices` | 공개 | 공지 목록 |
| 33 | 공지 | `GET /api/v1/notices/{id}` | 공개 | 공지 상세 |
| 34 | 공지 | `POST /api/v1/notices` | 관리자 | 공지 작성 |
| 35 | 공지 | `PATCH /api/v1/notices/{id}` | 관리자 | 공지 수정 |
| 36 | 공지 | `DELETE /api/v1/notices/{id}` | 관리자 | 공지 삭제 |
| 37 | 후기 | `GET /api/v1/place-reviews` | 공개 | 후기 목록(비페이지) |
| 38 | 후기 | `GET /api/v1/place-reviews?page=` | 공개 | 후기 목록(페이지) |
| 39 | 후기 | `GET /api/v1/place-reviews/summary` | 공개 | 후기 요약 |
| 40 | 후기 | `GET /api/v1/place-reviews/places` | 공개 | 후기 보유 장소 목록 |
| 41 | 후기 | `POST /api/v1/place-reviews` | 회원 | 후기 작성·자동 태그 |
| 42 | 후기 | `PATCH /api/v1/place-reviews/{id}` | 작성자 | 후기 수정 |
| 43 | 후기 | `DELETE /api/v1/place-reviews/{id}` | 작성자 | 후기 삭제 |
| 44 | 핫플 | `GET /api/v1/hotplaces` | 공개 | 핫플 목록 |
| 45 | 핫플 | `GET /api/v1/hotplaces/{id}` | 공개 | 핫플 상세 |
| 46 | 핫플 | `POST /api/v1/hotplaces` | 회원 | 핫플 작성(백엔드 API) |
| 47 | 핫플 | `PATCH /api/v1/hotplaces/{id}` | 작성자 | 핫플 수정(백엔드 API) |
| 48 | 핫플 | `DELETE /api/v1/hotplaces/{id}` | 작성자 | 핫플 삭제(백엔드 API) |
