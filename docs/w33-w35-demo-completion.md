# W33~W35 · 시연 실동선·장소·AI 완성 작업

기준은 PR #64 머지 커밋 `17b99e0`과 선행 PR #62의 리베이스된 작업 브랜치다. GitHub 이슈 #66·#67·#68과 같은 이름의 WBS 행으로 관리한다.

## W33 · 로그인과 리포트 진입

- 이메일 로그인과 소셜 코드 교환이 끝나면 `/` 홈으로 이동한다.
- `/my-trips`의 `새 여행 안전 체크`와 빈 상태의 `여행 안전 체크 시작하기`는 모두 `/explore`로 연결한다.
- `/simulator`는 양의 정수 `planId`가 있을 때만 저장 계획을 연다. 직접 진입하거나 잘못된 값이면 `/explore`로 이동해 임의의 예시 리포트를 보여주지 않는다.
- 실제 임시 회원으로 로그인 후 홈 이동, 빈 일정의 두 CTA, `/simulator`의 `/explore` 리다이렉트를 브라우저에서 확인했다.

## W34 · 장소 데이터와 후기 등록

| 방식 | 사용 source | 현재 동작 |
| --- | --- | --- |
| 국내 텍스트 검색 | TourAPI | 기존 지역·관광 유형 검색 유지 |
| 글로벌 텍스트 검색 | Google Places Text Search → Geoapify Autocomplete | Google 키가 없거나 실패하면 Geoapify 사용 |
| 주변 카테고리 검색 | Google Places Nearby Search → Geoapify Places | 현재 동선 중심 10km, 최대 12곳 |
| 사용자 직접 지정 | Leaflet + OpenStreetMap | 지도 클릭·마커 드래그로 좌표와 이름·유형·메모 입력 |

Google Places API(New)는 `places:searchText`·`places:searchNearby`를 사용한다. `X-Goog-FieldMask`로 ID·이름·주소·좌표·주 유형만 요청한다. `GOOGLE_PLACES_API_KEY`는 OAuth 키와 별도이며 현재 로컬 `.env`에는 없으므로 Google 실호출은 키 추가 후 진행한다. 현재는 Geoapify 대체 경로를 실제 검증했다.

`GOOGLE_PLACES`의 외부 ID는 DB `source_id` 80자 제한을 맞추기 위해 SHA-256 기반 안정 ID로 저장한다. 사용자 지정 장소는 `CUSTOM`과 UUID를 사용한다. 두 방식 모두 기존 `/places/resolve`로 장소를 저장한 뒤 `/places/:placeId`의 후기 작성으로 이어진다.

### 후기 실동선 검증

`/reviews`의 `새 장소 후기 쓰기`에서 지도를 클릭해 좌표를 정하고 `코덱스 검증 장소`를 추가했다. 생성된 `CUSTOM` 상세에서 후기 1건을 등록하고 목록에 표시되는 것을 확인했다. 검증 후 임시 후기·장소·회원은 모두 삭제했고 잔여 0건을 확인했다.

실제 Geoapify Places 검증에서 관광·식사·숙박·의료·쇼핑 결과를 확인했다. 지원하지 않는 `museum`·`transport.airport`는 제거하고, 현재 `/places/nearby`의 도쿄타워 관광 검색은 11건을 반환했다.

## W35 · AI 근거와 Q&A

`ReportPanel` → `useReportAdvice` → `/api/v1/reports/advice` → `ReportService` → `ReportNarrator` 순서로 연결된다. 온도·시간·안전 여부는 Java가 계산하고 Spring AI는 그 사실과 공식 출처 안에서 설명한다. 모델 오류·제한 시간 초과·허용되지 않은 숫자나 출처는 결정론적 대체 문구로 전환한다.

- AI 가이드에 실제 계산 데이터와 공식 출처 수, AI 생성/대체 문구 상태를 표시한다.
- Q&A는 여러 줄 textarea와 글자 수·명확한 전송 버튼을 제공한다.
- 실제 로그에서 모델이 `sourceIds=[]`를 반환해 FALLBACK이 된 사례를 확인했다. 진단·Q&A 프롬프트에 사용한 출처 ID를 1개 이상 반환하도록 명시했다. 출처 검증을 약화하지는 않았다.

## 검증

- 백엔드 `.\gradlew.bat check` 성공
- 프론트 `node --test tests/*.test.js` 110건 통과
- `npm run lint`, `npm run build` 성공
- 로그인·라우팅·장소 직접 지정·후기 등록 브라우저 실검증 완료