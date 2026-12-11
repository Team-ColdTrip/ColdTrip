# ColdTrip 개발 로드맵 & 2트랙 AI 완주 가이드 (주말 제외 평일 일정)

> **목표**: `../ColdTrip-Prototype/`에 나온 **모든 화면과 기능(다도시·후쿠오카 포함, 지참/수령, 온도 곡선 차트, Stale 재확인, 장소 상세·후기)**과 `../프로젝트 계획/`의 **EnjoyTrip 필수·Spring AI 요건(`F01~F12`, `CT01~CT04`, `F1201~F1205`)**을 버리지 않고 전부 완성합니다.  
> **방법**: **주말(`12/12~13`, `12/19~20`)을 제외**하고, 핵심 도메인은 원리를 흡수하며 만들고(Track 1), UI 포팅·다도시 시드·반복 CRUD는 AI 바이브 코딩(Track 2)으로 속도를 극대화합니다.

---

## 1. 2트랙 작업 전략 (완전 구현 + 학습 + 속도)

| 트랙 | 대상 영역 | 작업 방식 |
| --- | --- | --- |
| **Track 1 · 핵심 학습** | 인증/JWT, 외부 API + Redis 차등 TTL(`24h/3h/1h`), Java 4중 판정·온도곡선 엔진, 스냅샷(`Stale`/`409`), Spring AI 연쇄 Tool + `SimpleVectorStore` RAG | 계획 먼저 공유 → 구현 → **5줄 흐름 요약**으로 원리 이해 및 테스트 검증 |
| **Track 2 · 고속 바이브 코딩** | `ColdTrip-Prototype` 전체 화면(Vue 3 + Tailwind + 차트 + Leaflet) 포팅, 다도시 시드(`BUSAN`/`FUKUOKA`/`TOKYO`/`OSAKA`/`BANGKOK`/`PARIS`), `S05~S07` CRUD(핫플·후기·장소상세·공지·게시판), `F06` 뉴스 수집(Batch/스케줄러) | 화면/기능 묶음 단위로 빠르게 일괄 구현 → `check`/`lint`/`build` + 화면 클릭 검증 |

---

## 2. 프로토타입(`ColdTrip-Prototype`) ↔ 본 프로젝트 100% 매핑

| 프로토타입 화면/모듈 | 본 프로젝트 (`ColdTrip`) 경로/모듈 | 구현 목표 |
| --- | --- | --- |
| `HomePage`, `LoginPage` | `/` · `/login` (`S01`) | 여행 랜딩 + 회원가입·JWT 로그인 + 기본 보냉 장비 설정 |
| `PlanWizardPage` + `RouteMap` | `/explore` (`S02`) | 국내(`부산` TourAPI) + 해외(`후쿠오카/도쿄/오사카/방콕/파리`) 선택, `지참`/`수령` 모드, 동선/체류 편집 + Leaflet 지도 |
| `ReportPage` + `ThermalCorridorChart` | `/simulator` (`S03`) | Java 4중 판정·시간대별 온도 곡선·장비/지연 비교·체크리스트·Spring AI 연쇄 Tool & RAG 코치 |
| `TripsPage` | `/my-trips` (`S04`) | 불변 스냅샷 저장/조회, 기온·환율 변동 시 `Stale` 재확인 배지, `version` 낙관적 락(`409`) |
| `ReviewsPage` + `F05` | `/hotplaces` (`S05`) | 지도 좌표·사진 기반 핫플레이스 & 현장 후기 등록/조회 |
| `PlaceDetailPage` | `/places/:placeId` | 장소 상세, AI 종합 요약, 현장 후기 작성/조회 |
| `F09`, `F10` | `/notices` (`S06`) · `/community` (`S07`) | 관리자 공지 CRUD + 회원 공유게시판 CRUD |
| `src/engine/coldChainEngine.ts` | 백엔드 `simulation/` | **프론트 계산 제거 → Java 엔진으로 통합** (`ColdChainTimelineService` + 온도곡선·보냉·면세 판정) |

---

## 3. `12/11 ~ 12/24` 주말 제외 평일 실행표 (전체 완성 기준)

### `12/11(금)` — 기반 완공 (`W02`, `W10`)
- **공통 (`W02`)**:
  - `docker/mysql/init.sql` 전체 스키마 작성 (`member`, `spot`, `trip_plan`, `trip_stop`, `saved_trip`, `hotplace`, `place_review`, `notice`, `post`, `travel_news`) + 부산·해외(후쿠오카/도쿄/오사카/방콕/파리) 초기 시드 삽입
  - `application.yml` MyBatis/Security/JWT/Redis 기본 설정 + `StubExternalDataAdapter`
  - Vue 전체 라우터(`/`, `/login`, `/explore`, `/simulator`, `/my-trips`, `/hotplaces`, `/places/:placeId`, `/notices`, `/community`), Pinia, Axios, Tailwind CSS, Leaflet 기본 세팅
- **장지형 (`W10`)**: Spring AI 의존성 연결 및 모델 1회 구조화 응답 + 폴백 조기 검증

### `12/12(토) ~ 12/13(일)` — **주말 휴식 (일정 없음)**

### `12/14(월) ~ 12/18(금)` — 평일 집중 개발 (낮 `W17`/`W18` 참여 + 저녁 Track 1/Track 2 병행)
- **`12/14(월)`**:
  - 심수민: `W03` 회원·JWT(`S01`) + `W04` 부산 TourAPI·Open-Meteo·환율 연동 착수
  - 장지형: `W08` Java 콜드체인 4중 판정 + 시간대별 온도곡선 샘플 API(`POST /api/v1/simulations`)
- **`12/15(화)`**:
  - 심수민: `W04` Redis 차등 TTL 캐싱(`24h/3h/1h`) + 장애 Fallback 완료, `W05` 착수
  - 장지형: `W08` 전후 동선 비교 + 해외(`후쿠오카/도쿄/오사카/방콕/파리`)·`지참/수령` 판정 포함 완료
- **`12/16(수)`**:
  - 심수민: `W05` `/explore` 프로토타입 5단계 위자드·동선 편집·Leaflet 지도 포팅
  - 장지형: `W09` `/simulator` 온도 차트·비교 UI + `/my-trips` 스냅샷(`Stale`·`409` 락) 포팅 및 API 연결
- **`12/17(목)`**:
  - 심수민: `W05` 완료 + **Track 2 바이브코딩**으로 `W06` `/hotplaces` & `/places/:placeId` 일괄 구현
  - 장지형: `W09` 완료 + `W11` Spring AI 연쇄 Tool(`검색 → 재평가`) + `SimpleVectorStore` RAG·폴백 구현
- **`12/18(금)` — 기능 마감 (`W13`)**:
  - 심수민: **Track 2 바이브코딩**으로 `W07` `/notices`, `/community` + `/` 랜딩·공통 레이아웃 마무리
  - 장지형: `W11` 완료 + **Track 2** `W12` `F06` 뉴스 수집(Spring Batch 또는 일간 스케줄러 + RAG 색인) 완성
  - 공통: **`W13` 전체 기능 1차 마감 & 부산/해외 시연 동선 점검**

### `12/19(토) ~ 12/20(일)` — **주말 휴식 (일정 없음)**

### `12/21(월) ~ 12/24(목)` — 통합 · 증빙 · 발표
- **`12/21(월)`**: `W19` 과목평가 후 `W20` 선택 기능(`F12` 사진 포함, `F13~F14` 제외) 정리 + `W14` 전체 통합 시작
- **`12/22(화)`**: `W14` 부산(실데이터) & 해외(후쿠오카/도쿄) 정상/장애 시연 통합 테스트, 배포·리허설 (`./gradlew check`, `npm run lint && npm run build`)
- **`12/23(수)`**: `W15` 시연영상·발표자료 완성 + Spring AI 증빙 4종 캡처 (`Java 코드`, `프롬프트`, `Tool 호출 로그`, `UI 비교/폴백`)
- **`12/24(목)`**: `W16` 관통 프로젝트 경진대회
