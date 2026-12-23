// Records ONLY the 2 targeted patch segments for v7 (strictly on http://localhost:5173):
// 1) UI_S1_hybrid.mp4: Turn 1 typed -> 7/10 -> Turn 2 typed ("직접 챙겨갈 거고 아직 미개봉이에요.") -> 9/10
//    -> Turn 3 button click ("의료용 파우치") -> 10/10 -> click "확인한 조건 저장하고 직접 설정"
// 2) UI_S5_clean.mp4: /my-trips saved snapshot view (NO title edit!) -> /notices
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
const outDir = path.join(studioRoot, 'clips_v7_patch');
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
      #__ct_demo_cursor svg { width: 28px; height: 28px; transform-origin: 4px 3px; transition: transform 0.11s cubic-bezier(0.22, 1, 0.36, 1); }
      #__ct_demo_cursor.is-down svg { transform: scale(0.80); }
      .__ct_ripple {
        position: fixed; width: 18px; height: 18px; margin-left: -9px; margin-top: -9px; border-radius: 50%;
        border: 3px solid #0F766E; background: rgba(15, 118, 110, 0.22); pointer-events: none; z-index: 2147483646;
        animation: __ct_ripple_anim 0.56s cubic-bezier(0.16, 1, 0.3, 1) forwards;
      }
      .__ct_ripple::after { content: ""; position: absolute; inset: -5px; border-radius: 50%; border: 2px solid rgba(15, 76, 129, 0.55); }
      @keyframes __ct_ripple_anim { 0% { transform: scale(0.5); opacity: 1; } 100% { transform: scale(3.7); opacity: 0; } }
      .__ct_focus_glow { outline: 2.5px solid rgba(15, 118, 110, 0.68) !important; box-shadow: 0 0 0 5px rgba(15, 118, 110, 0.14) !important; }
      * { cursor: none !important; }
    `;
    (document.head || document.documentElement).appendChild(style);
    const cur = document.createElement('div');
    cur.id = '__ct_demo_cursor';
    cur.innerHTML = `<svg viewBox="0 0 28 28" fill="none" xmlns="http://www.w3.org/2000/svg"><path d="M5 3.2L22.6 13.4C23.5 13.9 23.3 15.2 22.3 15.4L14.5 17.2L10.7 24.3C10.2 25.2 8.9 25 8.6 24L4.2 4.6C4 3.6 4.1 2.7 5 3.2Z" fill="#FFFFFF" stroke="#0F172A" stroke-width="2.2" stroke-linejoin="round"/><circle cx="13.5" cy="14" r="2.2" fill="#0F766E" opacity="0.92"/></svg>`;
    (document.body || document.documentElement).appendChild(cur);
  };
  window.__ctCursorPos = window.__ctCursorPos || { x: 720, y: 405 };
  window.__ctSetCursor = (x, y) => { ensureOverlay(); window.__ctCursorPos = { x, y }; const el = document.getElementById('__ct_demo_cursor'); if (el) el.style.transform = `translate3d(${x - 4}px, ${y - 3}px, 0)`; };
  window.__ctPulseClick = (x, y) => { ensureOverlay(); const cur = document.getElementById('__ct_demo_cursor'); if (cur) { cur.classList.add('is-down'); setTimeout(() => cur.classList.remove('is-down'), 150); } const r = document.createElement('div'); r.className = '__ct_ripple'; r.style.left = `${x}px`; r.style.top = `${y}px`; document.body.appendChild(r); setTimeout(() => r.remove(), 600); };
  window.__ctSetGlow = (active) => { document.querySelectorAll('.__ct_focus_glow').forEach((e) => e.classList.remove('__ct_focus_glow')); if (active && document.activeElement && document.activeElement !== document.body) document.activeElement.classList.add('__ct_focus_glow'); };
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', () => { ensureOverlay(); window.__ctSetCursor(window.__ctCursorPos.x, window.__ctCursorPos.y); });
  else { ensureOverlay(); window.__ctSetCursor(window.__ctCursorPos.x, window.__ctCursorPos.y); }
};

const cursorState = new WeakMap();
async function glideTo(page, tx, ty, durationMs = 520) {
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
async function moveToLocator(page, loc, durationMs = 520) {
  await loc.scrollIntoViewIfNeeded().catch(() => {});
  await sleep(160);
  const box = await loc.boundingBox();
  if (!box) return null;
  const tx = box.x + Math.min(Math.max(box.width * 0.5, 14), box.width - 14);
  const ty = box.y + Math.min(Math.max(box.height * 0.5, 10), box.height - 10);
  await glideTo(page, tx, ty, durationMs);
  return { x: tx, y: ty, box };
}
async function fxClick(page, loc, durationMs = 500, afterWait = 350) {
  const pos = await moveToLocator(page, loc, durationMs);
  if (!pos) return false;
  await sleep(120);
  await page.evaluate(([cx, cy]) => window.__ctPulseClick?.(cx, cy), [pos.x, pos.y]);
  await loc.click();
  await sleep(afterWait);
  return true;
}
async function fxType(page, loc, text, minMs = 38, maxMs = 66) {
  await fxClick(page, loc, 480, 180);
  await page.evaluate(() => window.__ctSetGlow?.(true));
  await page.keyboard.press('Control+A');
  await page.keyboard.press('Backspace');
  await sleep(120);
  for (const ch of [...text]) {
    await page.keyboard.insertText(ch);
    await sleep(minMs + Math.random() * (maxMs - minMs));
  }
  await sleep(220);
  await page.evaluate(() => window.__ctSetGlow?.(false));
}
async function smoothScrollTo(page, y, durationMs = 850) {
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
function getDur(p) {
  return parseFloat(execFileSync(ffprobe, ['-v', 'error', '-show_entries', 'format=duration', '-of', 'default=nw=1:nk=1', p], { encoding: 'utf8' }).trim());
}
function transcode(webm, outName) {
  const outMp4 = path.join(outDir, outName);
  execFileSync(ffmpeg, ['-y', '-i', webm, '-vf', 'scale=1920:1080:flags=lanczos', '-c:v', 'libx264', '-preset', 'medium', '-crf', '17', '-pix_fmt', 'yuv420p', '-r', '30', '-movflags', '+faststart', '-an', outMp4], { stdio: 'pipe' });
  const d = getDur(outMp4);
  console.log(`Saved ${outName}: ${d.toFixed(2)}s`);
  return d;
}

const browser = await chromium.launch({ executablePath: CHROME_EXE, headless: true, args: ['--disable-gpu-sandbox', '--lang=ko-KR'] });
const authCtx = await browser.newContext({ viewport: VIEWPORT, locale: 'ko-KR' });
const ap = await authCtx.newPage();
await ap.goto(`${BASE_URL}/login`, { waitUntil: 'networkidle' });
await ap.locator('input[type="email"]').fill(DEMO_EMAIL);
await ap.locator('input[type="password"]').fill(DEMO_PW);
await ap.locator('button[type="submit"]').click();
await ap.waitForURL((u) => !u.pathname.startsWith('/login'), { timeout: 10000 }).catch(() => {});
await sleep(600);
const entries = await ap.evaluate(() => Array.from({ length: sessionStorage.length }, (_, i) => [sessionStorage.key(i), sessionStorage.getItem(sessionStorage.key(i))]));
await authCtx.close();

async function openRec() {
  const ctx = await browser.newContext({ viewport: VIEWPORT, locale: 'ko-KR', recordVideo: { dir: tmpDir, size: VIEWPORT } });
  await ctx.addInitScript(({ origin, entries }) => { if (window.location.origin === origin) for (const [k, v] of entries) if (sessionStorage.getItem(k) == null) sessionStorage.setItem(k, v); }, { origin: BASE_URL, entries });
  await ctx.addInitScript(CURSOR_INIT_SCRIPT);
  const page = await ctx.newPage();
  return { ctx, page, video: page.video() };
}

const marks = {};

// 1) UI_S1_hybrid.mp4 — Home -> QuickSetup Turn 1 (7/10) -> Turn 2 typed (9/10) -> Turn 3 click 의료용 파우치 (10/10)
{
  const { ctx, page, video } = await openRec();
  const T0 = Date.now();
  const m = (k) => { marks[k] = Number(((Date.now() - T0) / 1000).toFixed(3)); console.log(`[MARK] ${k} = ${marks[k]}s`); };
  await page.goto(`${BASE_URL}/`, { waitUntil: 'networkidle' });
  await glideTo(page, 680, 340, 380);
  await sleep(600);
  m('s1_start');
  await fxClick(page, page.getByRole('link', { name: '여행 안전 체크' }).first(), 600, 800);
  await page.waitForURL(/\/explore/);
  await sleep(700);
  // Turn 1: typed sentence -> 7/10
  await fxType(page, page.locator('textarea').first(), '오사카 우메다에서 오전 11시에 출발해 도톤보리를 거쳐 간사이 공항으로 가요. 마운자로 6펜이에요.', 34, 56);
  await sleep(400);
  await fxClick(page, page.getByRole('button', { name: '한 번에 설정' }).first(), 500, 400);
  await page.getByText(/7 \/ 10 확인/).waitFor({ state: 'visible', timeout: 25000 }).catch(() => {});
  await sleep(2600);
  await glideTo(page, 480, 430, 560);
  await glideTo(page, 840, 430, 560);
  await sleep(1000);
  // Turn 2: ADDITIONAL NATURAL CHAT (typed!) -> 9/10
  m('s1_turn2_type');
  await fxType(page, page.locator('textarea').last(), '직접 챙겨갈 거고 아직 미개봉이에요.', 42, 68);
  await sleep(400);
  await fxClick(page, page.getByRole('button', { name: '보내기' }).first(), 500, 400);
  await page.getByText(/9 \/ 10 확인/).waitFor({ state: 'visible', timeout: 20000 }).catch(() => {});
  await sleep(2600);
  await glideTo(page, 560, 440, 540);
  await sleep(900);
  // Turn 3: REMAINING BUTTON CLICK (의료용 파우치) -> 10/10!
  m('s1_turn3_click');
  await fxClick(page, page.getByRole('button', { name: /의료용 파우치/ }).first(), 560, 500);
  await page.getByText(/10 \/ 10 확인/).waitFor({ state: 'visible', timeout: 18000 }).catch(() => {});
  await sleep(2800);
  m('s1_hand_off');
  await fxClick(page, page.getByRole('button', { name: /확인한 조건 저장하고 직접 설정/ }).first(), 600, 1100);
  await sleep(1000);
  m('s1_end');
  await page.close(); await ctx.close();
  marks.s1_dur = transcode(await video.path(), 'UI_S1_hybrid.mp4');
}

// 2) UI_S5_clean.mp4 — /my-trips saved snapshot (NO title edit!) -> /notices
{
  const { ctx, page, video } = await openRec();
  await page.goto(`${BASE_URL}/my-trips`, { waitUntil: 'networkidle' });
  await sleep(1500);
  const firstCard = page.getByRole('button', { name: /오사카 콜드트립 일정/ }).first();
  if ((await firstCard.count()) > 0) await moveToLocator(page, firstCard, 560);
  await sleep(1800);
  await smoothScrollTo(page, 380, 900);
  await glideTo(page, 720, 440, 620);
  await sleep(2400);
  await smoothScrollTo(page, 0, 750);
  await sleep(800);
  await fxClick(page, page.getByRole('link', { name: '공지사항' }).first(), 600, 1000);
  await page.waitForURL(/\/notices/, { timeout: 10000 }).catch(() => {});
  await sleep(2400);
  await smoothScrollTo(page, 300, 900);
  await sleep(2400);
  await page.close(); await ctx.close();
  marks.s5_dur = transcode(await video.path(), 'UI_S5_clean.mp4');
}

await browser.close();
fs.writeFileSync(path.join(outDir, 'markers.json'), JSON.stringify(marks, null, 2));
console.log('=== V7 PATCH CLIPS DONE ===');
console.log(JSON.stringify(marks, null, 2));
