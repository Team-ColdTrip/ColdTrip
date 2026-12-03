# ColdTrip (콜드트립)

> **냉장 의약품 휴대 여행자를 위한 여행 동선 및 귀국일 콜드체인 안전 플래너**  
> SSAFY 1학기 관통프로젝트 (EnjoyTrip 주제 확장 웹 서비스) · 2인 팀

---

## 📌 프로젝트 소개

인슐린, GLP-1(마운자로 등)처럼 `2~8℃` 냉장 보관이 필수인 주사제를 휴대하고 여행하는 수요가 늘고 있습니다.  
**ColdTrip**은 약을 수령한 시점부터 한국 집 냉장고에 넣기까지의 **시간·온도·규정 제약**을 시뮬레이션하여, 여행자가 30초 안에 변질 위험과 공항 마감 충돌을 비교하고 최적의 귀국일 동선을 결정할 수 있도록 돕는 서비스입니다.

- **지원 도시**: 후쿠오카(일본 · 핸드캐리 프리셋) / 부산(국내 · 한국관광공사 TourAPI 연동)
- **상세 기획·설계·컨벤션**: [📚 ColdTrip GitHub Wiki](https://github.com/Team-ColdTrip/ColdTrip/wiki)

---

## 🧭 대표 사용자 흐름 (4단계)

1. **로그인 (`/login`)**: 회원가입·로그인 및 기본 보냉 장비 설정
2. **장소 탐색·동선 설계 (`/explore`)**: 도시 선택 → 숙소·수령 거점·관광지 검색 및 방문 순서·체류시간 편집
3. **콜드체인 시뮬레이션 (`/simulator`)**: 수령 시점(`11:00` / `13:30` / `16:00`)·보냉 장비·수량 전환 → 변질·마감 판정 및 Spring AI 해결 브리핑 확인 → 확정 저장
4. **내 안전 일정함 (`/my-trips`)**: 확정된 불변 스냅샷 조회, 재조회 시 기온·환율 변동(`Stale`) 여부 확인, 수정·삭제

---

## 🛠 기술 스택

| 구분 | 기술 |
| --- | --- |
| **Backend** | Java 21 LTS, Spring Boot `4.2.0` (Gradle), MyBatis `4.1.0`, Spring AI `2.1.0` (`SimpleVectorStore` · OpenAI 호환), JWT, JUnit 5 |
| **Frontend** | Node `24 LTS`, Vue `3.5` (JavaScript), Vue Router, Pinia, Tailwind CSS, Leaflet + OpenStreetMap *(우선 적용)* |
| **Database & Cache** | MySQL `8.4 LTS`, Redis `7.4` |
| **Infra** | Docker |
| **External API** | 한국관광공사 TourAPI, 경로 API(Google Routes / 국내 길찾기), Open-Meteo, 환율 API |

---

## 👥 팀원 & 역할 분담

| 팀원 | Backend 핵심 모듈 | Frontend (Vue 3) |
| :---: | --- | --- |
| <a href="https://github.com/SWWWin"><img src="https://avatars.githubusercontent.com/u/99888873?v=4" width="84" alt="심수민 (@SWWWin)" /><br /><b>심수민</b><br /><sub>`@SWWWin`</sub></a> | **여행 도메인 · 외부 API 정합성**<br>• 회원 인증, 장소·동선 CRUD<br>• 외부 API 연동 + Redis 차등 TTL 캐싱 (`24h`/`3h`/`1h`)<br>• 외부 API 장애 Fallback | `/login`<br>`/explore` |
| <a href="https://github.com/medAndro"><img src="https://avatars.githubusercontent.com/u/88672474?v=4" width="84" alt="장지형 (@medAndro)" /><br /><b>장지형</b><br /><sub>`@medAndro`</sub></a> | **콜드체인 판정 엔진 · 스냅샷 · Spring AI**<br>• 콜드체인·동선 4중 제약 판정 엔진<br>• 확정 스냅샷 정합성 (`Stale` 감지 · `version` 낙관적 락)<br>• Spring AI 브리핑 · `SimpleVectorStore` RAG · Redis 락 | `/simulator`<br>`/my-trips` |

---

## 🤝 Git & 협업 규칙 요약

- **브랜치 전략**: `main` (배포) / `develop` (개발 통합) / `feat/*`, `fix/*`, `refactor/*`, `docs/*`, `chore/*`, `test/*`, `hotfix/*`
  - `main`, `develop` 직접 push 금지 (최소 1명 리뷰 후 `develop`은 **Squash Merge**)
- **커밋 컨벤션**: `type: 한글 작업 내용` (예: `feat: 외부 기온 API 연동`)
- **PR 제목**: `[Type] 작업 내용` (예: `[Feat] 콜드체인 시뮬레이션 구현`)

자세한 컨벤션과 개발 로드맵은 **[GitHub Wiki](https://github.com/Team-ColdTrip/ColdTrip/wiki)** 를 참고해 주세요.

---

## 🤖 AI 페어 프로그래밍 원칙 (with [AGENTS.md](./AGENTS.md))

ColdTrip은 AI가 생성한 코드를 읽지도 않고 수락하는 **맹목적 바이브 코딩을 지양**하고, 사람이 설계·검증 주권을 갖는 **AI 페어 프로그래밍**으로 개발합니다.

> *"AI는 배율기입니다. 프로세스 없는 AI는 혼돈만 가속하지만, 명확한 원칙과 검증 루프 위의 AI는 학습과 완성도를 동시에 끌어올립니다."*

### 바이브 코딩 vs. ColdTrip 개발 방식

| 구분 | 맹목적 바이브 코딩 | ColdTrip (사람 주도 · AI 보조) |
| --- | --- | --- |
| **사람의 역할** | AI 출력 무비판 수락 | 요구사항 정의 · 아키텍처 결정 · 코드 리뷰 |
| **작업 순서** | "그냥 만들어줘" 즉시 생성 | **계획 공유 → 검토·승인 → 구현** ([AGENTS.md](./AGENTS.md)) |
| **품질 관문** | 화면만 동작하길 기대 | **JUnit 5**(경계값·동시성·Fallback) + 빌드·린트 + **PR 상호 승인** |
| **디버깅** | 에러만 붙여 "고쳐줘" 반복 | **원인 진단 확인 → 수정 → 테스트 재검증** |
| **아키텍처** | AI 편의대로 우연히 형성 | 의도적 분리 (`ExternalDataPort` 계약 · 결정론 엔진 vs. Spring AI) |
| **문서화** | 의사결정 근거 부재 | 기술 선택 이유·트러블슈팅·공식 규정 근거 [Wiki](https://github.com/Team-ColdTrip/ColdTrip/wiki) 기록 |

### 주니어 학습 · 역량 어필을 위한 실행 습관
- **핵심 도메인 소유권**: 두 팀원 모두 담당 백엔드 모듈(외부 API 정합성·Redis 캐싱·콜드체인 판정 엔진·스냅샷/락·Spring AI)의 동작 원리를 설명할 수 있는 코드만 병합합니다.
- **프론트엔드 효율화**: 담당 Vue 3 화면(각 2페이지)은 공통 API 규격과 컨벤션 안에서 AI 도구를 적극 활용해 빠르게 구축하되, 라우팅·상태 흐름은 직접 검증합니다.
- **최소 고밀도 하네스 운영**: [AGENTS.md](./AGENTS.md)에 검증 명령, 금지 경계, 비자명한 제약(`MyBatis`, `RestClient`, 결정론 판정 분리)만 압축해 AI 오작동과 과잉 탐색을 방지합니다.
