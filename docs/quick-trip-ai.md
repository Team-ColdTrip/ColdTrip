# 한 문장 여행 조건 설정

## 실행
backend에서 기존 ai-live 또는 채팅만 활성화하는 quick-ai 프로필을 사용한다.
기존 OPENAI_API_KEY, OPENAI_BASE_URL, OPENAI_MODEL 설정을 사용하며 quick-ai는 벡터 저장소나 임베딩 키를 요구하지 않는다.
기본 프로필에서는 외부 모델을 호출하지 않고 브라우저의 규칙 분석을 사용한다.

## 데이터 흐름
1. 사용자가 AI로 분석을 누르면 브라우저가 POST /api/v1/quick-setup 에 sentence 하나만 보낸다. 여행·약 정보가 외부 모델에 전달될 수 있다. 입력은 최대 300자이고 서버 한 대에서 동시 3건, 분당 30건으로 제한한다.
2. Spring AI ChatClient가 구조화한 결과에서 서버가 원문에 없는 장소와 허용되지 않은 코드, 수량, 시각을 제거한다. 모델 미설정, 오류, 한도 초과 시 data가 null이며 UI에 기본 규칙 분석으로 표시한다.
3. QuickSetup.vue가 후보를 편집 가능한 형태로 표시한다. 장소명은 PlaceAddDialog 검색어로 전달하며 선택한 좌표만 동선에 넣는다. 여행 도시 중심과 경유지 간 근사 거리가 100km를 넘으면 확인을 안내한다.
4. 적용 전에는 기존 일정이 유지된다. 적용 시 도시 변경은 동선을 초기화하며 새 경유지 목록은 기존 목록을 교체한다. 날짜는 기존 선택을 유지한다. 빠진 조건의 단계와 마지막 지도 단계를 안내한다. 약의 안전 판정은 기존 시뮬레이션에서만 수행한다.

## 검증
- backend에서 gradlew.bat test --tests "*QuickSetupControllerTest"
- frontend에서 node --test tests/quickSetup.test.js
- 부산 출발 오사카 도착 아사쿠사 경우 오젬픽 2개 보냉팩일반 입력 후 위치 확인, 제외, 취소, 적용을 확인한다.
