# 현장 후기와 안전 리포트

1. Vue에서 장소와 주소를 확인한 뒤 동선을 확정한다. 비로그인 상태면 세션에 초안을 보관하고 로그인 후 복원한다.
2. ReportController에서 받은 요청을 ReportService가 시뮬레이션하고 약과 장비, 개봉 상태, 위험 신호, 질문으로 검색어를 만든다.
3. SimpleVectorStore가 도시와 공통 지침을 검색하고 Spring AI는 Java 계산값과 문서 발췌를 함께 읽는다. 서버가 인용 ID와 숫자를 검사한다.
4. ReviewController와 ReviewService가 작성자와 장소를 확인한 뒤 ReviewMapper로 후기를 저장한다. 기존 DB에는 docker/mysql/upgrade-reviews.sql을 적용한다.
5. ai-live의 reviewSummaryJob은 시작 15초 후부터 실행 종료 60초 뒤마다 변경된 장소 최대 15곳에서 최근 5건을 요약한다. 목록과 상세는 현재 버전과 일치하는 결과만 보여준다.

장소 검색은 GOOGLE_PLACES_API_KEY가 있으면 Google Places를 우선 사용한다. MIL CLINIC OSAKA는 공식 약도(https://mil-clinic.com/clinic/access)를 바탕으로 확인 후보를 따로 제공한다. 예시 후기는 회원 통계나 모델 입력에 넣지 않는다.
