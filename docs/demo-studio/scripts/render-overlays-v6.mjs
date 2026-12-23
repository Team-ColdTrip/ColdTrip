// Renders v6 Clinical Light 1920x1080 transparent overlays:
// - Top navbar-bay pills ONLY on scenes where the navbar is visible (ZERO overlap on scrolled cards!)
// - Zero footer, zero 440/445, zero DeepSeek/free-model clutter, crisp Pretendard Variable.
import { chromium } from 'playwright-core';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const studio = path.resolve(__dirname, '..');
const outDir = path.join(studio, 'assets', 'subs_v6');
fs.mkdirSync(outDir, { recursive: true });

const CHROME_EXE = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
const fontB64 = fs.readFileSync('C:\\SSAFY\\workspace\\1stprj\\ColdTrip\\.run-medandro-pr109\\frontend\\public\\fonts\\PretendardVariable.woff2').toString('base64');
const fontData = `data:font/woff2;base64,${fontB64}`;

// showTop: false on scrolled views so report cards / curve / QA / reviews remain 100% unobstructed!
export const OVERLAYS_V6 = [
  { file: 'V6_01a_hotel.png',      ui: false, showTop: true,  ch: '01 · 오사카 귀국일',        tech: '',                                 sub: '오사카 여행 마지막 날, 민지 씨의 가방 속에는\n2~8℃ 냉장 보관이 필수인 마운자로 6펜이 들어 있습니다.' },
  { file: 'V6_01b_dilemma.png',    ui: false, showTop: false, ch: '',                          tech: '',                                 sub: '일찍 찾으면 온도가 오르고, 일반 아이스팩에 닿으면 얼어버릴지도 모릅니다.\n늦게 찾으면 공항 수속을 놓치죠. 이 계산을 ColdTrip으로 처음부터 풀어 봅니다.' },
  { file: 'V6_02_multiturn_a.png', ui: true,  showTop: true,  ch: '02 · AI 멀티턴 설정',      tech: '한 문장 입력 → 7/10 즉시 추출',     sub: '한 문장으로 동선과 약 정보만 적으면\nAI가 10개 중 7개 조건을 바로 채우고, 빠진 것만 물어옵니다.' },
  { file: 'V6_03_multiturn_b.png', ui: true,  showTop: true,  ch: '02 · AI 멀티턴 설정',      tech: '대화 입력(9/10) + 버튼 선택(10/10)', sub: '추가 대화 한 줄로 준비 방식과 개봉 여부를 한 번에 채우고(9/10),\n마지막 보냉 장비만 버튼으로 골라 10개 조건을 완성합니다.' },
  { file: 'V6_04_multiturn_c.png', ui: true,  showTop: false, ch: '',                          tech: '',                                 sub: '일반 명사 오추출과 여행지 초기화를 막아 여러 차례 대화해도 안정적입니다.\n이제 확인된 조건 그대로 지도와 경로로 넘어갑니다.' },
  { file: 'V6_05_osaka.png',       ui: false, showTop: true,  ch: '03 · 오사카 현장 동선',     tech: '',                                 sub: '이제 방금 대화로 정리한 오사카 여정 그대로\n실제 이동 동선을 완성해 보겠습니다.' },
  { file: 'V6_06_route_a.png',     ui: true,  showTop: true,  ch: '03 · 지도 · 연속 경로',     tech: '6개 도시 630곳 · 한국어 이름 복원', sub: '대화 조건이 그대로 이어져 출발·경유·도착지가 연결됩니다.\n검색 카드에서 현장 후기 AI 요약도 함께 확인합니다.' },
  { file: 'V6_07_route_b.png',     ui: true,  showTop: true,  ch: '03 · 지도 · 연속 경로',     tech: 'Redis 4단계 캐시 · 히트 시 27ms',  sub: '경로 24h·환율 3h·기온 1h·검색 10m으로 나눠 캐시해 27ms로 응답합니다.\n항공편 세부 설정과 경유지 도톤보리 경로까지 한 번에 확인합니다.' },
  { file: 'V6_08_report_a.png',    ui: true,  showTop: false, ch: '',                          tech: '',                                 sub: '맞춤 안전 리포트는 한 화면 4블록으로 정리됩니다.\nJava 엔진이 뉴턴 냉각 모델로 매 정각 극값과 교차 시각을 계산합니다.' },
  { file: 'V6_09_report_b.png',    ui: true,  showTop: false, ch: '',                          tech: '',                                 sub: '보냉백 없음 · 일반 아이스팩 · 의료용 보냉백을 오가면\n곡선과 판정이 즉시 바뀌며, +5℃ 더운 날씨까지 비교할 수 있습니다.' },
  { file: 'V6_10_rag_qa_a.png',    ui: true,  showTop: false, ch: '',                          tech: '',                                 sub: 'AI는 Java 계산 결과와 공식 출처 안에서만 설명합니다.\n직접 질문을 입력해도 근거 링크와 함께 답합니다.' },
  { file: 'V6_11_rag_qa_b.png',    ui: false, showTop: false, ch: '',                          tech: '',                                 sub: '공식 규정 5건·뉴스 20건을 벡터 저장소에 복원하고\n숫자·출처 검증, 10초 예산, 예비 모델 자동 전환으로 환각을 차단합니다.' },
  { file: 'V6_12_airport.png',     ui: false, showTop: true,  ch: '06 · 공항 출발 2시간 전',   tech: '',                                 sub: '귀국 당일, 오사카 기온이 예상보다 크게 올랐다면\n저장해 둔 일정은 그대로 신뢰해도 될까요?' },
  { file: 'V6_13a_snapshot.png',   ui: true,  showTop: true,  ch: '06 · 불변 스냅샷 · 409',    tech: 'CURRENT / STALE / UNKNOWN',        sub: '저장 순간의 판정과 곡선을 고정하고, 내 일정에서 언제든 다시 엽니다.\n날씨 변동 시 STALE, 장애 시 UNKNOWN, 충돌은 409로 차단합니다.' },
  { file: 'V6_13b_notices.png',    ui: true,  showTop: true,  ch: '06 · 공지 · 규정 소식',     tech: '최신 여행 규정 안내',               sub: '공지사항에서는 해외 약국 이용 참고와\n최신 ColdTrip 업데이트 소식도 바로 확인할 수 있습니다.' },
  { file: 'V6_14_reviews.png',     ui: true,  showTop: false, ch: '',                          tech: '',                                 sub: '오사카 필터와 검색으로 실제 후기를 바로 찾아봅니다.\n3건 이상 모이면 Spring Batch가 바뀐 곳만 자동 요약합니다.' },
  { file: 'V6_15_ending_kf.png',   ui: false, showTop: true,  ch: '08 · ColdTrip',             tech: '',                                 sub: '약이 얼거나 상할 걱정 없이 떠나는 여행,\nColdTrip이었습니다.' },
];

const css = `
  @font-face {
    font-family: "Pretendard Variable";
    font-weight: 100 900;
    src: url("${fontData}") format("woff2-variations");
  }
  * { box-sizing: border-box; margin: 0; padding: 0; }
  html, body {
    width: 1920px; height: 1080px; overflow: hidden;
    background: transparent !important;
    font-family: "Pretendard Variable", "Malgun Gothic", sans-serif;
    word-break: keep-all;
    -webkit-font-smoothing: antialiased;
  }
  .layer { width: 1920px; height: 1080px; position: relative; }

  .chapter-pill {
    position: absolute; top: 34px; left: 44px;
    display: flex; align-items: center; gap: 11px;
    background: rgba(255, 255, 255, 0.94);
    border: 1.5px solid rgba(15, 76, 129, 0.16);
    border-radius: 999px;
    padding: 10px 20px 10px 14px;
    box-shadow: 0 12px 28px rgba(15, 23, 42, 0.14), 0 2px 6px rgba(15, 23, 42, 0.06);
  }
  .chapter-pill.ui-pos {
    top: 14px; left: 268px;
    padding: 7px 16px 7px 12px;
  }
  .chapter-pill.ui-pos .chapter-title { font-size: 15.5px; }
  .chapter-dot {
    width: 9px; height: 9px; border-radius: 50%;
    background: #0F766E;
    box-shadow: 0 0 0 4px rgba(15, 118, 110, 0.18);
  }
  .chapter-title { font-size: 20px; font-weight: 800; color: #0F172A; letter-spacing: -0.02em; white-space: nowrap; }

  .tech-pill {
    position: absolute; top: 14px; right: 326px;
    display: flex; align-items: center; gap: 8px;
    background: linear-gradient(135deg, rgba(239, 246, 255, 0.96), rgba(240, 253, 250, 0.96));
    border: 1.5px solid rgba(15, 118, 110, 0.30);
    border-radius: 999px;
    padding: 7px 16px;
    font-size: 14.5px; font-weight: 700; color: #0F4C81; letter-spacing: -0.015em;
    box-shadow: 0 8px 20px rgba(15, 76, 129, 0.10), 0 1px 4px rgba(15, 23, 42, 0.05);
    white-space: nowrap;
  }
  .tech-pill::before {
    content: ""; width: 7px; height: 7px; border-radius: 2px;
    background: linear-gradient(135deg, #0F766E, #0F4C81);
  }

  .sub-wrap {
    position: absolute; left: 0; right: 0; bottom: 26px;
    display: flex; justify-content: center; padding: 0 120px;
  }
  .sub-bar {
    position: relative;
    background: rgba(255, 255, 255, 0.95);
    border: 1.5px solid rgba(15, 76, 129, 0.16);
    border-radius: 18px;
    padding: 14px 34px 14px 38px;
    box-shadow: 0 18px 42px rgba(15, 23, 42, 0.16), 0 3px 10px rgba(15, 23, 42, 0.07);
    max-width: 1580px;
    overflow: hidden;
  }
  .sub-bar::before {
    content: ""; position: absolute; left: 0; top: 12px; bottom: 12px; width: 6px;
    border-radius: 0 5px 5px 0;
    background: linear-gradient(180deg, #0F766E 0%, #0F4C81 100%);
  }
  .sub-text {
    font-size: 27px; font-weight: 700; line-height: 1.40;
    color: #0F172A; text-align: center; letter-spacing: -0.02em;
    white-space: pre-line;
  }
`;

const browser = await chromium.launch({ executablePath: CHROME_EXE, headless: true });
const page = await browser.newPage({ viewport: { width: 1920, height: 1080 }, deviceScaleFactor: 1 });
for (const o of OVERLAYS_V6) {
  const chCls = o.ui ? 'chapter-pill ui-pos' : 'chapter-pill';
  const chHtml = (o.showTop && o.ch) ? `<div class="${chCls}"><span class="chapter-dot"></span><span class="chapter-title">${o.ch}</span></div>` : '';
  const techHtml = (o.showTop && o.tech && o.ui) ? `<div class="tech-pill">${o.tech}</div>` : '';
  const subHtml = o.sub ? `<div class="sub-wrap"><div class="sub-bar"><div class="sub-text">${o.sub}</div></div></div>` : '';
  await page.setContent(`<!doctype html><html lang="ko"><head><meta charset="utf-8"><style>${css}</style></head><body><div class="layer">${chHtml}${techHtml}${subHtml}</div></body></html>`, { waitUntil: 'networkidle' });
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(60);
  await page.screenshot({ path: path.join(outDir, o.file), type: 'png', omitBackground: true });
  console.log('V6 Overlay:', o.file);
}
await browser.close();
console.log('=== ALL 17 V6 OVERLAYS DONE ===');
