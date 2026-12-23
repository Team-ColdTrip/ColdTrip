// Renders 4 sleek frosted-light director's storyboard slate badges (top-right corner)
// harmonized with ColdTrip Clinical Light Design System, while keeping KF_01~04.jpg
// 100% text-free for Seedance 2.6 Flash Image-to-Video generation.
import { chromium } from 'playwright-core';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const studio = path.resolve(__dirname, '..');
const outDir = path.join(studio, 'assets', 'storyboard');
fs.mkdirSync(outDir, { recursive: true });

const CHROME_EXE = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
const fontB64 = fs.readFileSync('C:\\SSAFY\\workspace\\1stprj\\ColdTrip\\.run-medandro-pr109\\frontend\\public\\fonts\\PretendardVariable.woff2').toString('base64');
const fontData = `data:font/woff2;base64,${fontB64}`;

const slates = [
  {
    file: 'SB_01_hotel.png',
    num: 'SHOT #01 · 8.5s',
    model: 'Seedance 2.6 Flash (I2V)',
    cam: 'Slow Push-In · 얕은 심도',
    action: '파우치를 캐리어에 정리 → 손목시계 확인 → 고민 표정',
    ref: 'KF_01_hotel.jpg',
  },
  {
    file: 'SB_02_osaka.png',
    num: 'SHOT #02 · 6.5s',
    model: 'Seedance 2.6 Flash (I2V)',
    cam: 'Gimbal Tracking · 측면 이동',
    action: '도톤보리 강변 산책 → 파우치 고정 → 스마트폰 지도 확인',
    ref: 'KF_02_osaka.jpg',
  },
  {
    file: 'SB_03_airport.png',
    num: 'SHOT #03 · 7.0s',
    model: 'Seedance 2.6 Flash (I2V)',
    cam: 'Gentle Pan · 자연광 유지',
    action: '영문 소견서 + 파우치 든 채 보안검색대 방향 응시',
    ref: 'KF_03_airport.jpg',
  },
  {
    file: 'SB_04_ending.png',
    num: 'SHOT #04 · 5.5s',
    model: 'Seedance 2.6 Flash (I2V)',
    cam: 'Slow Dolly-Out · 골든 아워',
    action: '창밖 구름 바라보며 파우치에 손 얹고 안심 미소',
    ref: 'KF_04_ending.jpg',
  },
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
  .slate {
    position: absolute; top: 34px; right: 44px; width: 520px;
    background: rgba(255, 255, 255, 0.93);
    border: 1.5px dashed rgba(15, 76, 129, 0.42);
    border-radius: 18px;
    padding: 16px 22px;
    color: #0F172A;
    box-shadow: 0 14px 36px rgba(15, 23, 42, 0.16), 0 2px 8px rgba(15, 23, 42, 0.06);
  }
  .head {
    display: flex; justify-content: space-between; align-items: center; gap: 12px;
    padding-bottom: 10px; margin-bottom: 10px;
    border-bottom: 1px solid #E2E8F0;
    white-space: nowrap;
  }
  .badge {
    font-size: 13px; font-weight: 800; letter-spacing: 0.07em;
    color: #FFFFFF; background: linear-gradient(90deg, #0F766E, #0F4C81);
    border-radius: 7px; padding: 4px 10px;
  }
  .model { font-size: 13px; font-weight: 700; color: #0F4C81; }
  .row { display: flex; gap: 10px; font-size: 14px; line-height: 1.48; margin-top: 6px; }
  .k { width: 58px; flex-shrink: 0; color: #64748B; font-weight: 700; }
  .v { color: #1E293B; font-weight: 600; }
  .note {
    margin-top: 10px; padding-top: 8px;
    border-top: 1px solid #E2E8F0;
    font-size: 12.5px; color: #64748B; font-weight: 500;
  }
  .note strong { color: #B45309; font-weight: 700; }
`;

const browser = await chromium.launch({ executablePath: CHROME_EXE, headless: true });
const page = await browser.newPage({ viewport: { width: 1920, height: 1080 }, deviceScaleFactor: 1 });
for (const s of slates) {
  const html = `<div class="slate">
    <div class="head"><span class="badge">STORYBOARD · ${s.num}</span><span class="model">${s.model}</span></div>
    <div class="row"><span class="k">카메라</span><span class="v">${s.cam}</span></div>
    <div class="row"><span class="k">모션</span><span class="v">${s.action}</span></div>
    <div class="note"><strong>[임시 콘티]</strong> 최종 생성 시 원본 ${s.ref} 투입 후 본 트랙 OFF</div>
  </div>`;
  await page.setContent(`<!doctype html><html lang="ko"><head><meta charset="utf-8"><style>${css}</style></head><body>${html}</body></html>`, { waitUntil: 'networkidle' });
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(80);
  await page.screenshot({ path: path.join(outDir, s.file), type: 'png', omitBackground: true });
  console.log('Light Slate:', s.file);
}
await browser.close();
