# W37 · Spring Batch 여행 뉴스 수집과 한국어 요약

## 구조

`NewsBatchJobRunner`가 빈 DB·한국어 요약 대기 기사와 6시간 정기 수집을 같은 `travelNewsJob`으로 실행한다. Job은 `collectTravelNews`와 `localizeTravelNews` 두 Step으로 구성된다. `ResourcelessJobRepository`를 사용해 배치 메타데이터 테이블은 만들지 않고, runner를 직렬 실행해 초기·정기 작업의 중복을 막는다. Spring Boot의 Job 자동 실행은 `spring.batch.job.enabled=false`로 끈다.

1. `NewsCollector`는 기존 GOV.UK 승인 Atom 피드를 읽고 URL 중복을 정리한다.
2. `GovUkNewsContentClient`는 저장된 GOV.UK URL만 `/api/content/foreign-travel-advice/...`로 조회하고 설명·변경 설명·본문 일부를 읽는다. HTML과 제어문은 제거하고 최대 12,000자로 제한한다.
3. `SpringAiNewsSummarizer`는 `ai-live`에서만 공개 본문을 사용해 `titleKo`·`summaryKo`를 JSON으로 만든다. 한국어·길이 검증에 실패하면 저장하지 않는다.
4. `NewsLocalizationService`는 대기 기사 10건씩 처리하고 한 기사의 실패를 다음 기사로 격리한다. 기본 프로필은 외부 모델을 호출하지 않는다.
5. `title_ko`·`summary_ko`는 migration 008과 `docker/mysql/init.sql`에 추가했다. 제목이나 발행 시각이 바뀌면 기존 한국어 요약을 비워 다음 배치에서 다시 만든다.

## 실패 시 표시

기존 원문 제목·매체·발행 시각·원문 링크는 항상 유지한다. 한국어 요약이 아직 없으면 화면에 그 사실을 표시하고 원문 제목을 사용한다. 임의의 한국어 번역이나 예시 뉴스를 넣지 않는다.

## 검증

- 백엔드 `./gradlew check` 성공
- 프론트 111건·lint·build 통과
- 실제 W37 배치 `COMPLETED`
- 현지 일본 공개 기사의 지진 변경 내용을 한국어 제목·요약으로 저장하고 `/api/v1/news`에서 확인
- `/explore`의 뉴스 영역에서 호주·필리핀·조지아·파푸아뉴기니·일본의 한국어 제목과 본문 요약을 확인
