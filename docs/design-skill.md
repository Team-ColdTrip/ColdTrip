# 디자인 가이드 프롬프트 — Transit Corridor Atlas

> ColdTrip UI 작업용 디자인 가이드 프롬프트입니다. WBS·간트·기능 일정과 분리해서 적용합니다. UI 작업을 시작할 때 이 문서를 먼저 읽고, 기존 기능 범위와 일정은 바꾸지 않은 채 화면의 정보 구조·시각 위계·접근성·상태 표현만 다듬습니다.
>
> **팔레트 상태** — 아래 2번 Warm Off-White + Deep Teal + Soft Terracotta 팔레트는 디자인 제안입니다. 현재 프로토타입 `ColdTrip-Prototype/DESIGN.md`는 정리된 cobalt slate 팔레트(Transit Cobalt `#0F4C81`, Safe Teal `#0F766E`, Caution Amber `#92400E`, Danger Coral `#B91C1C`)를 사용합니다. Warm 팔레트 전환은 별도 이슈에서 합의합니다.

## 0. 적용 범위

- 이 문서는 디자인 가이드 프롬프트이며, 기능 구현·API·DB·일정(WBS/간트)과 분리되어 있습니다.
- UI 작업 전에 이 문서의 순서를 따릅니다. 작업 결과에는 아래 체크리스트를 남깁니다.
- 기존 기능과 데이터 흐름을 바꾸지 않고, 화면의 레이아웃·타이포그래피·색·상태·접근성·반응형을 다듬습니다.

## 1. 컨셉

- **북극성:** "Transit Corridor Atlas" — 지도·교통 안내판처럼 명료한 정보 구조에 여행 사진과 따뜻한 소비자 서비스 감성을 얹은 **냉장 의약품 여행 안전 동반자**
- **톤앤매너:** 밝고 쾌적한 라이트 UI. 긴장감을 낮추되 온도·보관 상태는 한눈에 읽히는 높은 명료도 유지.

## 2. 컬러 팔레트 (Warm Off-White + Deep Teal + Soft Terracotta)

> 보라·인디고 그라데이션, 순백(`#FFFFFF`) 남발, 네온 컬러 금지.

| 역할 | 색상명 | Hex | 용도 |
| --- | --- | --- | --- |
| **Background** | Warm Paper | `#F7F4EF` | 전체 앱 배경 (따뜻한 지도 용지 느낌) |
| **Surface** | Crisp Linen | `#FFFDFA` | 카드·시트 표면 |
| **Border** | Sand Hairline | `#E5DED4` | 1px 얇은 구분선·테두리 |
| **Text (Primary)** | Deep Charcoal | `#1F2928` | 본문·제목 (순흑 대신 부드러운 대비) |
| **Text (Muted)** | Slate Stone | `#5F6B69` | 보조 설명·메타 정보 |
| **Primary (Brand/Safe)** | Deep Teal | `#165B5E` | 메인 CTA, 안전 보관(2–8°C) 상태 |
| **Primary Soft** | Mist Teal | `#E4F0EF` | 안전 배지·선택 영역 배경 |
| **Accent (Warmth/Action)** | Soft Terracotta | `#C86446` | 주의 구간, 여행 사진 위 포인트 |
| **Warning / Critical** | Amber Ochre / Clay Red | `#B87314` / `#B43E32` | 온도 이탈 임박 / 위험 경고 |

**색 사용 원칙**

- 상태는 색만으로 구분하지 않고 라벨·아이콘을 함께 둡니다.
- 같은 역할에는 같은 토큰을 씁니다. 화면마다 임의의 헥스 색을 추가하지 않습니다.
- Accent는 따뜻함과 시선 유도에 쓰고, Warning·Critical 의미와 섞지 않습니다.

## 3. 타이포그래피

- **기본 폰트:** `Pretendard` (필수)
- **한국어 규칙:** 본문 `word-break: keep-all;`, 온도·시간·남은 용량·날짜는 `font-variant-numeric: tabular-nums;` 적용.
- **읽기 기준:** 본문은 15px 이상, line-height는 1.55 이상을 기본으로 하고 제목은 700~800 weight로 위계를 만듭니다.

## 4. 사용할 스킬 (실행 순서)

1. **Impeccable** (`pbakaus/impeccable`): AI 템플릿 느낌 제거. `distill`(버튼·요소 절제) → `clarify`(용어 교정) → `layout`(여백 정렬) → `polish`(최종 마감)
2. **Emil Kowalski Skills** (`emilkowalski/skills`): `emil-design-eng`(보더·전환 디테일), `fix-layout-shift`(화면 튐 추적 및 크기 예약)
3. **Oil UI** (`oil-oil/oil-ui`): 데스크톱·모바일 스크린샷 기반 여백·위계 채점 및 군더더기 제거
4. **Vercel Web Design Guidelines** (`vercel-labs/agent-skills`): 접근성·포커스·이미지 치수 정적 점검

> UI 작업 전 위 스킬이 없으면 먼저 설치한 뒤 진행합니다. 각 스킬의 점검 결과는 작업 요약에 짧게 남깁니다.

## 5. 필수 UX · 미적 가드레일

- **개발자 용어 노출 금지:** `백엔드`, `API`, `DB`, `서버`, `토큰`, `null`, `500` 등 내부 용어 금지. 모든 안내·에러는 **"상황 설명 + 다음 행동 1개"**로 작성.
- **절제 원칙:** 한 화면 Primary CTA **최대 1개**. 카드 중첩, 과한 그림자, 좌측 색띠 카드, 3박스 아이콘 나열 같은 AI 클리셰 금지.
- **간격·CLS:** `4, 8, 12, 16, 24, 32, 48, 64px` 스케일만 사용. 사진·지도·비동기 영역은 크기(`aspect-ratio`, `min-height`) 사전 예약.
- **콘텐츠 폭 일관성:** 같은 해상도(viewport width)에서는 모든 페이지·섹션의 콘텐츠 좌우 폭과 좌우 여백이 같아야 합니다. 공통 컨테이너(`max-width` + horizontal padding)를 사용하고, 페이지별 임의 `max-width`나 `margin`·`padding`으로 폭을 바꾸지 않습니다.
  - 카드·표·폼·차트도 같은 grid column과 container 폭을 공유합니다.
  - 반응형 breakpoint마다 container 폭을 정의하고 360·768·1280·1440px에서 main content의 left/right bounds를 비교합니다.
  - 예를 들어 1440px에서 main content가 1200px라면 모든 주요 화면이 1200px이고 좌우 여백은 120px로 같아야 합니다.
  - 화면이 중앙 정렬이든 좌측 정렬이든 main content의 left/right bounds는 동일해야 합니다.

## 6. 적용 체크리스트

- [ ] UI 작업 전 이 문서와 현재 화면·`DESIGN.md`를 확인했다.
- [ ] Impeccable `distill` → `clarify` → `layout` → `polish` 순서를 확인했다.
- [ ] `emil-design-eng`·`fix-layout-shift`로 보더·전환·화면 튐(CLS)을 점검했다.
- [ ] Oil UI로 데스크톱·모바일 스크린샷의 여백·위계를 채점했다.
- [ ] Vercel Web Design Guidelines로 접근성·포커스·이미지 치수를 점검했다.
- [ ] 사용자 노출 문구에 내부 용어가 없고, 에러는 "상황 + 다음 행동 1개"로 쓰였다.
- [ ] 한 화면 Primary CTA가 1개 이하이고, 간격 스케일·크기 예약을 지켰다.
- [ ] 같은 해상도에서 모든 주요 화면의 콘텐츠 좌우 폭과 좌우 여백이 같은 container 기준으로 맞춰졌다.
- [ ] 360·768·1280·1440px에서 main content의 left/right bounds를 측정해 기록했다.
- [ ] 상태를 색만으로 전달하지 않고 라벨·아이콘을 함께 표시했다.
- [ ] Warm 팔레트와 현재 cobalt slate 팔레트의 적용 상태를 확인하고, 합의 없이 팔레트를 바꾸지 않았다.
