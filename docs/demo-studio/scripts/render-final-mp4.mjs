// Renders the exact 287.14s ColdTrip final promotional demo video (1920x1080 @ 30fps, H.264+AAC)
// matching the coldtrip-promo-v7 / coldtrip-promo-final CapCut timeline!
// Automatically uses Seedance AI MP4 clips if placed in .demo-studio/clips_seedance/,
// otherwise falls back smoothly to 3x-supersampled Ken Burns of KF_01~04.jpg.
// Usage: node render-final-mp4.mjs [outPath]
import { execFileSync } from 'node:child_process';
import { createRequire } from 'node:module';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const require = createRequire(import.meta.url);
const ffmpeg = require('ffmpeg-static');
const ffprobe = require('ffprobe-static').path;

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const studio = path.resolve(__dirname, '..');
const workDir = path.join(studio, 'exports', '_v7_build');
fs.mkdirSync(workDir, { recursive: true });

const OUT_MP4 = process.argv[2] || path.join(studio, 'exports', 'coldtrip-demo-final.mp4');
const SEED_DIR = path.join(studio, 'clips_seedance');
const KF_DIR = path.join(studio, 'assets', 'keyframes');
const XRAY_DIR = path.join(studio, 'assets', 'xray');
const OVL_DIR = path.join(studio, 'assets', 'subs_v6');
const NAR_DIR = process.env.COLDTRIP_NAR_DIR || path.join(studio, 'narration', 'clips_v5');
const BGM_MP3 = path.join(studio, 'assets', 'audio', 'coldtrip_bgm_v5_287s.mp3');
const UI_S1 = path.join(studio, 'clips_v7_patch', 'UI_S1_hybrid.mp4');
const UI_MASTER = path.join(studio, 'clips_v6', 'UI_MASTER_v5.mp4');
const UI_S5 = path.join(studio, 'clips_v7_patch', 'UI_S5_clean.mp4');

const TOTAL_DUR = 287.14;
const FPS = 30;
const W = 1920, H = 1080;

function seedClipOrKf(seedName, kfName, dir) {
  const sp = path.join(SEED_DIR, seedName);
  if (fs.existsSync(sp) && fs.statSync(sp).size > 100000) {
    return { type: 'video', src: sp, isSeedance: true, dir };
  }
  return { type: 'kf', src: path.join(KF_DIR, kfName), isSeedance: false, dir };
}

// Exact 20 visual segments matching coldtrip-promo-v7 (0.00 -> 287.14s)
const VISUALS = [
  { id: '01_kf_hotel',     t0: 0.00,   t1: 9.50,   ...seedClipOrKf('SHOT_01_hotel.mp4',   'KF_01_hotel.jpg',   'in') },
  { id: '02_xray_dilemma', t0: 9.50,   t1: 26.00,  type: 'img', src: path.join(XRAY_DIR, 'XRAY_01_dilemma.png') },
  { id: '03_ui_s1_t1',     t0: 26.00,  t1: 51.60,  type: 'trim', src: UI_S1, s0: 2.01,  s1: 18.62 },
  { id: '04_ui_s1_t23',    t0: 51.60,  t1: 73.61,  type: 'trim', src: UI_S1, s0: 18.62, s1: 34.10 },
  { id: '05_ui_s1_end',    t0: 73.61,  t1: 79.46,  type: 'trim', src: UI_S1, s0: 34.10, s1: 37.53 },
  { id: '06_xray_prompt',  t0: 79.46,  t1: 93.40,  type: 'img', src: path.join(XRAY_DIR, 'XRAY_02_prompt.png') },
  { id: '07_kf_osaka',     t0: 93.40,  t1: 100.80, ...seedClipOrKf('SHOT_02_osaka.mp4',   'KF_02_osaka.jpg',   'in') },
  { id: '08_ui_route_a',   t0: 100.80, t1: 118.80, type: 'trim', src: UI_MASTER, s0: 62.52, s1: 80.52 },
  { id: '09_ui_route_b',   t0: 118.80, t1: 141.64, type: 'trim', src: UI_MASTER, s0: 80.52, s1: 98.94 },
  { id: '10_ui_rep_a',     t0: 141.64, t1: 159.96, type: 'trim', src: UI_MASTER, s0: 98.94, s1: 116.20 },
  { id: '11_ui_rep_b',     t0: 159.96, t1: 181.86, type: 'trim', src: UI_MASTER, s0: 116.20, s1: 133.49 },
  { id: '12_ui_qa_a',      t0: 181.86, t1: 197.86, type: 'trim', src: UI_MASTER, s0: 133.49, s1: 149.49 },
  { id: '13_ui_qa_b',      t0: 197.86, t1: 205.82, type: 'trim', src: UI_MASTER, s0: 149.49, s1: 158.37 },
  { id: '14_xray_guard',   t0: 205.82, t1: 213.00, type: 'img', src: path.join(XRAY_DIR, 'XRAY_05_guardrail.png') },
  { id: '15_kf_airport',   t0: 213.00, t1: 221.00, ...seedClipOrKf('SHOT_03_airport.mp4', 'KF_03_airport.jpg', 'in') },
  { id: '16_ui_save',      t0: 221.00, t1: 226.54, type: 'trim', src: UI_MASTER, s0: 158.37, s1: 163.90 },
  { id: '17_ui_s5_clean',  t0: 226.54, t1: 246.58, type: 'trim', src: UI_S5, s0: 0.00, s1: 19.93 },
  { id: '18_ui_reviews',   t0: 246.58, t1: 272.14, type: 'trim', src: UI_MASTER, s0: 184.48, s1: 210.04 },
  { id: '19_kf_ending',    t0: 272.14, t1: 279.14, ...seedClipOrKf('SHOT_04_ending.mp4',  'KF_04_ending.jpg',  'out') },
  { id: '20_xray_ending',  t0: 279.14, t1: TOTAL_DUR, type: 'img', src: path.join(XRAY_DIR, 'XRAY_06_ending.png') },
];

// Overlays placed cleanly over timeline
const OVERLAYS = [
  ['V6_01a_hotel.png',      0.20,   9.30],
  ['V6_01b_dilemma.png',    9.70,   25.80],
  ['V6_02_multiturn_a.png', 26.20,  51.40],
  ['V6_03_multiturn_b.png', 51.80,  73.40],
  ['V6_04_multiturn_c.png', 73.80,  93.20],
  ['V6_05_osaka.png',       93.60,  100.60],
  ['V6_06_route_a.png',     101.00, 118.60],
  ['V6_07_route_b.png',     119.00, 141.40],
  ['V6_08_report_a.png',    141.84, 159.75],
  ['V6_09_report_b.png',    160.16, 181.65],
  ['V6_10_rag_qa_a.png',    182.06, 197.66],
  ['V6_11_rag_qa_b.png',    198.06, 212.80],
  ['V6_12_airport.png',     213.20, 220.80],
  ['V6_13a_snapshot.png',   221.20, 239.20],
  ['V6_13b_notices.png',    239.25, 246.37],
  ['V6_14_reviews.png',     246.78, 271.94],
  ['V6_15_ending_kf.png',   272.34, 278.94],
];

const NARRATIONS = [
  ['01_01_hotel.mp3',            0.20],
  ['02_02_multiturn_a.mp3',      26.20],
  ['03_03_multiturn_b.mp3',      51.80],
  ['04_04_multiturn_c.mp3',      73.80],
  ['05_05_osaka.mp3',            93.60],
  ['06_06_route_flow_a.mp3',     101.00],
  ['07_07_route_flow_b.mp3',     119.00],
  ['08_08_report_a.mp3',         141.84],
  ['09_09_report_b.mp3',         160.16],
  ['10_10_rag_qa_a.mp3',         182.06],
  ['11_11_rag_qa_b.mp3',         198.06],
  ['12_12_airport.mp3',          213.20],
  ['13_13_snapshot_notices.mp3', 221.20],
  ['14_14_reviews.mp3',          246.78],
  ['15_15_ending.mp3',           272.40],
];

function probeDur(p) {
  return parseFloat(execFileSync(ffprobe, ['-v', 'error', '-show_entries', 'format=duration', '-of', 'default=nw=1:nk=1', p], { encoding: 'utf8' }).trim());
}

console.log('Step 1/4: Rendering 20 normalized 1080p@30fps segments...');
const segFiles = [];
for (const v of VISUALS) {
  const dur = Number((v.t1 - v.t0).toFixed(3));
  const out = path.join(workDir, `${v.id}.mp4`);
  const fadeOutSt = Math.max(0, dur - 0.30).toFixed(3);
  if (v.type === 'img') {
    execFileSync(ffmpeg, [
      '-y', '-loop', '1', '-t', String(dur), '-i', v.src,
      '-vf', `scale=${W}:${H}:flags=lanczos,format=yuv420p,fade=t=in:st=0:d=0.30,fade=t=out:st=${fadeOutSt}:d=0.30`,
      '-r', String(FPS), '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '22', '-an', out,
    ], { stdio: 'pipe' });
  } else if (v.type === 'kf') {
    // 2x supersampled smooth Ken Burns zoom (no jitter!)
    const frames = Math.round(dur * FPS);
    const zExpr = v.dir === 'out'
      ? `1.07-0.07*on/${frames}`
      : `1.0+0.07*on/${frames}`;
    execFileSync(ffmpeg, [
      '-y', '-loop', '1', '-t', String(dur), '-i', v.src,
      '-vf', `scale=3840:2160:flags=lanczos,zoompan=z='${zExpr}':x='iw/2-(iw/zoom/2)':y='ih/2-(ih/zoom/2)':d=${frames}:s=${W}x${H}:fps=${FPS},format=yuv420p,fade=t=in:st=0:d=0.30,fade=t=out:st=${fadeOutSt}:d=0.30`,
      '-t', String(dur), '-r', String(FPS), '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '22', '-an', out,
    ], { stdio: 'pipe' });
  } else if (v.type === 'video') {
    // Seedance AI video clip — stretch/trim cleanly to exact slot duration
    const srcDur = probeDur(v.src);
    const factor = dur / srcDur;
    execFileSync(ffmpeg, [
      '-y', '-i', v.src,
      '-vf', `setpts=${factor.toFixed(5)}*PTS,scale=${W}:${H}:flags=lanczos:force_original_aspect_ratio=increase,crop=${W}:${H},fps=${FPS},format=yuv420p,fade=t=in:st=0:d=0.30,fade=t=out:st=${fadeOutSt}:d=0.30`,
      '-t', String(dur), '-r', String(FPS), '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '21', '-an', out,
    ], { stdio: 'pipe' });
    console.log(`  [SEEDANCE] ${v.id}: ${path.basename(v.src)} (${srcDur.toFixed(2)}s -> ${dur.toFixed(2)}s)`);
  } else if (v.type === 'trim') {
    const srcSpan = v.s1 - v.s0;
    const factor = dur / srcSpan;
    execFileSync(ffmpeg, [
      '-y', '-ss', String(v.s0), '-t', String(srcSpan), '-i', v.src,
      '-vf', `setpts=${factor.toFixed(5)}*PTS,scale=${W}:${H}:flags=lanczos,fps=${FPS},format=yuv420p,fade=t=in:st=0:d=0.22,fade=t=out:st=${fadeOutSt}:d=0.22`,
      '-t', String(dur), '-r', String(FPS), '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '22', '-an', out,
    ], { stdio: 'pipe' });
  }
  segFiles.push(out);
}

console.log('Step 2/4: Concatenating base video track...');
const listPath = path.join(workDir, 'concat.txt');
fs.writeFileSync(listPath, segFiles.map((f) => `file '${f.replace(/\\/g, '/')}'`).join('\n'));
const baseMp4 = path.join(workDir, 'base_concat.mp4');
execFileSync(ffmpeg, ['-y', '-f', 'concat', '-safe', '0', '-i', listPath, '-c', 'copy', baseMp4], { stdio: 'pipe' });

console.log('Step 3/4: Mixing narration + ambient BGM audio track...');
const mixArgs = ['-y'];
for (const [fn] of NARRATIONS) mixArgs.push('-i', path.join(NAR_DIR, fn));
mixArgs.push('-i', BGM_MP3);
const filterParts = [];
NARRATIONS.forEach(([, at], i) => {
  const ms = Math.round(at * 1000);
  filterParts.push(`[${i}:a]adelay=${ms}|${ms},aresample=48000,volume=1.0[a${i}]`);
});
const bgmIdx = NARRATIONS.length;
filterParts.push(`[${bgmIdx}:a]aresample=48000,volume=0.11,atrim=0:${TOTAL_DUR},afade=t=out:st=${TOTAL_DUR - 4.5}:d=4.5[abgm]`);
const inputsStr = NARRATIONS.map((_, i) => `[a${i}]`).join('') + '[abgm]';
filterParts.push(`${inputsStr}amix=inputs=${NARRATIONS.length + 1}:normalize=0:duration=longest,alimiter=limit=0.95[aout]`);
const audioM4a = path.join(workDir, 'mixed_audio.m4a');
execFileSync(ffmpeg, [...mixArgs, '-filter_complex', filterParts.join(';'), '-map', '[aout]', '-t', String(TOTAL_DUR), '-c:a', 'aac', '-b:a', '128k', audioM4a], { stdio: 'pipe' });

console.log('Step 4/4: Compositing 17 frosted-light overlays + final H.264/AAC encode...');
const ovlArgs = ['-y', '-i', baseMp4];
for (const [fn] of OVERLAYS) ovlArgs.push('-i', path.join(OVL_DIR, fn));
ovlArgs.push('-i', audioM4a);
const vf = [];
let prev = '0:v';
OVERLAYS.forEach(([, t0, t1], i) => {
  const outLab = `v${i + 1}`;
  vf.push(`[${prev}][${i + 1}:v]overlay=0:0:enable='between(t,${t0},${t1})'[${outLab}]`);
  prev = outLab;
});
const aIdx = OVERLAYS.length + 1;
execFileSync(ffmpeg, [
  ...ovlArgs,
  '-filter_complex', vf.join(';'),
  '-map', `[${prev}]`, '-map', `${aIdx}:a`,
  '-c:v', 'libx264', '-preset', 'medium', '-crf', '24',
  '-maxrate', '2200k', '-bufsize', '4400k',
  '-pix_fmt', 'yuv420p', '-r', String(FPS), '-movflags', '+faststart',
  '-c:a', 'copy', '-t', String(TOTAL_DUR),
  OUT_MP4,
], { stdio: 'pipe' });

const szMb = (fs.statSync(OUT_MP4).size / 1024 / 1024).toFixed(2);
const outDur = probeDur(OUT_MP4);
const seedUsed = VISUALS.filter((v) => v.isSeedance).length;
console.log(`=== FINAL MP4 READY: ${OUT_MP4} | ${outDur.toFixed(2)}s | ${szMb} MB | Seedance clips used: ${seedUsed}/4 ===`);
