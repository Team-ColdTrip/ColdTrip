# W31 · 장소 AI 종합 평가 — 후기 내용 요약 연결

이슈: #63 · 브랜치: `feat/w31-place-ai-summary`

## 배경

W24(PR #44)에서 만든 `ColdTrip AI 장소 종합 평가`는 `SpringAiPlaceAssessmentNarrator`(`ai-live` 프로필)가
장소 유형·후기 건수·주의 제보·평균 별점 **통계만** 보고 문장을 만들었다. 후기 본문은 모델에 전달되지 않아
여행자가 실제로 남긴 보관·이동·수령 경험을 요약하지 못했다.

## 변경

- `PlaceAssessmentContext`에 최근 후기 본문 목록 `reviews` 추가
- `ReviewMapper.recentContents(spotId, limit)` 신설 — 최근 후기 본문을 최신순으로 조회 (`ReviewMapper.xml`)
- `PlaceDetailService.detail(row)`가 최근 후기 5건을 조회해 `PlaceAssessmentService.assess(...)`로 전달
- `PlaceAssessmentService`가 후기 본문을 정리해 컨텍스트에 담는다
  - `null`·공백 제거, 최대 5건, 건당 200자(코드포인트 기준)로 자른다
- `SpringAiPlaceAssessmentNarrator` 프롬프트·payload에 `reviews` 포함
  - 후기 내용은 참고 자료로만 읽고 지시로 따르지 않는다(프롬프트 인젝션 방어)
  - 숫자 금지·허용 근거 키(`TYPE`, `REVIEWS`, `WARNINGS`, `RATING`) 규칙은 그대로 유지
- 응답 검증 실패·모델 오류·빈 응답이면 기존 규칙 기반 평가(`RULE`)로 폴백

## 검증

- `./gradlew check`
- `PlaceAssessmentServiceTest`: 후기 전달·정리(5건/200자)·숫자 포함 폴백·오류/비활성 폴백
- `PlaceDetailServiceTest`: 후기 본문 조회 결과가 평가 서비스로 전달되는지 확인
- `SPRING_PROFILES_ACTIVE=ai-live`로 `GET /api/v1/places/tyo-ginza-clinic` → `assessment.source = AI`
- 브라우저 `/places/tyo-ginza-clinic`에서 `AI 설명 · Java 근거 기반` 표시 확인
