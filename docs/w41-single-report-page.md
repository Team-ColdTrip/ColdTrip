# W41 · 맞춤 리포트 단일 페이지와 내 일정 재진입

## 구조

- `currentReport.js`는 실제 계산 요청·결과·개인화를 탭 세션의 `coldtrip.currentReport`에 저장한다. 요청 동선·결과 샘플·판정이 없는 손상 데이터는 읽지 않는다.
- `ExploreView`는 계산 성공 후 리포트를 하단에 추가하지 않고 `/simulator?current=1`로 이동한다.
- `useSimulator.loadCurrentReport`는 세션의 실제 요청·결과·개인화를 복원하고 기존 `ReportPanel` 편집·저장·AI 기능을 사용한다.
- `planId`가 있는 저장 계획은 기존 API로 읽고, `current=1`과 `planId`가 없는 직접 진입은 `/explore`로 이동한다.
- 내 일정의 링크는 `리포트 보기·동선 수정`으로 같은 화면에 진입한다.

## 검증

- 프론트 113건·lint·build 통과
- 실제 로그인 후 안전 체크 5단계를 완료하고 `/simulator?current=1`의 독립 리포트를 확인
- 리포트 저장 후 `/my-trips`로 이동하고 `리포트 보기·동선 수정`으로 `/simulator?planId=20`에 다시 진입해 같은 도쿄 리포트를 확인
- 외부 AI는 사용하지 않는 기본 프로필로 검증했으며, 종료 후 임시 일정·계정을 삭제하고 잔여 0건을 확인
