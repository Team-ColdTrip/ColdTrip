# AGENTS.md

## 프로젝트 방향 & 범위 원칙 (프로토타입 100% 완성 · 2트랙 AI 속도전)
- **최종 제품 목표**: `../ColdTrip-Prototype/`에 구현된 모든 사용자 흐름(다도시 프리셋 `BUSAN`/`FUKUOKA`/`TOKYO`/`OSAKA`/`BANGKOK`/`PARIS`, `지참`/`수령` 모드, 시간대별 온도 곡선·4중 판정, `Stale` 재확인, 장소 상세·현장 후기)과 `../프로젝트 계획/`의 EnjoyTrip(`F01~F12`, `CT01~CT04`, `F1201~F1205`)을 **누락 없이 전부 완성**한다.
- **일정 기준 (주말 제외)**: `12/11(금)` 기반 구축(`W02`, `W10`) → `12/14(월)~18(금)` 평일 핵심 + 바이브코딩 일괄 구현 및 `12/18` 기능 마감(`W13`) → `12/21~22` 통합·리허설 → `12/23` 영상 → `12/24` 경진대회. (**주말 `12/12~13`, `12/19~20` 작업 배치 금지**)
- **조립 순서 (버리지 않고 순서만 배치)**:
  1. **Phase 1 · 핵심 척추 (`12/11~16`)**: `W02` DB/계약/Stub → `S01~S04` + **부산 TourAPI 실데이터** + Java 4중 판정·온도곡선 + 스냅샷(`Stale`/`409`) + Spring AI 연쇄 Tool End-to-End 완동작
  2. **Phase 2 · 프로토타입 전체 & 과제 완성 (`12/17~18`)**: **해외/후쿠오카 프리셋·Open-Meteo·환율(Fallback 포함)** + `SimpleVectorStore` RAG + 프로토타입 전체 UI(차트·지도·`S05~S07` 핫플/후기/장소상세/공지/게시판) + `F06` 뉴스 수집(Spring Batch 또는 스케줄러)
- **제외 경계 (`Won't Have`)**: 실시간 항공/숙소/티켓 결제, 실시간 유료 교통 호출, LLM 단독 수치 판정(Java 엔진 전용), 의료 처방 대체 (`F13` 일출일몰·`F14` 전기차는 선택).

## 2트랙 AI 협업 방식 (핵심 흡수 + 고속 바이브 코딩)
- **Track 1 · 핵심 학습 트랙 (내가 원리를 이해·설명할 영역)**:
  - 회원/JWT, 외부 API + Redis 차등 TTL 캐싱(`24h`/`3h`/`1h`), Java 콜드체인 판정/온도곡선 엔진, 스냅샷(`Stale`/`409`), Spring AI 연쇄 Tool & RAG.
  - DB·API 구조 변경이나 Track 1의 3개 이상 파일 작업 전에는 수정 계획과 파일 목록을 먼저 공유·승인받고, 구현 후 **핵심 흐름(`요청 → Controller → Service → Mapper/외부/AI → 응답`) 5줄 요약**을 남긴다.
- **Track 2 · 고속 완주 트랙 (AI 바이브 코딩으로 빠르게 완성할 영역)**:
  - `../ColdTrip-Prototype/` 화면(Vue 3 + Tailwind + 차트 + Leaflet) 전체 포팅, 다도시 시드 데이터, `S05~S07` CRUD(핫플레이스·후기·장소상세·공지·게시판), `F06` 뉴스 수집, 반복적인 DTO/Mapper XML.
  - Track 2 작업은 속도를 최우선으로 하여 **기능/화면 묶음 단위로 한 번에 구현**하고, `./gradlew check` 및 `npm run lint && npm run build`와 실제 화면 동작으로 검증한다.

## 아키텍처 & 프로토타입 포팅 기준
- **백엔드**: 기존 `global/`, `external/port/`, `simulation/` 뼈대를 유지하고, 도메인(`auth`, `place`, `trip`, `simulation`, `ai`, `community`, `news`)은 SSAFY 학습 패턴(`controller` → `service` → `mapper` + `dto`)으로 명료하게 작성한다.
- **프론트엔드**: `../ColdTrip-Prototype/`의 React/TS 코드는 복사하지 않고 **UI·레이아웃·차트·쉬운 한국어 문구 레퍼런스**로만 참고해 Vue 3.5(JS) + Pinia + Vue Router + Tailwind CSS + Leaflet으로 포팅한다. **계산/판정 로직(`coldChainEngine.ts`)은 백엔드로 일원화**한다.

## 디자인 스킬 (UI 작업)
- UI·프론트엔드 작업 전 [docs/design-skill.md](./docs/design-skill.md)의 스킬 실행 순서(Impeccable → Emil Kowalski → Oil UI → Vercel Web Design Guidelines)와 가드레일을 확인한다.
- 같은 해상도(viewport width)에서는 모든 페이지·섹션의 콘텐츠 좌우 폭과 좌우 여백을 공통 컨테이너 기준으로 동일하게 유지한다. 페이지별 임의 max-width·margin·padding으로 폭을 바꾸지 않는다.
- docs/design-skill.md의 Warm 팔레트는 제안이며, 현재 프로토타입은 정리된 cobalt slate 팔레트(Transit Cobalt #0F4C81, Safe Teal #0F766E, Caution Amber #92400E, Danger Coral #B91C1C)를 사용한다. 팔레트 전환은 별도 이슈에서 합의한다.
## 검증 명령 (해당 영역 코드 변경 시에만 실행, 설정 존재 시)
- 백엔드 코드 변경: `./gradlew check` (Windows: `.\gradlew.bat check`, 린트 미설정 시 `./gradlew test`)
- 프론트 코드 변경: `npm run lint && npm run build` (린트 미설정 시 `npm run build`)
- 빌드·테스트 실패 시 원인 진단부터 설명하고 확인 후 수정한다. `@Disabled` 추가나 검증 완화로 테스트를 억지 통과시키지 않는다.

## 프로젝트 고유 제약 (대안 우선)
- 영속성은 JPA(`@Entity`, `@Version`) 대신 `MyBatis`를, 외부 HTTP 호출은 `RestTemplate` 대신 `RestClient`를 사용한다.
- 온도·시간·규정 판정은 결정론적 Java 코드로만 처리한다(LLM에 수치·규정 판정 위임 금지).
- 단위 테스트에서는 실제 외부 API나 실 LLM 대신 Mock/Fake를 사용한다.

## 절대 금지 경계
- `main`, `develop` 직접 커밋·push 금지 (`type/kebab-case` 브랜치 사용, 커밋은 `type: 한글 작업 내용`).
- 승인 없이 `git push`, 신규 의존성 추가, `docker compose down -v` 실행 금지.
- `.env`·API 키 등 민감 정보 커밋 및 출력 금지.
