# W26 · 관리자 공지 권한(F09)

W20 선택 기능 확정 기록(PR #35)에 따라 공유게시판(F10)은 이번 범위에서 제외하고 관리자 공지 권한만 구현한다.

## 변경

- `member.role`을 `User`·`UserMapper`·`ProfileResponse`에 반영
- JWT에 `roles` claim 추가 및 `JwtAuthenticationConverter`로 `ROLE_ADMIN` 권한 매핑
- `SecurityConfig`: 공지 `POST`·`PATCH`·`DELETE`는 `ADMIN`만 허용, `GET`은 공개
- `NoticeService`: DB의 `member.role`을 다시 확인해 관리자만 생성·수정·삭제
- `NoticesView.vue`: 관리자에게만 작성·수정·삭제 버튼 표시

## 관리자 지정

`UPDATE member SET role = 'ADMIN' WHERE email = '...';`로 지정한다. 일반 회원은 기본값 `MEMBER`다.
