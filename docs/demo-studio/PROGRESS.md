# ColdTrip 발표·시연 영상 작업 진행 요약 (임시 백업)

- **백업 시각**: 2026-12-23 17:48 KST
- **브랜치**: `docs/final-presentation-demo` (기준 커밋: `origin/develop` `c0ca322`)
- **로컬 원본 작업 폴더**: `C:\SSAFY\workspace\1stprj\.demo-studio\`

## 1. 완료된 산출물

### 발표자료 (영상 포함 총 9분 45초)
- `docs/presentation/index.html` — 20슬라이드, `발표 4분 58초 + 영상 4분 47초 = 9분 45초`, Slide 10 `<video src="assets/coldtrip-demo.mp4">` + 인쇄용 포스터 적용, FE `185` / BE `255` 반영, Slide 20 실배포 URL 추가
- `docs/presentation/script-and-reference.md` — 10분 맞춤 대사·시간 배분표 갱신
- `docs/presentation/ColdTrip-final-presentation.pdf` — 20페이지 16:9 벡터 PDF (`7.84 MB`)
- `docs/presentation/assets/coldtrip-demo-poster.jpg` — Slide 10 대표 프레임

### 데모 영상 소재·프로젝트 (`docs/demo-studio/`)
- `keyframes/` — 나노바나나 레퍼런스 시트 + 4장 키프레임 (`REF_minji_sheet.jpg`, `KF_01~04.jpg`, 텍스트 없음)
- `storyboard/` — 디렉터 콘티 슬레이트 PNG 4장 (`SB_01~04.png`, 라이트 디자인)
- `xray/` — 라이트 디자인 인포그래픽 6장 (`XRAY_01~06.png`, 하단 푸터/테스트 수치/딥시크·무료 모델 문구 제거, 엔딩은 로고+주소만)
- `overlays_v6/` — 스크롤 구간 상단 배지 겹침 제거된 라이트 오버레이 17장 (`V6_*.png`)
- `clips/` — 최신 `http://localhost:5173` 기준 연속 여정 인터랙티브 UI 녹화본 (커서 이동 + 클릭 리플 + 한글 타이핑 FX)
  - `UI_MASTER_v5.mp4` (`42.02 MB`, 210.07s — `간사이 국제공항 · 현장 후기 3건` 잘림 수정 확인됨)
  - `UI_S1_hybrid.mp4` (`2.67 MB`, 37.53s — AI 멀티턴 수정본: 문장 입력 `7/10` → 추가 대화 입력 `9/10` → `의료용 파우치` 버튼 `10/10`)
  - `UI_S5_clean.mp4` (`4.69 MB`, 19.93s — `내 일정` 제목 수정 제거 + `/notices`)
- `narration/` — 발음 교정 한국어 대본 (`coldtrip-tts-v5-phonetic.txt`) + `edge-tts` MP3 15개 (`clips_v5/`)
- `audio/coldtrip_bgm_v5_287s.mp3` — 잔잔한 스테레오 앰비언트 BGM (`6.6 MB`, 287.14s)
- `capcut-project/coldtrip-promo-v7/` — 최신 CapCut Desktop 드래프트 JSON (`1920×1080`, `287.14s`, `main 20 / storyboard 4 / overlays 17 / narration 15 / bgm 1`, 미디어 누락 0건)
- `scripts/` — 녹화·렌더링·TTS·BGM·최종 MP4 조립 스크립트 일체

## 2. 진행 중 / 다음 이어서 할 작업
1. **CapCut Web Seedance 2.0 Fast 720p (16:9) 4컷 생성 & 다운로드**
   - 현재 잔여 크레딧: `1,750` (4컷 합계 `868` 크레딧 예정: Shot #1 `9s=252`, Shot #2 `7s=196`, Shot #3 `8s=224`, Shot #4 `7s=196`, 완료 후 예상 잔여 `882`)
   - 다운로드 후 `C:\SSAFY\workspace\1stprj\.demo-studio\clips_seedance\`에 `SHOT_01_hotel.mp4`, `SHOT_02_osaka.mp4`, `SHOT_03_airport.mp4`, `SHOT_04_ending.mp4` 이름으로 저장
2. **CapCut Web 한국어 TTS 확인/교체 (선택)**
   - `/voice-list` 및 `/magic-tools/text-to-speech`에 한국어 음성(293~306종) 존재 확인. 생성 전 단가·MP3 다운로드 버튼은 미표시 상태.
3. **최종 MP4 렌더링 & HTML 삽입**
   - `node docs/demo-studio/scripts/render-final-mp4.mjs docs/presentation/assets/coldtrip-demo.mp4`
   - *(Seedance 클립이 있으면 자동 반영, 없으면 `KF_01~04.jpg` 2배 슈퍼샘플링 Ken Burns로 대체)*
   - *(백업 MP4는 `.demo-studio/exports/coldtrip-demo-v7-backup.mp4`로도 별도 렌더링 진행)*
4. **CapCut 드래프트 최종 저장**
   - `coldtrip-promo-v7`의 `KF_01~04.jpg` 4개를 Seedance 4컷으로 교체 후 `storyboard` 트랙 OFF
5. **최종 PDF 재확인 및 PR 생성/병합**
