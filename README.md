# ColdTrip · 콜드트립

**SSAFY 1학기 관통 프로젝트 · EnjoyTrip 자율 도메인 · 2인 팀**

냉장 의약품을 가지고 여행할 때, 마지막 경유지를 들러도 보냉 시간과 공항 도착 시간을 지킬 수 있을까? ColdTrip은 약을 챙기거나 수령한 시점부터 귀가까지의 동선을 계산하고, 일정에서 먼저 조정할 구간을 보여 주는 여행 시뮬레이터입니다.

![ColdTrip 서비스 홈](docs/screenshots/final-home.png)

<a id="section-0"></a>

## 📚 목차

[서비스 한눈에 보기](#section-1) · [주요 기능](#section-2) · [시스템 구조](#section-3) · [데이터 모델](#section-4) · [AI와 외부 데이터](#section-5) · [기술 스택](#section-6) · [저장소 구성](#section-7) · [로컬 실행](#section-8) · [검증과 배포](#section-9) · [팀과 협업](#section-10) · [관련 문서](#section-11)

<a id="section-1"></a>

## 🧊 서비스 한눈에 보기

| 여행 조건 | 지원 범위 |
|---|---|
| 도시 | 부산 · 후쿠오카 · 도쿄 · 오사카 · 방콕 · 파리 |
| 의약품 운반 | **지참**은 이미 들고 다닌 시간을 포함하고, **수령**은 수령지에서 출발할 때부터 계산합니다. |
| 동선 | 방문 순서, 체류 시간, 실내외 환경, 보냉 장비와 항공 일정을 반영합니다. |
| 결과 | 시간대별 예상 온도와 공항 도착 여유를 확인하고 원래 동선과 대안을 비교합니다. |

<a id="section-2"></a>

## 🧳 주요 기능

### 여행 조건 입력

첫 질문은 도시와 장소를 한 문장으로 적는 방식과 직접 설정하는 방식을 함께 제공한다.

![여행 구간 입력창과 오사카·후쿠오카 예문](docs/screenshots/report/quick.png)

<details>
<summary>단계별 화면 펼치기 · AI 해석 / 직접 설정 / 지참·수령 / 약 상태 / 보냉 장비</summary>

여행지·출발지·직행·출발 시각을 추출했다. 문장에 들어 있어도 확정하지 못한 도착지는 다시 묻는다.

![오사카 예문에서 10개 조건 중 4개를 확인하고 도착지를 다시 묻는 화면](docs/screenshots/report/parsed.png)

수동 입력 화면의 초기 상태. 기온에 붙은 ‘대체’ 표시로 예보 조회 여부를 알린다.

![도시별 기온 카드와 출발 날짜·시각 및 장소 선택 영역](docs/screenshots/report/manual.png)

지참은 출발 전 휴대 시간까지, 수령은 수령지에서 출발한 뒤부터 계산한다.

![출발 시 지참과 이동 중 수령을 선택하는 두 카드](docs/screenshots/report/stage2.png)

약 종류와 상태를 분리해 선택한 조건을 리포트에서 다시 확인할 수 있도록 했다.

![약 종류와 개봉 여부 및 수량을 입력하는 세 번째 단계](docs/screenshots/report/stage3.png)

보냉 장비를 선택하면 해당 장비의 온도 모델을 사용한다.

![일반 보냉백과 아이스팩이 선택된 장비 화면](docs/screenshots/report/stage4.png)

</details>

### 장소 검색과 동선 편집

왼쪽 목록의 번호와 오른쪽 핀의 번호가 대응한다. 시연에서는 두 장소 사이에 경유지를 두지 않았다.

![난바와 오사카 성을 1번과 2번으로 표시한 오사카 지도](docs/screenshots/report/stage5.png)

<details>
<summary>단계별 화면 펼치기 · 장소 검색</summary>

같은 검색어에 여러 후보가 나올 때 주소를 확인하고 목적지를 지정한다.

![오사카성 검색어에 대해 주소와 선택 버튼을 제공하는 장소 검색 창](docs/screenshots/report/search.png)

</details>

### 리포트와 조건 비교

리포트 상단에서 입력 요약, 예상 온도 범위, 판정과 설명의 근거를 확인한다.

![오사카 일정의 최고 기온 12.2℃와 약 온도 4.5~5.0℃가 표시된 리포트](docs/screenshots/report/result.png)

<details>
<summary>단계별 화면 펼치기 · 온도 곡선 / 장비 비교</summary>

경과 시간에 따라 예상 온도가 완만하게 낮아진다. 차트를 클릭하거나 방향키로 표본을 탐색할 수 있다.

![경과 시간 0~10분의 약 온도 곡선과 2~8℃ 기준 영역](docs/screenshots/report/curve.png)

보냉 장비, 가정한 상황, 경유지 순서와 체류 시간을 바꾸는 기능을 결과 아래에서 제공한다.

![리포트에서 펼친 장비 비교와 조건 변경 메뉴](docs/screenshots/report/compare.png)

</details>

### 로그인과 내 일정

저장된 일정을 선택하면 현재 조건과의 일치 여부와 당시 계산 결과를 함께 보여 준다.

![오사카 일정 목록과 저장 당시 및 최신 조건이 일치하는 상세 화면](docs/screenshots/report/trips.png)

<details>
<summary>단계별 화면 펼치기 · 인증</summary>

이메일 가입과 로그인, 소셜 인증 진입점을 한 화면에 배치했다.

![카카오·네이버·Google 버튼과 이메일 로그인 양식](docs/screenshots/report/login.png)

</details>

### 현장 후기와 여행 정보

여행자는 장소 단위로 이용 후기를 찾고, 원하는 도시와 장소 유형으로 범위를 좁힌다.

![도시별 필터와 장소 사진이 있는 현장 후기 목록](docs/screenshots/report/reviews.png)

<details>
<summary>단계별 화면 펼치기 · 장소 상세 / 뉴스</summary>

목록에서 장소를 열면 주소와 지도 위치를 확인하고 해당 장소로 여행 안전 체크를 시작할 수 있다.

![간사이 국제공항 상세의 대표 사진과 위치 지도](docs/screenshots/report/airport.png)

지역을 선택해 관련 소식을 좁히고 발행 기관의 원문을 확인할 수 있다.

![탐색 화면 아래의 여행·규정 소식과 지역 선택 메뉴](docs/screenshots/report/news.png)

</details>

<a id="section-3"></a>

## 🏗️ 시스템 구조

[![ColdTrip 시스템 구조도. Vue 화면, Spring Boot 판정·AI 모듈, 저장소, 외부 API와 개발·검증 흐름](docs/images/system-architecture.png)](docs/images/system-architecture.png)

탐색 화면에서 계산을 요청하면 서버가 경로 시간과 기온을 조회하고 Java 엔진이 구간별 예상 온도와 판정을 반환합니다. AI 코치도 대안 경로를 같은 엔진으로 다시 계산합니다. 저장 시에는 일정 서비스가 MyBatis를 통해 MySQL에 입력과 결과를 함께 기록합니다.

<a id="section-4"></a>

## 🗃️ 데이터 모델

![회원, 여행 계획, 경유지, 장소, 저장 스냅샷, 후기 사이의 관계를 나타낸 ERD](docs/images/core-erd.svg)

- **여행 경로** — `trip_stop`이 계획과 장소를 연결합니다. 계획 안에서 방문 순서가 중복되지 않도록 `(trip_plan_id, order_no)`에 고유 제약을 둡니다.
- **저장한 결과** — `saved_trip`은 회원별 입력·결과 스냅샷과 버전을 보관합니다. 계획 연결이 해제되어도 저장 당시 결과를 읽을 수 있습니다.
- **현장 후기** — 한 장소에 여러 회원이 후기를 남길 수 있습니다. `place_review_summary`는 장소 ID를 기본 키로 사용해 장소마다 요약 한 건을 관리합니다.

그림은 여행과 후기 흐름에 쓰이는 핵심 테이블을 보여 줍니다. 공지·뉴스를 포함한 전체 테이블과 제약은 [MySQL 스키마](docker/mysql/init.sql)에서 확인할 수 있습니다.

### 테이블별 컬럼과 제약

<details>
<summary>member</summary>

```sql
CREATE TABLE member (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(254) NULL,
    password_hash VARCHAR(255) NULL,
    nickname VARCHAR(50) NOT NULL,
    provider VARCHAR(10) COLLATE utf8mb4_0900_bin NOT NULL DEFAULT 'email',
    provider_subject VARCHAR(255) COLLATE utf8mb4_0900_bin,
    role VARCHAR(16) NOT NULL DEFAULT 'MEMBER',
    default_gear_code VARCHAR(32),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    auth_version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_member_email UNIQUE (email),
    CONSTRAINT uq_member_provider_identity UNIQUE (provider, provider_subject),
    CONSTRAINT chk_member_credentials CHECK (
        (provider = 'email' AND email IS NOT NULL AND password_hash IS NOT NULL AND provider_subject IS NULL)
        OR (provider IN ('google', 'kakao', 'naver') AND email IS NULL AND password_hash IS NULL
            AND provider_subject IS NOT NULL)
    )
);
```

</details>

<details>
<summary>spot</summary>

```sql
CREATE TABLE spot (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    city_code VARCHAR(16) NOT NULL,
    title VARCHAR(180) NOT NULL,
    content_type SMALLINT UNSIGNED,
    place_type VARCHAR(24) NOT NULL,
    category VARCHAR(16) NOT NULL,
    lat DECIMAL(9, 6) NOT NULL,
    lng DECIMAL(9, 6) NOT NULL,
    address VARCHAR(255),
    image_url VARCHAR(2048),
    source VARCHAR(24) NOT NULL,
    source_id VARCHAR(80) NOT NULL,
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_spot_source UNIQUE (source, source_id),
    INDEX idx_spot_city_type (city_code, content_type),
    INDEX idx_spot_city_category (city_code, category)
);
```

</details>

<details>
<summary>trip_plan</summary>

```sql
CREATE TABLE trip_plan (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(120) NOT NULL,
    city_code VARCHAR(16) NOT NULL,
    mode VARCHAR(20) NOT NULL,
    starts_at DATETIME(6),
    ends_at DATETIME(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT chk_trip_plan_mode CHECK (mode IN ('BRING_RETURN', 'PICKUP_RETURN')),
    CONSTRAINT fk_trip_plan_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);
```

</details>

<details>
<summary>trip_stop</summary>

```sql
CREATE TABLE trip_stop (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    trip_plan_id BIGINT UNSIGNED NOT NULL,
    spot_id BIGINT UNSIGNED NOT NULL,
    order_no SMALLINT UNSIGNED NOT NULL,
    stay_minutes INT UNSIGNED NOT NULL,
    CONSTRAINT uq_trip_stop_order UNIQUE (trip_plan_id, order_no),
    CONSTRAINT chk_trip_stop_order CHECK (order_no > 0),
    CONSTRAINT fk_trip_stop_plan FOREIGN KEY (trip_plan_id) REFERENCES trip_plan (id) ON DELETE CASCADE,
    CONSTRAINT fk_trip_stop_spot FOREIGN KEY (spot_id) REFERENCES spot (id)
);
```

</details>

<details>
<summary>saved_trip</summary>

```sql
CREATE TABLE saved_trip (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    trip_plan_id BIGINT UNSIGNED,
    member_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(120) NOT NULL,
    input_snapshot JSON NOT NULL,
    result_snapshot JSON NOT NULL,
    version INT UNSIGNED NOT NULL DEFAULT 0,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_saved_trip_member_created (member_id, created_at),
    CONSTRAINT fk_saved_trip_plan FOREIGN KEY (trip_plan_id) REFERENCES trip_plan (id) ON DELETE SET NULL,
    CONSTRAINT fk_saved_trip_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);
```

</details>

<details>
<summary>hotplace</summary>

```sql
CREATE TABLE hotplace (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    member_id BIGINT UNSIGNED NOT NULL,
    city_code VARCHAR(16) NOT NULL,
    title VARCHAR(180) NOT NULL,
    description TEXT,
    category VARCHAR(24) NOT NULL DEFAULT 'ATTRACTION',
    lat DECIMAL(9, 6) NOT NULL,
    lng DECIMAL(9, 6) NOT NULL,
    image_url VARCHAR(2048),
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX idx_hotplace_city_created (city_code, created_at),
    INDEX idx_hotplace_city_category (city_code, category),
    CONSTRAINT fk_hotplace_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);
```

</details>

<details>
<summary>place_review</summary>

```sql
CREATE TABLE place_review (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    spot_id BIGINT UNSIGNED NOT NULL,
    member_id BIGINT UNSIGNED NOT NULL,
    rating TINYINT UNSIGNED NULL,
    content TEXT NOT NULL,
    tags VARCHAR(255) NULL,
    warning_flag TINYINT(1) NOT NULL DEFAULT 0,
    classification_source VARCHAR(16) NOT NULL DEFAULT 'RULE',
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT chk_place_review_rating CHECK (rating BETWEEN 1 AND 5),
    INDEX idx_place_review_spot_created (spot_id, created_at),
    CONSTRAINT fk_place_review_spot FOREIGN KEY (spot_id) REFERENCES spot (id) ON DELETE CASCADE,
    CONSTRAINT fk_place_review_member FOREIGN KEY (member_id) REFERENCES member (id) ON DELETE CASCADE
);
```

</details>

<details>
<summary>notice</summary>

```sql
CREATE TABLE notice (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    author_id BIGINT UNSIGNED,
    title VARCHAR(180) NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_notice_author FOREIGN KEY (author_id) REFERENCES member (id) ON DELETE SET NULL
);
```

</details>

<details>
<summary>post</summary>

```sql
CREATE TABLE post (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    author_id BIGINT UNSIGNED NOT NULL,
    title VARCHAR(180) NOT NULL,
    content TEXT NOT NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_post_author FOREIGN KEY (author_id) REFERENCES member (id) ON DELETE CASCADE
);
```

</details>

<details>
<summary>travel_news</summary>

```sql
CREATE TABLE travel_news (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    city_code VARCHAR(16),
    title VARCHAR(255) NOT NULL,
    title_ko VARCHAR(255) NULL,
    summary_ko TEXT NULL,
    url VARCHAR(700) COLLATE utf8mb4_bin NOT NULL,
    source VARCHAR(120) NOT NULL,
    published_at DATETIME(6),
    collected_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT uq_travel_news_url UNIQUE (url)
);
```

</details>

<details>
<summary>place_review_summary</summary>

```sql
CREATE TABLE place_review_summary (
    spot_id BIGINT UNSIGNED PRIMARY KEY,
    revision CHAR(64) NOT NULL,
    summary VARCHAR(300) NOT NULL,
    FOREIGN KEY (spot_id) REFERENCES spot(id) ON DELETE CASCADE
);
```

</details>

<a id="section-5"></a>

## 🤖 AI와 외부 데이터

| 적용 위치 | 구현 |
|---|---|
| 빠른 설정 | 모델이 여행 문장에서 도시와 일정 조건을 추출합니다. 사용자는 해석된 조건을 확인하고 수정합니다. |
| 실내 대안 코치 | Spring AI의 도구 호출로 후보를 조회하고 동선을 재계산합니다. 모델은 계산된 원안과 대안의 차이를 설명합니다. |
| 규정 질의와 리포트 | 지역·출처·검증일을 붙인 운반 지침을 SimpleVectorStore에서 검색합니다. 검색 결과를 답변의 근거로 제공합니다. |
| 현장 후기와 뉴스 | 장소별 최근 후기에서 연락처를 가린 뒤 방문 경험을 요약합니다. 여행 뉴스는 승인된 피드에서 수집해 한국어 제목·요약을 만들고 검색용으로 색인합니다. |
| 모델 라우팅 | 운영 설정에 지정한 우선순위와 비용 조건에 따라 모델을 선택하고 호출 실패 시 후순위 모델을 시도합니다. |

관광지·경로·기온·환율 조회는 외부 어댑터가 담당합니다. Redis에는 경로 24시간, 환율 3시간, 기온 1시간, 장소 검색 10분의 만료 시간을 적용합니다. 외부 호출 실패로 사용한 대체값은 캐시에 기록하지 않아 다음 조회에서 정상 데이터를 다시 받을 수 있습니다. [외부 API 및 생성형 AI 활용 보고서](docs/external-api-ai-usage.md)

<details>
<summary>장소 검색 · 직접 입력 · 외부 API 장애 처리</summary>

`/explore`에서 출발지·경유지·목적지를 지정합니다. `GET /api/v1/places`는 한국관광공사 국문 관광정보 서비스(TourAPI)에서 국내 장소를 찾으며 `city`(예: `BUSAN`), `contentType`, `q`로 검색 범위를 좁힐 수 있습니다. 관광 유형을 지정하지 않은 검색에서 TourAPI에 이름이 일치하는 장소가 없으면 Geoapify의 국내 장소로 보완합니다. `GET /api/v1/places/autocomplete?q=...`는 Geoapify로 해외 주소와 장소를 검색합니다.

장소 API는 `data`에 장소명, 주소, 좌표, 출처와 외부 장소 ID를 담아 반환합니다. `source`는 `TOUR_API`, `GEOAPIFY`, `GOOGLE_PLACES`, `CUSTOM`을 지원하며, `externalId`는 해당 서비스의 장소 ID 또는 사용자 지정 장소의 안정 ID입니다. 국내 TourAPI 결과에는 사진(`photo`)이 함께 오고, 해외 Geoapify 결과의 사진은 `GET /api/v1/places/photos?placeIds=...`로 최대 6곳까지 한 번에 조회합니다. 사진이 없거나 조회에 실패하면 화면은 장소 유형별 기본 이미지를 표시합니다. S-15 장소 검색에는 별도의 DB 스키마 변경이나 마이그레이션이 필요하지 않습니다.

저장소 루트의 `.env`에 국내 검색용 `TOUR_API_KEY`와 해외 검색용 `GEOAPIFY_API_KEY`를 설정한 뒤 백엔드를 재시작합니다. Google Places API(New)를 함께 쓰려면 `GOOGLE_PLACES_API_KEY`를 별도로 설정합니다. Google 결과를 우선 사용하고 키가 없거나 실패하면 Geoapify로 대체합니다. `GET /api/v1/places/nearby?lat=...&lng=...&category=ATTRACTION`은 동선 주변 10km의 장소를 최대 12곳 반환합니다. 장소 추가 모달과 현장 후기의 새 장소 등록에서는 지도 클릭·마커 드래그로 직접 좌표를 지정할 수도 있습니다. `TOUR_API_KEY`는 [공공데이터포털의 한국관광공사 국문 관광정보 서비스](https://www.data.go.kr/data/15101578/openapi.do?recommendDataYn=Y)에서 발급받습니다. 검색 결과가 없거나 제공자에 연결하지 못해도 장소 이름을 직접 입력할 수 있습니다. 직접 지정한 장소는 선택한 좌표와 사용자가 입력한 이름·유형·메모를 저장합니다.

### W04 외부 API 활성화와 장애 처리

기본 설정에서는 `StubExternalDataAdapter`를 사용하므로 테스트에서 외부 네트워크를 호출하지 않습니다.
실제 Open-Meteo·Frankfurter·OSRM 및 Redis 캐싱을 사용하려면 실행 환경에
`COLDTRIP_EXTERNAL_ENABLED=true`를 설정합니다.

시뮬레이션 한 건의 기온·환율·모든 경로 조회는 before/after를 포함해 **총 3초의 시간 예산**을
공유합니다. 개별 API는 최대 1.5초, Redis 접근은 최대 100ms를 기다리며 항상 남은 총예산을
우선합니다. 예산을 소진하면 남은 외부 I/O를 시작하지 않고 `degradedMode=true`로 계산을 이어갑니다.
이 예산은 외부 I/O 대기를 제한하며, Java 계산·HTTP 전송·LLM 응답까지 포함한 전체 응답 SLA는 아닙니다.

공급자 조회가 실패하면 **현재 시뮬레이션에서만** 해당 공급자의 재호출을 건너뜁니다.
예산이 남아 있으면 실패 후에도 정상 Redis 캐시를 먼저 사용합니다. 다음 요청은 즉시 외부 조회를
다시 시도하며 다른 동시 요청과 실패 기록을 공유하지 않습니다. 전역 30초 cooldown은 사용하지 않습니다.
Redis 자체가 실패하거나 지연되면 해당 요청에서 추가 캐시 접근을 건너뛰고 외부 API를 시도합니다.
캐시 저장 지연 때문에 정상 외부 조회 결과를 버리지 않습니다.

`COLDTRIP_EXTERNAL_REQUEST_BUDGET_MS`(기본 3000), `COLDTRIP_EXTERNAL_CALL_TIMEOUT_MS`(1500),
`COLDTRIP_EXTERNAL_CACHE_TIMEOUT_MS`(100)로 시간을 조정할 수 있습니다. 이는 초기 설정값이며
실제 API 지연 측정 후 조정합니다. 중단을 무시하는 작업의 누적을 막기 위해 I/O 작업 스레드는
프로세스당 최대 16개, 대기열은 0개로 제한하며 포화 시 폴백합니다. 외부 HTTP의 연결/읽기 제한은
별도 안전장치로 유지합니다. 시뮬레이션 범위는 현재 동기 실행 스레드에서 공유되며, 새 비동기
Tool 흐름을 도입할 때는 범위 전달이 필요합니다.

폴백 값은 Redis에 저장하지 않으며, 정상 데이터 TTL은 경로 24시간·환율 3시간·기온 1시간입니다.
통합 테스트에서 실제 어댑터를 활성화하는 경우에도 `@MockitoBean ExternalDataPort`로 포트를
교체해 네트워크 없이 Controller → Service 흐름을 검증합니다. 어댑터의 캐시·장애 동작은 별도
Mock 클라이언트와 지연 작업으로 검증합니다.

</details>

<details>
<summary>AI 실내 대안 브리핑 요청과 응답</summary>

로그인한 회원은 `POST /api/v1/plans/{planId}/ai-briefings`로 현재 계획의 야외 경유지를 같은 도시의 실내 장소로 바꾼 결과를 요청합니다. `Authorization: Bearer <accessToken>`이 필요하며 요청 본문은 질문, 0부터 세는 교체할 경유지 번호, 현재 계획 버전입니다.

```json
{
  "question": "부산에서 야외 체류를 줄이고 싶어요",
  "replaceStopIndex": 1,
  "planVersion": 0
}
```

응답의 `data.status`는 `OK`, `NO_CANDIDATES`, `FALLBACK` 중 하나입니다. `comparison`은 기존 `SimulationResponse`를 재사용하며 최상위가 변경 후, `comparison.before`가 변경 전 결과입니다. `candidates`는 실제 `spot.id`와 좌표만 담고, `sources`는 제목·URL·유형·기준일·요약이 있는 검증 문서입니다. `inputType`은 내가 저장한 계획의 `PLAN` 또는 개발용 예시의 `FIXTURE`입니다.

- 기본 프로필은 외부 모델을 호출하지 않습니다. Java가 후보와 전후 결과를 계산하고 모델 설명은 `FALLBACK`으로 대체합니다.
- `ai-live` 프로필은 Fireworks AI 채팅(OpenAI 호환)과 임베딩 제공자, `SimpleVectorStore`를 켭니다. 임베딩 검색부터 설명 생성까지 10초를 넘기거나 잘못된 JSON, 미제공 장소 ID, 허용되지 않은 출처, 설명 안의 수치가 발견되면 기본 Java 비교를 유지하고 `FALLBACK`을 반환합니다.
- `ai-live` 채팅은 `.env`의 `OPENAI_API_KEY`, `OPENAI_BASE_URL`, `OPENAI_MODEL`, `OPENAI_REASONING_EFFORT`로 설정합니다. 기본 모델은 Fireworks AI의 `accounts/fireworks/routers/deepseek-v4p1-flash-1214-ultrafast`이고 기본 추론 강도는 `none`입니다.
- Fireworks Nexus 플랜은 `/embeddings`를 포함하지 않아 임베딩은 `GMS_API_KEY`, `GMS_BASE_URL`, `EMBEDDING_MODEL`을 기본값으로 사용합니다. `EMBEDDING_API_KEY`, `EMBEDDING_BASE_URL`, `EMBEDDING_MODEL`을 지정하면 다른 OpenAI 호환 임베딩 제공자로 바꿀 수 있습니다.
- `planId`는 `saved_trip.id`입니다. 서버는 JWT 회원 번호와 `saved_trip.member_id`가 일치하는 계획만 읽어 제목, 현재 버전, 저장된 동선을 브리핑에 사용합니다. 다른 회원의 계획은 404입니다.
- 저장된 계획이 없을 때만 개발용 예시를 돌려줍니다. 기본 값은 `planId=9001`, `owner-id=1`, 버전 0이며 Spring 설정 `coldtrip.route-coach.fixture.plan-id`와 `coldtrip.route-coach.fixture.owner-id`로 바꿀 수 있습니다. 시뮬레이터의 `부산 실내 대안` 예시와 별도 계획을 저장하지 않은 개발 환경에서 사용합니다.
- 검색 결과가 없으면 원래 동선의 Java 리포트와 빈 후보 목록을 `NO_CANDIDATES`로 돌려줍니다. 수령지 교체, 범위 밖 경유지, 타인 계획, 오래된 버전은 각각 400, 400, 404, 409로 거절하며 정상 대안으로 숨기지 않습니다.
- `/my-trips`의 `동선 수정`은 저장 계획을 `/simulator?planId={id}`로 불러옵니다. 대안을 적용한 뒤 `PATCH /api/v1/my-trips/{id}`에 `title`, 변경한 `request`, 현재 `version`을 보내면 서버가 다시 계산한 입력·결과 스냅샷을 저장하고 버전을 하나 올립니다. 오래된 버전은 409이며 기존 저장 결과는 유지됩니다.
- 개발용 예시는 체류 70분 기준입니다. 화면에서 체류 시간을 바꾸거나 장소를 교체해도 서버에 저장하기 전에는 내 계획이 바뀌지 않습니다. 실내 체류 온도 변화는 아직 계산 범위에 포함하지 않습니다.

</details>

<details>
<summary>여행·규정 뉴스 수집과 조회</summary>

최신 구현은 Spring Batch Job으로 수집하고 GOV.UK 공개 본문을 사용해 한국어 제목·요약을 저장합니다. 실행 구조·migration 008·실패 시 원문 유지와 검증 결과는 [W37 문서](docs/w37-korean-news-batch.md)에 있습니다.

`travel_news`에는 도시, 원문·한국어 제목, 한국어 요약, 매체, URL, 발행·수집 시각을 저장합니다. 원문 링크에서 발행 기관의 안내를 확인할 수 있습니다.

- 허용 출처는 GOV.UK Foreign Travel Advice Atom 피드 `https://www.gov.uk/foreign-travel-advice.atom` 하나이며 갱신 주기는 6시간, 기준 시간대는 UTC입니다. 사용자가 입력한 URL은 수집하지 않습니다.
- 수집 일정은 `NewsBatchJobRunner`에서 관리합니다. 포트폴리오 프로필의 요약 작업은 한국 시간으로 매월 1일 오전 9시에 예약됩니다.
- 원문 URL은 fragment와 `utm_*`, `fbclid`, `gclid`, `mc_cid`, `mc_eid`, `ref`, `source`만 제거하고 기사 식별 쿼리는 유지합니다. DB의 `url` 유니크 키와 `INSERT ... ON DUPLICATE KEY UPDATE`로 동시 중복과 재실행을 처리합니다.
- 저장 직후 `ai-live` 프로필에서는 `travel-news:{id}` 안정 ID로 W11 `SimpleVectorStore`에 색인합니다. 임베딩이 실패해도 DB 원문은 남고, 다음 `indexStored()` 호출과 재기동 시 전체 DB 행을 다시 색인해 회복합니다. 앱 기동 시 `travel_news`가 비어 있으면 전용 백그라운드 실행기에서 승인된 피드를 즉시 수집하고, 데이터가 있으면 기존 색인 복원만 수행합니다. 외부 수집 실패는 서버 준비를 막지 않습니다.
- 재기동 시 색인 복원은 `news-index-restore` 전용 백그라운드 실행기에서 한 건씩 진행합니다. 외부 임베딩 호출이 느려도 서버 준비와 뉴스 원문 API는 먼저 응답하며, 애플리케이션 종료 시 실행기를 정리합니다.
- 조회 API는 `GET /api/v1/news?cityCode=BUSAN&limit=5`이며 Bearer 인증이 필요합니다. `cityCode`는 지정 도시와 공통(`city_code IS NULL`) 뉴스를 최신 발행 순서로 반환하고 `limit`은 1~20입니다.
- `/explore`의 뉴스 목록은 도시 필터, 제목, 매체, 발행일, 수집 시각, 원문 링크와 빈 상태를 표시합니다.
- 실제 외부 피드 파서 확인은 `COLDTRIP_LIVE_FEED_CHECK=true` 환경에서만 실행하는 선택적 테스트로 분리합니다. MySQL 저장·재기동·실제 임베딩 회복은 격리 DB와 `ai-live` 환경에서 `COLDTRIP_LIVE_NEWS_EMBEDDING_CHECK=true`로 실행합니다.

</details>

<a id="section-6"></a>

## 🛠️ 기술 스택

| 영역 | 사용 기술 |
|---|---|
| 화면과 지도 | Vue 3.5, Vue Router, Pinia, Tailwind CSS, Leaflet, Vite |
| API와 인증 | Java 21, Spring Boot 4.2, Spring MVC, Spring Security, JWT |
| 저장과 수집 | MyBatis, MySQL 8.4, Redis 7.4, Spring Batch |
| 생성형 AI | Spring AI 2.1, Tool Calling, SimpleVectorStore, OpenAI 호환 API |
| 빌드와 운영 | Gradle Wrapper, Node.js 24, Docker Compose, GitHub Actions |

<a id="section-7"></a>

## 🗂️ 저장소 구성

| 경로 | 내용 |
|---|---|
| `backend/src/main/java/com/ssafy/coldtrip/` | 인증, 여행·장소, 시뮬레이션, AI, 커뮤니티 및 뉴스 도메인 |
| `backend/src/main/resources/` | 실행 프로필, AI 자료, MyBatis 매퍼 |
| `frontend/src/` | Vue 화면, 라우터, 상태 관리와 기능별 모듈 |
| `docker/mysql/` | 초기 스키마, 시드 및 마이그레이션 |
| `docs/` | 최종 보고서, 발표 자료, 화면 캡처 및 검증 기록 |

<a id="section-8"></a>

## 🚀 로컬 실행

Java 21, Node 24, Docker Compose를 준비합니다. 백엔드는 `backend/gradlew`를 사용하고, 프론트 의존성은 `frontend/package-lock.json`의 버전으로 설치합니다.

1. 저장소 루트의 `.env.example`을 `.env`로 복사하고 로컬 MySQL 사용자·관리자 비밀번호를 설정합니다. 이미 `.env`가 있다면 기존 값을 사용합니다. `.env`와 실제 키는 Git에 포함하지 않습니다.
2. 저장소 루트에서 `docker compose up -d mysql redis`로 개발용 MySQL·Redis를 시작합니다.
3. 별도 터미널에서 `cd backend` 후 `./gradlew bootRun`을 실행합니다. IDE에서 실행할 경우 작업 디렉터리를 `backend/`로 설정합니다. macOS에서 기본 JDK가 다르면 `export JAVA_HOME="$(/usr/libexec/java_home -v 21)"`로 현재 터미널의 JDK를 설정합니다. Windows에서는 같은 디렉터리에서 `gradlew.bat`를 사용합니다.
4. 새 터미널에서 `cd frontend` 후 `node --version`이 24.x인지 확인합니다. nvm을 사용한다면 `.nvmrc`를 읽는 `nvm use`를 실행합니다. `npm ci`, `npm run dev`를 실행하고, Vite가 표시한 주소에서 **백엔드 연결 확인**을 눌러 Vue → Vite 프록시 → Spring Boot 응답을 확인합니다.

Vite 개발 서버는 `COLDTRIP_PUBLIC_ORIGIN`의 호스트·포트로 열리고 `/api`와 헬스 체크를 `COLDTRIP_BACKEND_URL`로 전달합니다. 다른 호스트명으로 접속하면 앱을 시작하기 전에 같은 경로를 `COLDTRIP_PUBLIC_ORIGIN`으로 리다이렉트하므로 OAuth 세션 쿠키의 호스트도 항상 하나로 유지됩니다. `/actuator/health/liveness`는 백엔드 프로세스의 응답을, `/actuator/health`는 MySQL·Redis를 포함한 상태를 확인하는 데 사용합니다.

포트나 호스트를 바꿀 때는 실행 명령에 직접 주소를 적지 않고 `.env`의 `SERVER_PORT`, `COLDTRIP_PUBLIC_ORIGIN`, `COLDTRIP_BACKEND_URL`을 함께 수정합니다. MySQL·Redis 접속 주소는 `MYSQL_HOST`·`REDIS_HOST`, Docker가 로컬에 공개할 인터페이스는 `MYSQL_BIND_ADDRESS`·`REDIS_BIND_ADDRESS`를 따릅니다.

<details>
<summary>회원가입 · 비밀번호 변경 · 기존 DB 이전 · 소셜 로그인 설정</summary>

인증 API 경로는 [Wiki](https://github.com/Team-ColdTrip/ColdTrip/wiki/역할-분담-및-일정)의 `/api/auth`를 사용합니다. 회원 정보는 `develop`의 기존 `member` 테이블에 저장합니다. 회원가입·로그인·내 정보·로그아웃의 요청 및 응답은 [Notion 회원·인증 명세](https://app.notion.com/p/43392ee4738f8169a622c0575a24e89a)를 기준으로 합니다. `.env`에 32바이트 이상의 무작위 `JWT_SECRET`을 지정한 뒤 서버를 시작합니다. 로컬 키를 생성하려면 `openssl rand -hex 32`를 사용할 수 있습니다.

| 요청 | 요청 본문 | 응답 |
| --- | --- | --- |
| `POST /api/auth/signup` | `email`, `name`, `password` | `201`, 회원 정보 |
| `POST /api/auth/login` | `email`, `password` | `200`, `data.accessToken`, `data.expiresAt` |
| `GET /api/auth/me` | 없음 | `200`, 회원 정보 |
| `PATCH /api/auth/me` | `name` | `200`, 수정된 회원 정보 |
| `PATCH /api/auth/me/password` | `currentPassword`, `newPassword` | `204`, 모든 기존 JWT 무효화 |
| `DELETE /api/auth/me` | 없음 | 인증 시점부터 5분 이내 요청 시 `204` |
| `POST /api/auth/logout` | 없음 | `204` |

내 정보와 로그아웃 API에는 `Authorization: Bearer <accessToken>` 헤더를 붙입니다. 토큰은 30분 유효하며 로그아웃 성공 시 클라이언트가 보관한 토큰을 지웁니다. 일반 로그아웃 후에도 발급된 토큰은 만료 시각까지 유효합니다. 탈퇴한 계정의 토큰은 요청 시 거절됩니다. 탈퇴 시 연결된 일정과 게시글 등은 기존 DB 외래 키 정책에 따라 삭제됩니다. Vue는 로그인 응답을 탭별 `sessionStorage`에 저장하고 만료되면 삭제합니다. 일반 로그인은 `/account`로 이동하고, `/explore` 또는 `/simulator`에서 로그인 화면으로 이동한 경우 같은 탭에서 기존 경로로 돌아갑니다. 편집 중인 입력값 자체는 저장하지 않습니다.

회원가입 화면에서 비밀번호 일치 여부를 확인합니다. 서버에는 비밀번호를 한 번만 보내며 8자 이상, UTF-8 기준 72바이트 이하로 제한합니다. 소셜 회원의 이메일은 `null`일 수 있습니다.

### 비밀번호 변경

이메일로 로그인한 뒤 `/account`에서 현재 비밀번호와 새 비밀번호, 새 비밀번호 확인을 입력합니다. 서버는 Bearer JWT로 본인을 식별하고 BCrypt로 현재 비밀번호를 확인합니다. 새 비밀번호는 가입 조건을 만족하고 현재 값과 달라야 합니다. 입력 오류는 `400`, 인증 실패는 `401`, 소셜 계정 요청은 `403`입니다.

변경 시 `member.auth_version`이 증가해 이전 JWT는 다음 요청부터 거절됩니다. 기존 JWT에 `ver`가 없으면 버전 0으로 취급합니다. 변경한 탭은 로그인 화면으로 이동합니다. 비밀번호를 잊었을 때 이메일로 복구하는 API-22·23은 제공하지 않습니다.

### 기존 DB 이전

아래 마이그레이션은 기존 `member` 테이블에 적용합니다. 기존 회원 ID와 외래 키는 그대로 사용합니다. 이미 적용한 단계는 건너뜁니다.

새 MySQL 볼륨에는 Compose가 회원 테이블을 자동으로 생성합니다. 기존 `develop` DB에 소셜 로그인 컬럼이 없다면 저장소 루트에서 아래 마이그레이션을 한 번 실행합니다. 이메일 회원과 회원을 참조하는 일정 데이터의 ID는 유지됩니다.

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"' < docker/mysql/migrations/001-member-social-login.sql
```

빈 DB는 `docker/mysql/init.sql`을 적용하면 됩니다. 새로 만든 DB에는 001~003을 실행하지 않습니다.

기존 `member` 테이블의 이름 컬럼이 40자라면 아래 마이그레이션을 적용합니다. 이름을 50자까지 저장할 수 있도록 컬럼을 확장합니다.

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"' < docker/mysql/migrations/002-member-nickname-length.sql
```

비밀번호 변경 이후 기존 JWT를 무효화하는 데 필요한 `auth_version` 컬럼이 없다면 003을 한 번 적용합니다.

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"' < docker/mysql/migrations/003-member-password-change.sql
```

### 소셜 로그인 설정

`.env`에 제공자별 키를 설정하고 백엔드를 재시작합니다. 연결할 제공자만 설정해도 됩니다.

| 제공자 | 환경변수 | 콜백 URI |
| --- | --- | --- |
| Google | `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | `${COLDTRIP_PUBLIC_ORIGIN}/api/auth/social/google/callback` |
| 카카오 | `KAKAO_CLIENT_ID` (REST API 키), `KAKAO_CLIENT_SECRET` (Client Secret 사용 시) | `${COLDTRIP_PUBLIC_ORIGIN}/api/auth/social/kakao/callback` |
| 네이버 | `NAVER_CLIENT_ID`, `NAVER_CLIENT_SECRET` | `${COLDTRIP_PUBLIC_ORIGIN}/api/auth/social/naver/callback` |

각 제공자 콘솔에서 콜백 URI를 등록합니다. 카카오와 네이버에서 이름 또는 닉네임을 받으려면 앱 설정에서 해당 프로필 항목을 활성화합니다. 프로필 이름을 받지 못하면 기본 이름은 ‘여행자’입니다. [Google 설정](https://developers.google.com/identity/protocols/oauth2/web-server) · [카카오 설정](https://developers.kakao.com/docs/latest/ko/kakaologin/prerequisite) · [네이버 설정](https://developers.naver.com/docs/login/devguide)

소셜 인증은 동일 브라우저에서 `GET /api/auth/csrf`로 CSRF 토큰을 받고, 그 헤더와 세션 쿠키를 사용해 `POST /api/auth/social/{provider}/start`를 호출하는 순서로 시작합니다. 응답의 `data.authorizationUrl`로 이동하면 제공자가 콜백으로 돌아옵니다. 성공 시 백엔드는 `/login#socialCode=...`로 이동시킵니다. 클라이언트는 프래그먼트를 읽어 주소에서 지우고, 같은 세션의 CSRF 토큰과 함께 `POST /api/auth/social/exchange`에 `{"code":"..."}`를 보냅니다. 교환값은 1분 안에 한 번 사용할 수 있고 이메일 로그인과 같은 JWT 응답이 돌아옵니다. 회원 API의 인증은 Bearer 토큰으로 처리하고, 임시 세션은 소셜 인증 왕복에 사용합니다.

`COLDTRIP_PUBLIC_ORIGIN`을 브라우저의 기준 주소로 삼아 Vite 바인딩, 다른 호스트명의 리다이렉트, OAuth 콜백 URI를 모두 같은 값에서 파생시킵니다. 제공자 콘솔에는 위 표의 URI를 그대로 등록합니다. 배포 시에는 HTTPS 공개 주소를 지정하고 `COLDTRIP_SECURE_COOKIE=true`를 설정합니다. 동일한 공개 주소에서 `/api/**`는 백엔드로 연결하고 `/login`, `/signup`, `/account`는 Vue 라우터가 처리하도록 구성합니다.

</details>

<a id="section-9"></a>

## 🧪 검증과 배포

| 확인 대상 | 실행 위치와 명령 |
|---|---|
| 백엔드 테스트 및 정적 검사 | `backend/`에서 `./gradlew check` |
| 프론트엔드 린트 및 빌드 | `frontend/`에서 `npm ci && npm run lint && npm run build` |
| Compose 설정 | 저장소 루트에서 `docker compose config --quiet` |

`develop` 대상 PR에서 GitHub Actions가 백엔드와 프론트엔드를 검증합니다. `main` 반영 후 테스트와 빌드를 통과하면 JAR과 프론트엔드 정적 파일을 사전 릴리스로 게시합니다. 운영자는 홈서버에서 업데이트 명령을 실행하며, 상태 확인이 실패하면 이전 배포본으로 복구합니다.

실제 공급자를 연결한 결과는 [외부 API·Redis 검증 기록](docs/w28-external-redis-live.md)과 [AI 실연동 검증 기록](docs/w29-ai-live-verification.md)에 있습니다.

<a id="section-10"></a>

## 🤝 팀과 협업

| 팀원 | Backend 핵심 모듈 | Frontend (Vue 3) |
| :---: | --- | --- |
| <a href="https://github.com/SWWWin"><img src="https://avatars.githubusercontent.com/u/99888873?v=4" width="84" alt="심수민 (@SWWWin)" /><br /><b>심수민</b><br /><sub>`@SWWWin`</sub></a> | **여행 도메인 · 외부 API 정합성**<br>• 회원 인증, 장소·동선 CRUD<br>• 외부 API 연동 + Redis 차등 TTL 캐싱 (`24h`/`3h`/`1h`)<br>• 외부 API 장애 Fallback | `/login`<br>`/explore` |
| <a href="https://github.com/medAndro"><img src="https://avatars.githubusercontent.com/u/88672474?v=4" width="84" alt="장지형 (@medAndro)" /><br /><b>장지형</b><br /><sub>`@medAndro`</sub></a> | **콜드체인 판정 엔진 · 스냅샷 · Spring AI**<br>• 콜드체인·동선 4중 제약 판정 엔진<br>• 확정 스냅샷 정합성 (`Stale` 감지 · `version` 낙관적 락)<br>• Spring AI 브리핑 · `SimpleVectorStore` RAG · Redis 락 | `/simulator`<br>`/my-trips` |

<details>
<summary>Git 브랜치 · 커밋 · PR 규칙</summary>

- **브랜치 전략**: `main` (배포) / `develop` (개발 통합) / `feat/*`, `fix/*`, `refactor/*`, `docs/*`, `chore/*`, `test/*`, `hotfix/*`
  - `main`, `develop` 직접 push 금지 (최소 1명 리뷰 후 `develop`은 **Squash Merge**)
- **커밋 컨벤션**: `type: 한글 작업 내용` (예: `feat: 외부 기온 API 연동`)
- **PR 제목**: `[Type] 작업 내용` (예: `[Feat] 콜드체인 시뮬레이션 구현`)

자세한 컨벤션과 개발 로드맵은 **[GitHub Wiki](https://github.com/Team-ColdTrip/ColdTrip/wiki)** 를 참고해 주세요.

</details>

<details>
<summary>AI 페어 프로그래밍 원칙과 검증 습관</summary>

ColdTrip은 AI가 생성한 코드를 읽지도 않고 수락하는 **맹목적 바이브 코딩을 지양**하고, 사람이 설계·검증 주권을 갖는 **AI 페어 프로그래밍**으로 개발합니다.

### 바이브 코딩 vs. ColdTrip 개발 방식

| 구분 | 맹목적 바이브 코딩 | ColdTrip (사람 주도 · AI 보조) |
| --- | --- | --- |
| **사람의 역할** | AI 출력 무비판 수락 | 요구사항 정의 · 아키텍처 결정 · 코드 리뷰 |
| **작업 순서** | "그냥 만들어줘" 즉시 생성 | **계획 공유 → 검토·승인 → 구현** ([AGENTS.md](./AGENTS.md)) |
| **품질 관문** | 화면만 동작하길 기대 | **JUnit 6**(경계값·동시성·Fallback) + 빌드·린트 + **PR 상호 승인** |
| **디버깅** | 에러만 붙여 "고쳐줘" 반복 | **원인 진단 확인 → 수정 → 테스트 재검증** |
| **아키텍처** | AI 편의대로 우연히 형성 | 의도적 분리 (`ExternalDataPort` 계약 · 결정론 엔진 vs. Spring AI) |
| **문서화** | 의사결정 근거 부재 | 기술 선택 이유·트러블슈팅·공식 규정 근거 [Wiki](https://github.com/Team-ColdTrip/ColdTrip/wiki) 기록 |

### 주니어 학습 · 역량 어필을 위한 실행 습관
- **핵심 도메인 소유권**: 두 팀원 모두 담당 백엔드 모듈(외부 API 정합성·Redis 캐싱·콜드체인 판정 엔진·스냅샷/락·Spring AI)의 동작 원리를 설명할 수 있는 코드만 병합합니다.
- **프론트엔드 효율화**: 담당 Vue 3 화면(각 2페이지)은 공통 API 규격과 컨벤션 안에서 AI 도구를 적극 활용해 빠르게 구축하되, 라우팅·상태 흐름은 직접 검증합니다.

</details>

<a id="section-11"></a>

## 📖 관련 문서

| 문서 | 살펴볼 내용 |
|---|---|
| [최종 보고서](docs/final-report.md) | 요구사항, 설계, 구현 화면, 테스트와 회고 |
| [API 명세](docs/final-report-api.md) | 도메인별 요청과 응답 |
| [외부 API 및 생성형 AI 활용 보고서](docs/external-api-ai-usage.md) | 외부 데이터, 모델 호출, 도구와 검색 근거 |
| [빠른 설정 평가](docs/quick-setup-prompt-evaluation.md) | 여행 문장을 일정 조건으로 해석한 실험 |
| [발표 자료](docs/presentation/index.html) | 브라우저에서 여는 서비스 시연 슬라이드 |
| [프로젝트 Wiki](https://github.com/Team-ColdTrip/ColdTrip/wiki) | 상세 기획·설계와 협업 컨벤션 |
