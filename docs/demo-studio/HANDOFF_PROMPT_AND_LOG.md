# ColdTrip 시연·발표 제작 전체 히스토리 & 다른 환경 이어하기 가이드

> 이 문서 하나만 읽고 `docs/final-presentation-demo` 브랜치를 클론하면 **다른 PC/에이전트 환경에서도 모든 산출물·결정 사항·남은 작업을 그대로 이어서** 진행할 수 있습니다.

---

## 1. 사용자 요청 전체 흐름 & 반영된 결정 사항

1. **자료 접근 및 발표 환경 조사**
   - `Team-ColdTrip/ColdTrip` 최신 `origin/develop`(`c0ca322`, PR `#123`) 기준으로 작업 브랜치 `docs/final-presentation-demo` 생성.
   - `https://coldtrip.medandro.com/`는 DB 시드(후기/공지)가 비어 있어 **모든 Playwright 녹화는 항상 `http://localhost:5173` 기준**으로 촬영(검색 카드 `현장 후기 3건` 5줄 잘림 수정 커밋 반영본 확인 완료).
   - OAuth 로그인은 임베디드/자동화 브라우저의 세션 쿠키 제약 때문에 시연 계정(이메일 로그인) 사용.
2. **영상 방향 & 페르소나 콘티**
   - **김민지 씨 × 오사카 귀국일 × 마운자로 6펜(2~8℃ 엄격 냉장)** 페르소나.
   - 단순 브라우저 녹화가 아닌 **나노바나나 키프레임 + 시댄스 AI 영상 + 인터랙티브 UI 연속 여정 + 잔잔한 앰비언트 BGM** 조합.
   - **나레이션 톤**: 담담·정확·신뢰 중심 (*"얼어버릴지도 모릅니다. 늦게 찾으면 공항 수속을 놓치죠"*, *"정밀한 숫자와 판정은 Java 엔진이 뉴턴 냉각 모델로 직접 계산합니다"*, *"AI는 Java의 계산 결과와 공식 출처 안에서 설명합니다"*, *"저장 순간의 판정과 곡선을 스냅샷으로 고정해 둡니다"*).
   - **발음 교정 규칙(이중 대본)**: 화면 자막은 `6펜`, `2~8℃`, `27ms`, `STALE`, `UNKNOWN`, `409` 유지 / TTS 대본(`narration/coldtrip-tts-v5-phonetic.txt`)은 `여섯 펜`, `이 도에서 팔 도`, `이십칠 밀리초`, `스테일`, `언노운`, `사공구` 등으로 풀어 표기.
3. **디자인 & 정보 정제 요청**
   - 어두운 파란 계열 슬라이드 → **ColdTrip Clinical Light 디자인 시스템**(`#FFFFFF/#F8FAFC` + Cobalt `#0F4C81` + Teal `#0F766E` + `Pretendard Variable`)으로 전면 교체.
   - **하단 푸터 전부 제거**, 중간 PPT 슬라이드 최소화(오프닝 위험 3카드·프롬프트 규칙·가드레일·엔딩만 유지, 나머지는 상단 헤더 빈 공간의 기술 배지로 대체).
   - **스크롤 구간 상단 배지 제거** → 온도 곡선·AI 요약 본문 겹침 0건.
   - **제거된 불필요 정보**: 실배포 모델 선택(`DeepSeek`, `Nemotron`, `Qwen`, `무료`), `440/445`(5개 스킵 의문 방지), `내 일정` 제목 수정 안내·장면.
   - **엔딩 카드 (`XRAY_06_ending.png`)**: **ColdTrip 로고 + 한 줄 슬로건 + `https://coldtrip.medandro.com`**만 깔끔하게 배치.
4. **인터랙티브 녹화 & 멀티턴 수정 요청**
   - 커서 이동·클릭 리플·한글 실시간 타이핑 FX(`record-v5-continuous.mjs`, `record-v7-patches.mjs`).
   - **AI 멀티턴 수정(중요)**: 단순 버튼 2회 클릭이 아니라 실제 동작에 맞게 수정됨:
     - Turn 1 한 문장 입력 → **`7 / 10 확인`**
     - Turn 2 추가 자연어 대화 입력(`"직접 챙겨갈 거고 아직 미개봉이에요."`) → **`9 / 10 확인`**
     - Turn 3 남은 **`의료용 파우치`** 버튼 클릭 → **`10 / 10 확인`**
   - **분량 기준**: **4분 40초 이상** 충족 → 현재 **`coldtrip-promo-v7` = 4분 47.1초 (`287.14초`)**.
5. **발표자료 10분 기준 개편 & PDF 내보내기**
   - `docs/presentation/index.html` — **발표 4분 58초 + 영상 4분 47초 = 총 9분 45초** (`10분` 기준 15초 여유).
   - `docs/presentation/index.html` Slide 10에 `<video src="assets/coldtrip-demo.mp4" poster="assets/coldtrip-demo-poster.jpg">` + 인쇄용 대표 프레임(유리 캡션) 탑재.
   - `docs/presentation/ColdTrip-final-presentation.pdf` — 20페이지 16:9 벡터 PDF (`7.84 MB`).
   - `docs/presentation/script-and-reference.md` — 10분 맞춤 대사·평가표 100점 대응표 갱신.
6. **배경음악(BGM)**
   - `docs/demo-studio/audio/coldtrip_bgm_v5_287s.mp3` — 저작권 없는 자체 합성 스테레오 앰비언트(Rhodes 패드 + 저역 필터 + 페이드인/아웃, 나레이션 밑 `volume: 0.11`).

---

## 2. CapCut Web / Seedance / TTS 최신 조사 결과 (중요!)

- **계정 잔여 크레딧**: **`1,750` 크레딧** (`0` 사용 — 아직 생성 전!)
- **모델 단가 실측 (`16:9`, `720p`, `1 variant`)**:
  - **`Seedance 2.0 Fast` (사용자 선택안)**: `9s=252`, `7s=196`, `8s=224`, `7s=196` → **총 `868` 크레딧 (완료 후 잔여 `882`)**
  - `Seedance 2.0 Mini`: 총 `527` 크레딧
  - `Seedance 2.6 Flash`: 총 `1,767` 크레딧 (31초 기준 잔액 17 초과)
- **핵심 UI 제약 발견 (재개 시 필수 참고!)**:
  - CapCut Video Studio의 **`Start & end frame` 모드는 Start와 End 두 장을 모두 넣어야** 생성 버튼(`↑`)이 활성화됨.
  - 이미지 1장만으로 생성하려면 **`Omni reference` 모드**를 선택해야 하며, 현재 **Shot #1 (`Seedance 2.0 Fast · 16:9 · 9s · 720p · 1 variant · 252 cr`)이 `Omni reference` + `KF_01_hotel.jpg`로 세팅 완료**되어 있음.
  - *(선택 사항: 나노바나나로 각 컷의 `End frame` 짝 이미지를 추가 생성해 `Start & end frame` 모드로 넣으면 캐릭터·포즈 착지가 더 정교해짐!)*
- **CapCut Web 한국어 TTS 확인 결과**:
  - `https://www.capcut.com/voice-list` (306종) / `https://www.capcut.com/magic-tools/text-to-speech` (293종)에 **한국어 음성 필터 존재**.
  - 생성 전 화면에는 별도 크레딧 단가·MP3 다운로드 버튼이 노출되지 않음 (현재는 발음 교정 완료 `edge-tts` MP3 15개 적용됨).

### 시댄스 4컷 생성용 프롬프트 (그대로 복사용)
1. **`SHOT_01_hotel.mp4` (`9s`, `KF_01_hotel.jpg`, `252 cr`)**:
   > `Slow cinematic push-in, shallow depth of field. In a bright calm Osaka hotel room in morning daylight, a young Korean woman in a light beige blazer, ivory knit top, and charcoal trousers gently places a navy zippered medical cooling pouch inside her open carry-on suitcase, checks her wristwatch, and shows a slightly thoughtful expression. Subtle realistic motion, natural lighting, no text, no watermark.`
2. **`SHOT_02_osaka.mp4` (`7s`, `KF_02_osaka.jpg`, `196 cr`)**:
   > `Smooth gimbal tracking shot from the side. Along a clean sunlit Osaka Dotonbori riverside walkway, the same young Korean woman in a light beige blazer holds her navy zippered cooling pouch securely against her side, glances at her smartphone map with calm focus, and walks naturally. Realistic daylight, subtle background movement, no text, no watermark.`
3. **`SHOT_03_airport.mp4` (`8s`, `KF_03_airport.jpg`, `224 cr`)**:
   > `Gentle subtle horizontal pan in natural airport terminal daylight. Inside Kansai International Airport departure hall, the same young Korean woman in a light beige blazer holds her navy medical cooling pouch and a clean white document folder, looks calmly toward the security checkpoint ahead, and exhales slightly with composed confidence. Realistic travelers softly blurred in background, no text, no watermark.`
4. **`SHOT_04_ending.mp4` (`7s`, `KF_04_ending.jpg`, `196 cr`)**:
   > `Slow gentle dolly-out during warm golden hour inside an airplane cabin beside the window. The same young Korean woman in a light beige blazer rests her hand lightly on the navy medical cooling pouch on the tray table, looks softly out at the glowing clouds, and gives a relieved gentle smile. Warm cinematic light, no text, no watermark.`

---

## 3. 다른 환경에서 이어서 작업하는 방법

### A. 폴더 구조 (`docs/demo-studio/`)
| 폴더 | 내용 |
| --- | --- |
| `keyframes/` | 나노바나나 레퍼런스 시트 + 4장 키프레임 (`REF_minji_sheet.jpg`, `KF_01~04.jpg`) |
| `storyboard/` | 콘티 슬레이트 PNG 4장 (`SB_01~04.png`) |
| `xray/` | 라이트 디자인 인포그래픽 6장 (`XRAY_01~06.png`) |
| `overlays_v6/` | 스크롤 안전 라이트 자막·배지 오버레이 17장 (`V6_*.png`) |
| `clips/` | 로컬호스트 연속 여정 인터랙티브 UI 녹화본 3종 (`UI_MASTER_v5.mp4`, `UI_S1_hybrid.mp4`, `UI_S5_clean.mp4`) |
| `narration/` | 발음 교정 대본 + `edge-tts` MP3 15개 (`clips_v5/`) |
| `audio/` | 앰비언트 BGM (`coldtrip_bgm_v5_287s.mp3`) |
| `capcut-project/` | `coldtrip-promo-v7` (최신) + 이전 버전(`v4`, `v6`) CapCut 드래프트 JSON |
| `scripts/` | 녹화·렌더링·TTS·BGM·최종 MP4 조립 스크립트 + `relink-capcut-paths.py` |
| `seedance/` | 생성한 시댄스 MP4 4컷(`SHOT_01~04_*.mp4`)을 넣을 위치 |

### B. CapCut Desktop에서 `coldtrip-promo-v7` 경로 재연결하기
```bash
# 새 환경에서 repo 루트의 docs/demo-studio 경로로 draft_info.json 내부 절대경로 일괄 치환
python docs/demo-studio/scripts/relink-capcut-paths.py \
  --draft docs/demo-studio/capcut-project/coldtrip-promo-v7/draft_info.json \
  --demo-root "<새_PC의_docs/demo-studio_절대경로>"
```
그 뒤 `coldtrip-promo-v7` 폴더 전체를 CapCut 드래프트 경로(`%LOCALAPPDATA%\CapCut\User Data\Projects\com.lveditor.draft\coldtrip-promo-v7`)로 복사하면 바로 열립니다.

### C. 최종 MP4 빌드 & HTML 삽입
```bash
# 의존성: Node.js + ffmpeg-static + ffprobe-static
cd docs/demo-studio
# (시댄스 4컷이 있으면 clips_seedance/ 에 SHOT_01~04 MP4 배치 시 자동 적용!)
node scripts/render-final-mp4.mjs ../presentation/assets/coldtrip-demo.mp4
```

### D. MCP / 외부 도구 참고
- `JmsLdrn/capcut-mcp`: 기본 CapCut JSON 편집
- `sun-guannan/VectCutAPI` (`draft_profile: "capcut_modern"`): 네이티브 트랜지션(`Dissolve`)·키프레임(`uniform_scale`)·다중 트랙 지원
- `edge-tts`: `ko-KR-SunHiNeural` (`rate="+3%"`)
- ColdTrip 시연 계정 (`localhost:5173`): `coldtrip.demo.video@example.com` (로컬 시드 DB 기준)
