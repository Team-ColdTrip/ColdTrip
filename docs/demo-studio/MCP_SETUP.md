# MCP & 로컬 데모 스튜디오 재현 가이드 (다른 PC 복원용)

다른 환경에서 `docs/final-presentation-demo` 브랜치를 내려받은 뒤 **동일한 MCP·녹화·TTS·영상 렌더링 환경**을 그대로 복원하는 방법입니다. *(비밀키/토큰 없음)*

## 1. Node.js & Python 패키지 설치
```bash
cd docs/demo-studio
# Windows PowerShell에서는 npm.cmd 사용 권장
npm.cmd install playwright-core ffmpeg-static ffprobe-static
python -m pip install edge-tts
```
- **브라우저**: 시스템 Google Chrome 사용 (`C:\Program Files\Google\Chrome\Application\chrome.exe`)
- **TTS 모델**: `edge-tts` (`ko-KR-SunHiNeural`, `rate="+3%"`, 발음 교정 대본: `narration/coldtrip-tts-v5-phonetic.txt`)

## 2. CapCut MCP & VectCutAPI 설치
```bash
cd docs/demo-studio
git clone https://github.com/JmsLdrn/capcut-mcp.git capcut-mcp
cd capcut-mcp && npm.cmd install && cd ..

git clone https://github.com/sun-guannan/VectCutAPI.git VectCutAPI
cd VectCutAPI
python -m venv .venv
.\.venv\Scripts\python.exe -m pip install -r requirements.txt
copy ..\vectcut-config.json config.json
```
- `vectcut-config.json` 핵심 값:
  - `"draft_profile": "capcut_modern"` (CapCut Desktop **10.x Windows `draft_info.json` 포맷** 호환)
  - `"is_capcut_env": true`

## 3. Antigravity `mcp_config.json` 등록 예시
경로: `%USERPROFILE%\.gemini\config\mcp_config.json` (기존 `notion` 등 서버 유지한 채 아래 두 항목 추가)
```json
{
  "mcpServers": {
    "capcut": {
      "command": "node",
      "args": ["<DEMO_STUDIO_ABS_PATH>/scripts/launch-capcut-mcp.mjs"]
    },
    "vectcut": {
      "command": "<DEMO_STUDIO_ABS_PATH>/VectCutAPI/.venv/Scripts/python.exe",
      "args": ["<DEMO_STUDIO_ABS_PATH>/scripts/launch-vectcut-mcp.py"]
    }
  }
}
```
> **CapCut MCP 한계 참고**: ByteDance 공식 CapCut 클라우드 AI API는 없으므로, 시댄스(Seedance) 영상 생성과 CapCut Pro TTS 다운로드만 CapCut Web UI에서 수행하고 타임라인 편집·트랜지션(`Dissolve`)·키프레임(`uniform_scale`)·다중 트랙 조립은 `vectcut` MCP로 자동화합니다.

## 4. CapCut 프로젝트 열기 (경로 재연결)
```bash
python docs/demo-studio/scripts/relink-capcut-paths.py \
  --draft docs/demo-studio/capcut-project/coldtrip-promo-v7/draft_info.json \
  --demo-root "<새_PC의_docs/demo-studio_절대경로>"
```
재연결 후 `coldtrip-promo-v7` 폴더 전체를 `%LOCALAPPDATA%\CapCut\User Data\Projects\com.lveditor.draft\coldtrip-promo-v7`로 복사해 CapCut Desktop을 실행하면 됩니다.

## 5. ColdTrip 시연 서버 & 재촬영 원칙
- `https://coldtrip.medandro.com/`는 후기/공지 시드가 비어 있으므로 **항상 `http://localhost:5173` 기준으로 촬영**합니다.
- OAuth는 자동화 브라우저 세션 쿠키 제약이 있어 시연용 이메일 계정(`coldtrip.demo.video@example.com`)으로 로그인합니다.
- 전체 히스토리/시댄스 프롬프트는 [`HANDOFF_PROMPT_AND_LOG.md`](./HANDOFF_PROMPT_AND_LOG.md)와 [`SCENARIO_DETAILED.md`](./SCENARIO_DETAILED.md)를 참고하세요.
