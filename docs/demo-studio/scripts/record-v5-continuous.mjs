// Records ONE continuous, seamless Osaka ColdTrip user journey (1440x810 -> 1920x1080@30fps)
// from Multi-Turn AI QuickSetup (4 live turns -> 10/10!) -> Map & Route & Flight Details ->
// Safety Report & Interactive Cooler/What-If Flips -> RAG AI Q&A (chip + custom typed question) ->
// Snapshot Save & My Trips Title Edit & Notices -> Reviews Search & AI Summary.
// Writes exact millisecond chapter markers to markers.json so we slice cleanly with ZERO fake restarts!
import { chromium } from 'playwright-core';
import { execFileSync } from 'node:child_process';
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const require = createRequire(import.meta.url);
const ffmpeg = require('ffmpeg-static');
const ffprobe = require('ffprobe-static').path;

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const studioRoot = path.resolve(__dirname, '..');
const outDir = path.join(studioRoot, 'clips_v6');
const tmpDir = path.join(outDir, '_tmp_webm');
fs.mkdirSync(tmpDir, { recursive: true });

const BASE_URL = 'http://localhost:5173';
const VIEWPORT = { width: 1440, height: 810 };
const CHROME_EXE = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
const DEMO_EMAIL = 'coldtrip.demo.video@example.com';
const DEMO_PW = 'ColdTripDemo!2026';

const sleep = (ms) => new Promise((r) => setTimeout(r, ms));

const CURSOR_INIT_SCRIPT = () => {
  const ensureOverlay = () => {
    if (document.getElementById('__ct_demo_cursor')) return;
    const style = document.createElement('style');
    style.textContent = `
      #__ct_demo_cursor {
        position: fixed; top: 0; left: 0; width: 30px; height: 30px;
        pointer-events: none; z-index: 2147483647;
        transform: translate3d(-100px, -100px, 0);
        filter: drop-shadow(0 5px 10px rgba(15, 23, 42, 0.34));
      }
      #__ct_demo_cursor svg {
        width: 28px; height: 28px; transform-origin: 4px 3px;
        transition: transform 0.11s cubic-bezier(0.22, 1, 0.36, 1);
      }
      #__ct_demo_cursor.is-down svg { transform: scale(0.80); }
      .__ct_ripple {
        position: fixed; width: 18px; height: 18px;
        margin-left: -9px; margin-top: -9px; border-radius: 50%;
        border: 3px solid #0F766E; background: rgba(15, 118, 110, 0.22);
        pointer-events: none; z-index: 2147483646;
        animation: __ct_ripple_anim 0.56s cubic-bezier(0.16, 1, 0.3, 1) forwards;
      }
      .__ct_ripple::after {
        content: ""; position: absolute; inset: -5px; border-radius: 50%;
        border: 2px solid rgba(15, 76, 129, 0.55);
      }
      @keyframes __ct_ripple_anim {
        0%   { transform: scale(0.5); opacity: 1; }
        100% { transform: scale(3.7); opacity: 0; }
      }
      .__ct_focus_glow {
        outline: 2.5px solid rgba(15, 118, 110, 0.68) !important;
        box-shadow: 0 0 0 5px rgba(15, 118, 110, 0.14) !important;
      }
      * { cursor: none !important; }
    `;
    (document.head || document.documentElement).appendChild(style);
    const cur = document.createElement('div');
    cur.id = '__ct_demo_cursor';
    cur.innerHTML = `<svg viewBox="0 0 28 28" fill="none" xmlns="http://www.w3.org/2000/svg">
      <path d="M5 3.2L22.6 13.4C23.5 13.9 23.3 15.2 22.3 15.4L14.5 17.2L10.7 24.3C10.2 25.2 8.9 25 8.6 24L4.2 4.6C4 3.6 4.1 2.7 5 3.2Z"
        fill="#FFFFFF" stroke="#0F172A" stroke-width="2.2" stroke-linejoin="round"/>
      <circle cx="13.5" cy="14" r="2.2" fill="#0F766E" opacity="0.92"/>
    </svg>`;
    (document.body || document.documentElement).appendChild(cur);
  };
  window.__ctCursorPos = window.__ctCursorPos || { x: 720, y: 405 };
  window.__ctSetCursor = (x, y) => {
    ensureOverlay();
    window.__ctCursorPos = { x, y };
    const el = document.getElementById('__ct_demo_cursor');
    if (el) el.style.transform = `translate3d(${x - 4}px, ${y - 3}px, 0)`;
  };
  window.__ctPulseClick = (x, y) => {
    ensureOverlay();
    const cur = document.getElementById('__ct_demo_cursor');
    if (cur) { cur.classList.add('is-down'); setTimeout(() => cur.classList.remove('is-down'), 150); }
    const r = document.createElement('div');
    r.className = '__ct_ripple'; r.style.left = `${x}px`; r.style.top = `${y}px`;
    document.body.appendChild(r); setTimeout(() => r.remove(), 600);
  };
  window.__ctSetGlow = (active) => {
    document.querySelectorAll('.__ct_focus_glow').forEach((e) => e.classList.remove('__ct_focus_glow'));
    if (active && document.activeElement && document.activeElement !== document.body) {
      document.activeElement.classList.add('__ct_focus_glow');
    }
  };
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => { ensureOverlay(); window.__ctSetCursor(window.__ctCursorPos.x, window.__ctCursorPos.y); });
  } else {
    ensureOverlay(); window.__ctSetCursor(window.__ctCursorPos.x, window.__ctCursorPos.y);
  }
};

const cursorState = new WeakMap();

async function glideTo(page, tx, ty, durationMs = 540) {
  const from = cursorState.get(page) || { x: 720, y: 405 };
  const steps = Math.max(14, Math.round(durationMs / 20));
  const midX = (from.x + tx) / 2 + (ty - from.y) * 0.06;
  const midY = (from.y + ty) / 2 - (tx - from.x) * 0.05;
  for (let i = 1; i <= steps; i++) {
    const t = i / steps;
    const ease = t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2;
    const u = 1 - ease;
    const x = u * u * from.x + 2 * u * ease * midX + ease * ease * tx;
    const y = u * u * from.y + 2 * u * ease * midY + ease * ease * ty;
    await page.mouse.move(x, y);
    await page.evaluate(([cx, cy]) => window.__ctSetCursor?.(cx, cy), [x, y]);
    await sleep(durationMs / steps);
  }
  cursorState.set(page, { x: tx, y: ty });
}

async function moveToLocator(page, loc, durationMs = 540) {
  await loc.scrollIntoViewIfNeeded().catch(() => {});
  await sleep(180);
  const box = await loc.boundingBox();
  if (!box) return null;
  const tx = box.x + Math.min(Math.max(box.width * 0.5, 14), box.width - 14);
  const ty = box.y + Math.min(Math.max(box.height * 0.5, 10), box.height - 10);
  await glideTo(page, tx, ty, durationMs);
  return { x: tx, y: ty, box };
}

async function fxClick(page, loc, durationMs = 520, afterWait = 350) {
  const pos = await moveToLocator(page, loc, durationMs);
  if (!pos) return false;
  await sleep(130);
  await page.evaluate(([cx, cy]) => window.__ctPulseClick?.(cx, cy), [pos.x, pos.y]);
  await loc.click();
  await sleep(afterWait);
  return true;
}

async function fxType(page, loc, text, perCharMin = 36, perCharMax = 64, clearFirst = true) {
  await fxClick(page, loc, 480, 180);
  await page.evaluate(() => window.__ctSetGlow?.(true));
  if (clearFirst) {
    await page.keyboard.press('Control+A');
    await page.keyboard.press('Backspace');
    await sleep(120);
  }
  for (const ch of [...text]) {
    await page.keyboard.insertText(ch);
    await sleep(perCharMin + Math.random() * (perCharMax - perCharMin));
  }
  await sleep(240);
  await page.evaluate(() => window.__ctSetGlow?.(false));
}

async function smoothScrollTo(page, y, durationMs = 900) {
  const startY = await page.evaluate(() => window.scrollY);
  const delta = y - startY;
  const steps = Math.max(18, Math.round(durationMs / 24));
  for (let i = 1; i <= steps; i++) {
    const p = i / steps;
    const ease = p < 0.5 ? 2 * p * p : -1 + (4 - 2 * p) * p;
    await page.evaluate((top) => window.scrollTo({ top, behavior: 'instant' }), Math.round(startY + delta * ease));
    await sleep(durationMs / steps);
  }
}

async function clickFirstFx(page, fns, timeout = 7000, durationMs = 460, afterWait = 360) {
  const end = Date.now() + timeout;
  while (Date.now() < end) {
    for (const fn of fns) {
      const loc = fn(page);
      try {
        if ((await loc.count()) > 0 && (await loc.first().isVisible())) {
          await fxClick(page, loc.first(), durationMs, afterWait);
          return true;
        }
      } catch {}
    }
    await sleep(200);
  }
  return false;
}

const browser = await chromium.launch({
  executablePath: CHROME_EXE,
  headless: true,
  args: ['--disable-gpu-sandbox', '--lang=ko-KR'],
});

// Authenticate once cleanly before starting master recording
const authCtx = await browser.newContext({ viewport: VIEWPORT, locale: 'ko-KR' });
const authPage = await authCtx.newPage();
await authPage.goto(`${BASE_URL}/login`, { waitUntil: 'networkidle', timeout: 20000 });
await authPage.locator('input[type="email"]').fill(DEMO_EMAIL);
await authPage.locator('input[type="password"]').fill(DEMO_PW);
await authPage.locator('button[type="submit"]').click();
await authPage.waitForURL((u) => !u.pathname.startsWith('/login'), { timeout: 10000 }).catch(() => {});
await sleep(700);
const sessionEntries = await authPage.evaluate(() => {
  const out = [];
  for (let i = 0; i < sessionStorage.length; i++) {
    const k = sessionStorage.key(i);
    out.push([k, sessionStorage.getItem(k)]);
  }
  return out;
});
await authCtx.close();

// Start ONE continuous recorded session
const ctx = await browser.newContext({
  viewport: VIEWPORT,
  locale: 'ko-KR',
  recordVideo: { dir: tmpDir, size: VIEWPORT },
});
await ctx.addInitScript(({ origin, entries }) => {
  if (window.location.origin === origin) {
    for (const [k, v] of entries) if (sessionStorage.getItem(k) == null) sessionStorage.setItem(k, v);
  }
}, { origin: BASE_URL, entries: sessionEntries });
await ctx.addInitScript(CURSOR_INIT_SCRIPT);

const page = await ctx.newPage();
page.setDefaultTimeout(18000);
const video = page.video();
const T0 = Date.now();
const marks = {};
const mark = (name) => {
  marks[name] = Number(((Date.now() - T0) / 1000).toFixed(3));
  console.log(`[MARK] ${name} = ${marks[name]}s`);
};

// --- S1: Home -> Multi-turn AI QuickSetup (4 live turns -> 10/10!) ---
await page.goto(`${BASE_URL}/`, { waitUntil: 'networkidle' });
await glideTo(page, 680, 340, 420);
await sleep(900);
mark('S1_multiturn_start');
await fxClick(page, page.getByRole('link', { name: '여행 안전 체크' }).first(), 650, 900);
await page.waitForURL(/\/explore/);
await sleep(900);

// Turn 1: Live Korean sentence
const ta = page.locator('textarea').first();
await fxType(page, ta, '오사카 우메다에서 오전 11시에 출발해 도톤보리를 거쳐 간사이 공항으로 가요. 마운자로 6펜이에요.', 34, 58, true);
await sleep(500);
await fxClick(page, page.getByRole('button', { name: '한 번에 설정' }).first(), 520, 400);
await page.getByRole('button', { name: /직접 지참/ }).waitFor({ state: 'visible', timeout: 25000 }).catch(() => {});
await sleep(2600);
// Gently inspect 7/10 parsed chips
await glideTo(page, 460, 430, 620);
await glideTo(page, 820, 430, 640);
await sleep(1400);

// Turn 2: 직접 지참 -> 8/10
mark('S1_turn2_carry');
await clickFirstFx(page, [(p) => p.getByRole('button', { name: /직접 지참/ })], 10000, 560, 1200);
await page.getByRole('button', { name: /미개봉/ }).waitFor({ state: 'visible', timeout: 18000 }).catch(() => {});
await sleep(2200);

// Turn 3: 미개봉 -> 9/10
mark('S1_turn3_unopened');
await clickFirstFx(page, [(p) => p.getByRole('button', { name: /미개봉/ })], 10000, 560, 1200);
await page.getByRole('button', { name: /의료용 파우치/ }).waitFor({ state: 'visible', timeout: 18000 }).catch(() => {});
await sleep(2200);

// Turn 4: 의료용 파우치 -> 10/10!
mark('S1_turn4_pouch');
await clickFirstFx(page, [(p) => p.getByRole('button', { name: /의료용 파우치/ })], 10000, 560, 1500);
await sleep(3400);
await smoothScrollTo(page, 180, 750);
await sleep(1600);
await smoothScrollTo(page, 0, 650);
await sleep(900);

// Hand off seamlessly into structured setup / map!
await clickFirstFx(page, [
  (p) => p.getByRole('button', { name: /확인한 조건 저장하고 직접 설정/ }),
  (p) => p.getByRole('button', { name: /지도 · 동선으로 이동/ }),
], 8000, 600, 1200);
mark('S1_multiturn_end');

// --- S2: Continuous Route Flow (verify carried conditions -> Step 5 Map -> add/verify places & flight details) ---
mark('S2_route_start');
await sleep(1800);
// Click through step tab straight to 지도 · 동선 (keeping all AI-populated values!)
await clickFirstFx(page, [(p) => p.getByRole('button', { name: /지도 · 동선/ })], 7000, 600, 1200);
await sleep(1800);

// If origin/dest aren't pre-bound as pins yet, search & select them live (Korean restoration + waypoint!)
const needsOrigin = (await page.getByRole('button', { name: /출발지 선택/ }).count()) > 0;
if (needsOrigin) {
  await fxClick(page, page.getByRole('button', { name: /출발지 선택/ }).first(), 520, 450);
  const s1 = page.locator('.travel-route-panel input[type="search"], .travel-route-panel input[type="text"], input[placeholder*="장소"], input[placeholder*="검색"]').first();
  await fxType(page, s1, '오사카 우메다', 60, 95, true);
  await page.keyboard.press('Enter');
  await sleep(1800);
  await clickFirstFx(page, [(p) => p.getByRole('button', { name: '출발지로 선택' })], 7000, 520, 900);
}
// Show waypoint search (도톤보리)
const wpBtn = page.getByRole('button', { name: /경유지 선택|경유지 추가/ }).first();
if ((await wpBtn.count()) > 0 && (await wpBtn.isVisible())) {
  await fxClick(page, wpBtn, 540, 500);
  const sWp = page.locator('.travel-route-panel input[type="search"], .travel-route-panel input[type="text"], input[placeholder*="장소"], input[placeholder*="검색"]').first();
  if ((await sWp.count()) > 0 && (await sWp.isVisible())) {
    await fxType(page, sWp, '도톤보리', 62, 96, true);
    await page.keyboard.press('Enter');
    await sleep(1700);
    await clickFirstFx(page, [(p) => p.getByRole('button', { name: '경유지로 추가' })], 7000, 540, 1000);
  }
}
const needsDest = (await page.getByRole('button', { name: /도착지 선택/ }).count()) > 0;
if (needsDest) {
  await fxClick(page, page.getByRole('button', { name: /도착지 선택/ }).first(), 520, 450);
  const s2 = page.locator('.travel-route-panel input[type="search"], .travel-route-panel input[type="text"], input[placeholder*="장소"], input[placeholder*="검색"]').first();
  await fxType(page, s2, '간사이', 62, 96, true);
  await page.keyboard.press('Enter');
  await sleep(2600);
  // Gently hover the unclipped '현장 후기 3건' AI summary box so viewers appreciate the fix!
  const revSum = page.getByText(/현장 후기 3건/).first();
  if ((await revSum.count()) > 0 && (await revSum.isVisible())) {
    await moveToLocator(page, revSum, 540);
    await sleep(1600);
  }
  await clickFirstFx(page, [(p) => p.getByRole('button', { name: '도착지로 선택' })], 7000, 520, 1100);
}
await sleep(1600);
// Briefly open 항공편 · 세부 설정 to showcase airport deadline (-120분) UX!
const flightBtn = page.getByRole('button', { name: /항공편 · 세부 설정/ }).first();
if ((await flightBtn.count()) > 0 && (await flightBtn.isVisible())) {
  await fxClick(page, flightBtn, 560, 1400);
  await sleep(1800);
  // Close modal/panel gracefully if close button exists
  await clickFirstFx(page, [
    (p) => p.getByRole('button', { name: /닫기|확인|적용/ }),
  ], 2500, 460, 600);
}
// Sweep across the completed multi-stop map route!
await glideTo(page, 860, 340, 680);
await glideTo(page, 1010, 450, 720);
await glideTo(page, 780, 560, 700);
await sleep(1600);
await clickFirstFx(page, [(p) => p.getByRole('button', { name: /내 맞춤 안전 리포트 보기|안전 리포트 보기/ })], 7000, 580, 1100);
mark('S2_route_end');

// --- S3: Safety Report + Curve Hover + Interactive Cooler Flips + +5℃ What-If! ---
mark('S3_report_start');
await page.getByText(/예상 약 온도/).first().waitFor({ state: 'visible', timeout: 18000 }).catch(() => {});
await sleep(2200);
// Inspect verdict cards
await glideTo(page, 370, 290, 620);
await glideTo(page, 760, 290, 620);
await glideTo(page, 1100, 290, 620);
await smoothScrollTo(page, 420, 900);
// Sweep along temperature curve chart
const chart = page.locator('svg').filter({ has: page.locator('path') }).first();
const cbox = await chart.boundingBox().catch(() => null);
if (cbox && cbox.width > 200) {
  await glideTo(page, cbox.x + cbox.width * 0.20, cbox.y + cbox.height * 0.48, 600);
  await sleep(700);
  await glideTo(page, cbox.x + cbox.width * 0.50, cbox.y + cbox.height * 0.46, 750);
  await sleep(700);
  await glideTo(page, cbox.x + cbox.width * 0.84, cbox.y + cbox.height * 0.44, 750);
  await sleep(800);
}
// Open What-if cooler comparison & flip ALL options live so viewer sees verdict + curve change!
await smoothScrollTo(page, 760, 900);
await sleep(600);
await clickFirstFx(page, [(p) => p.getByText(/조건 바꿔 다시 계산하기/)], 3500, 520, 900);
await sleep(900);
// Flip: 보냉백 없음
await clickFirstFx(page, [(p) => p.getByRole('button', { name: /보냉백 없음/ })], 3000, 540, 2000);
await smoothScrollTo(page, 380, 720);
await sleep(1400);
await smoothScrollTo(page, 760, 720);
// Flip: 일반 아이스팩
await clickFirstFx(page, [(p) => p.getByRole('button', { name: /일반 아이스팩/ })], 3000, 540, 2000);
await smoothScrollTo(page, 380, 720);
await sleep(1400);
await smoothScrollTo(page, 760, 720);
// Toggle +5℃ hotter what-if!
await clickFirstFx(page, [(p) => p.getByRole('button', { name: /5℃ 더 더울 시/ })], 3000, 540, 2200);
// Flip back to 의료용 보냉백 (optimal!)
await clickFirstFx(page, [(p) => p.getByRole('button', { name: /의료용 보냉백/ })], 3000, 540, 2000);
await smoothScrollTo(page, 360, 780);
await sleep(2000);
mark('S3_report_end');

// --- S4: RAG AI Safety Guide + Chip Question + Custom Typed Question + Source Link Hover ---
mark('S4_qa_start');
await smoothScrollTo(page, 520, 820);
await sleep(800);
const qChip = page.getByRole('button', { name: /이 동선에서 가장 먼저 바꿀 점은/ }).first();
if ((await qChip.count()) > 0 && (await qChip.isVisible())) {
  await fxClick(page, qChip, 560, 500);
  await page.getByText(/AI 답변/).first().waitFor({ state: 'visible', timeout: 18000 }).catch(() => {});
  await sleep(3400);
}
// Type a custom Korean follow-up question live!
const qBox = page.locator('input[placeholder*="숙소"], textarea[placeholder*="숙소"], textarea[placeholder*="질문"], input[placeholder*="질문"]').first();
if ((await qBox.count()) > 0 && (await qBox.isVisible())) {
  await fxType(page, qBox, '아이스팩이 약에 직접 닿으면 해동 후 써도 되나요?', 38, 62, true);
  await sleep(350);
  await clickFirstFx(page, [(p) => p.getByRole('button', { name: /질문 보내기|보내기|전송/ })], 3000, 480, 500);
  await sleep(5200);
}
await smoothScrollTo(page, 280, 800);
const srcLink = page.locator('a[href^="http"]').first();
if ((await srcLink.count()) > 0) {
  await moveToLocator(page, srcLink, 640);
  await sleep(2200);
}
mark('S4_qa_end');

// --- S5: Save Snapshot -> /my-trips title edit & open snapshot -> /notices ---
mark('S5_snap_start');
await smoothScrollTo(page, 0, 750);
await sleep(700);
await fxClick(page, page.getByRole('button', { name: /일정 저장/ }).first(), 580, 1600);
await sleep(1000);
await fxClick(page, page.getByRole('link', { name: '내 일정' }).first(), 600, 900);
await page.waitForURL(/\/my-trips/, { timeout: 12000 }).catch(() => {});
await sleep(1800);
// Edit title briefly to showcase interactive trip management!
const editBtn = page.getByRole('button', { name: '제목 수정' }).first();
if ((await editBtn.count()) > 0 && (await editBtn.isVisible())) {
  await fxClick(page, editBtn, 560, 600);
  const tInput = page.locator('input[type="text"]').first();
  if ((await tInput.count()) > 0 && (await tInput.isVisible())) {
    await fxType(page, tInput, '민지 씨 오사카 귀국일 콜드트립', 45, 72, true);
    await clickFirstFx(page, [(p) => p.getByRole('button', { name: /저장|확인/ })], 3000, 460, 1000);
  }
}
await sleep(1400);
await smoothScrollTo(page, 380, 850);
await sleep(1800);
await smoothScrollTo(page, 0, 700);
// Visit /notices for official travel updates!
await fxClick(page, page.getByRole('link', { name: '공지사항' }).first(), 620, 900);
await page.waitForURL(/\/notices/, { timeout: 10000 }).catch(() => {});
await sleep(2200);
await smoothScrollTo(page, 320, 850);
await sleep(2000);
await smoothScrollTo(page, 0, 700);
mark('S5_snap_end');

// --- S6: /reviews Osaka filter -> search "난바" -> KIX T1 AI review summary ---
mark('S6_reviews_start');
await fxClick(page, page.getByRole('link', { name: '현장 후기' }).first(), 620, 900);
await page.waitForURL(/\/reviews/, { timeout: 10000 }).catch(() => {});
await sleep(1500);
await fxClick(page, page.getByRole('button', { name: '오사카', exact: true }).first(), 560, 1200);
await sleep(1100);
const sbox = page.locator('input[type="search"]').first();
if ((await sbox.count()) > 0) {
  await fxType(page, sbox, '난바', 85, 130, true);
  await sleep(1800);
  await fxClick(page, sbox, 420, 120);
  await page.keyboard.press('Control+A');
  await page.keyboard.press('Backspace');
  await sleep(1200);
}
await clickFirstFx(page, [
  (p) => p.locator('a, button').filter({ hasText: /간사이 국제공항 \(KIX T1\)/ }),
], 5000, 600, 1100);
await page.waitForLoadState('networkidle').catch(() => {});
await sleep(1600);
await smoothScrollTo(page, 420, 900);
const aiBadge = page.getByText(/AI 후기 요약/).first();
if ((await aiBadge.count()) > 0 && (await aiBadge.isVisible())) {
  await moveToLocator(page, aiBadge, 600);
  await sleep(1800);
}
await smoothScrollTo(page, 760, 900);
await sleep(2400);
mark('S6_reviews_end');

await page.close();
await ctx.close();
await browser.close();

const webm = await video.path();
const masterMp4 = path.join(outDir, 'UI_MASTER_v5.mp4');
console.log('Transcoding master continuous capture to 1920x1080@30fps...');
execFileSync(ffmpeg, [
  '-y', '-i', webm,
  '-vf', 'scale=1920:1080:flags=lanczos',
  '-c:v', 'libx264', '-preset', 'medium', '-crf', '17',
  '-pix_fmt', 'yuv420p', '-r', '30', '-movflags', '+faststart', '-an',
  masterMp4,
], { stdio: 'pipe' });

const totalDur = parseFloat(execFileSync(ffprobe, [
  '-v', 'error', '-show_entries', 'format=duration',
  '-of', 'default=nw=1:nk=1', masterMp4,
], { encoding: 'utf8' }).trim());

marks.total_master_dur = Number(totalDur.toFixed(3));
fs.writeFileSync(path.join(outDir, 'markers.json'), JSON.stringify(marks, null, 2));
console.log(`=== MASTER CONTINUOUS JOURNEY DONE: ${totalDur.toFixed(2)}s (${(fs.statSync(masterMp4).size / 1024 / 1024).toFixed(2)} MB) ===`);
console.log(JSON.stringify(marks, null, 2));
