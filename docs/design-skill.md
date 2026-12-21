# 디자인 스킬 — Transit Corridor Atlas

> ColdTrip UI 작업용 디자인 스킬·가드레일입니다. UI 작업 전 아래 스킬이 없으면 먼저 설치한 뒤 진행합니다.
>
> **팔레트 적용 상태** — 아래 2번 팔레트(Warm Off-White + Deep Teal + Soft Terracotta)는 제안입니다. 현재 프로토타입 `ColdTrip-Prototype/DESIGN.md`와 Vue 구현은 쿨 토큰(Mineral Paper `#F8FAFC`, Transit Cobalt `#0F4C81`, Clinical Safe Teal `#0D9488`)을 사용합니다. 팔레트 전환은 별도 이슈에서 합의하고, 3~5번(타이포그래피·스킬 순서·가드레일)은 지금부터 적용합니다.

## 1. 컨셉

* **북극성:** "Transit Corridor Atlas" — 지도·교통 안내판처럼 명료한 정보 구조에 여행 사진과 따뜻한 소비자 서비스 감성을 얹은 **냉장 의약품 여행 안전 동반자**
* **톤앤매너:** 밝고 쾌적한 라이트 UI. 긴장감을 낮추되 온도·보관 상태는 한눈에 읽히는 높은 명료도 유지.

## 2. 컬러 팔레트 (Warm Off-White + Deep Teal + Soft Terracotta)

> 보라/인디고 그라데이션, 순백(`#FFFFFF`) 남발, 네온 컬러 금지.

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

## 3. 타이포그래피

* **기본 폰트:** `Pretendard` (필수)
* **한국어 규칙:** 본문 `word-break: keep-all;`, 온도·시간·남은 용량·날짜는 `font-variant-numeric: tabular-nums;` 적용.

## 4. 사용할 스킬 (실행 순서)

1. **Impeccable** (`pbakaus/impeccable`): AI 템플릿 느낌 제거. `distill`(버튼·요소 절제) → `clarify`(용어 교정) → `layout`(여백 정렬) → `polish`(최종 마감)
2. **Emil Kowalski Skills** (`emilkowalski/skills`): `emil-design-eng`(보더·전환 디테일), `fix-layout-shift`(화면 튐 추적 및 크기 예약)
3. **Oil UI** (`oil-oil/oil-ui`): 데스크톱/모바일 스크린샷 기반 여백·위계 채점 및 군더더기 제거
4. **Vercel Web Design Guidelines** (`vercel-labs/agent-skills`): 접근성·포커스·이미지 치수 정적 점검

## 5. 필수 UX · 미적 가드레일

* **개발자 용어 노출 금지:** `백엔드`, `API`, `DB`, `서버`, `토큰`, `null`, `500` 등 내부 용어 금지. 모든 안내·에러는 **"상황 설명 + 다음 행동 1개"**로 작성.
* **절제 원칙:** 한 화면 Primary CTA **최대 1개**. 카드 중첩, 과한 그림자, 좌측 색띠 카드, 3박스 아이콘 나열 같은 AI 클리셰 금지.
* **간격·CLS:** `4, 8, 12, 16, 24, 32, 48, 64px` 스케일만 사용. 사진·지도·비동기 영역은 크기(`aspect-ratio`, `min-height`) 사전 예약.

## 6. 적용 체크리스트

- [ ] UI 작업 전 Impeccable `distill` → `clarify` → `layout` → `polish` 순서를 확인했다.
- [ ] `emil-design-eng`·`fix-layout-shift`로 보더·전환·화면 튐(CLS)을 점검했다.
- [ ] Oil UI로 데스크톱·모바일 스크린샷의 여백·위계를 채점했다.
- [ ] Vercel Web Design Guidelines로 접근성·포커스·이미지 치수를 점검했다.
- [ ] 사용자 노출 문구에 내부 용어가 없고, 에러는 "상황 + 다음 행동 1개"로 쓰였다.
- [ ] 한 화면 Primary CTA가 1개 이하이고, 간격 스케일·크기 예약을 지켰다.
