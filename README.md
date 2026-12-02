# ColdTrip (콜드트립)

> **냉장 의약품 휴대 여행자를 위한 여행 동선 및 귀국일 콜드체인 안전 플래너**  
> SSAFY 1학기 관통프로젝트 (EnjoyTrip 주제 확장 웹 서비스) · 2인 팀

---

## 📌 프로젝트 소개

인슐린, GLP-1(마운자로 등)처럼 `2~8℃` 냉장 보관이 필수인 주사제를 휴대하고 여행하는 수요가 늘고 있습니다.  
**ColdTrip**은 약을 수령한 시점부터 한국 집 냉장고에 넣기까지의 **시간·온도·규정 제약**을 시뮬레이션하여, 여행자가 30초 안에 변질 위험과 공항 마감 충돌을 비교하고 최적의 귀국일 동선을 결정할 수 있도록 돕는 서비스입니다.

- **지원 도시**: 후쿠오카(일본 · 핸드캐리 프리셋) / 부산(국내 · 한국관광공사 TourAPI 연동)
- **상세 기획·설계·컨벤션**: [📚 ColdTrip GitHub Wiki](https://github.com/medAndro/ColdTrip/wiki)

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
| **Backend** | Java, Spring Boot, MyBatis / Spring Data JPA, Spring AI, JUnit 5 |
| **Frontend** | Vue 3, Vue Router, Pinia, Tailwind CSS, 지도 SDK (또는 Leaflet) |
| **Database & Cache** | MySQL, Redis |
| **Infra** | Docker |
| **External API** | 한국관광공사 TourAPI, 경로 API(Google Routes / 국내 길찾기), Open-Meteo, 환율 API |

---

## 👥 팀원 & 역할 분담

<table>
  <tr>
    <td align="center" width="50%">
      <a href="https://github.com/SWWWin">
        <img src="https://avatars.githubusercontent.com/u/99888873?v=4" width="96" alt="심수민 (@SWWWin)" /><br />
        <sub><b>심수민 (@SWWWin)</b></sub>
      </a><br />
      <sub>여행 도메인 · 외부 API 정합성(Redis 캐싱 · Fallback)</sub>
    </td>
    <td align="center" width="50%">
      <a href="https://github.com/medAndro">
        <img src="https://avatars.githubusercontent.com/u/88672474?v=4" width="96" alt="장지형 (@medAndro)" /><br />
        <sub><b>장지형 (@medAndro)</b></sub>
      </a><br />
      <sub>콜드체인 판정 엔진 · 스냅샷 정합성 · Spring AI</sub>
    </td>
  </tr>
</table>

| 담당 | 백엔드 핵심 모듈 | 프론트엔드 (Vue 3) |
| --- | --- | --- |
| **심수민** ([@SWWWin](https://github.com/SWWWin)) | 회원 인증, 장소·동선 CRUD, 외부 API 연동 + Redis 차등 TTL 캐싱(`24h`/`3h`/`1h`) + 장애 Fallback | `/login`, `/explore` |
| **장지형** ([@medAndro](https://github.com/medAndro)) | 콜드체인·동선 4중 제약 판정 엔진, 확정 스냅샷 정합성(`Stale` 감지 · `@Version` 낙관적 락), Spring AI 브리핑·RAG·Redis 중복호출 락 | `/simulator`, `/my-trips` |

---

## 🤝 Git & 협업 규칙 요약

- **브랜치 전략**: `main` (배포) / `develop` (개발 통합) / `feat/*`, `fix/*`, `refactor/*`, `docs/*`, `chore/*`, `test/*`, `hotfix/*`
  - `main`, `develop` 직접 push 금지 (최소 1명 리뷰 후 `develop`은 **Squash Merge**)
- **커밋 컨벤션**: `type: 한글 작업 내용` (예: `feat: 외부 기온 API 연동`)
- **PR 제목**: `[Type] 작업 내용` (예: `[Feat] 콜드체인 시뮬레이션 구현`)

자세한 컨벤션과 개발 로드맵은 **[GitHub Wiki](https://github.com/medAndro/ColdTrip/wiki)** 를 참고해 주세요.
