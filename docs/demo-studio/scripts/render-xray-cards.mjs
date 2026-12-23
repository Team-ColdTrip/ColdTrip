import { chromium } from 'playwright-core';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const studioRoot = path.resolve(__dirname, '..');
const outDir = path.join(studioRoot, 'assets', 'xray');
fs.mkdirSync(outDir, { recursive: true });

const CHROME_EXE = 'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe';
const fontB64 = fs.readFileSync('C:\\SSAFY\\workspace\\1stprj\\ColdTrip\\.run-medandro-pr109\\frontend\\public\\fonts\\PretendardVariable.woff2').toString('base64');
const logoB64 = fs.readFileSync('C:\\SSAFY\\workspace\\1stprj\\ColdTrip\\.run-medandro-pr109\\docs\\presentation\\assets\\coldtrip-mark.png').toString('base64');
const fontPath = `data:font/woff2;base64,${fontB64}`;
const logoPath = `data:image/png;base64,${logoB64}`;

// ColdTrip Clinical Light Design System (1920x1080 native, zero footer)
// Harmonized with docs/presentation/index.html (:root palette)
const baseCss = `
  @font-face {
    font-family: "Pretendard Variable";
    font-weight: 100 900;
    src: url("${fontPath}") format("woff2-variations");
  }
  :root {
    --cobalt: #0F4C81;
    --cobalt-soft: #EFF6FF;
    --cobalt-line: #BFDBFE;
    --teal: #0F766E;
    --teal-soft: #F0FDFA;
    --teal-line: #99F6E4;
    --amber: #B45309;
    --amber-soft: #FFFBEB;
    --amber-line: #FCD34D;
    --danger: #B91C1C;
    --danger-soft: #FEF2F2;
    --danger-line: #FECACA;
    --ink: #0F172A;
    --ink-2: #334155;
    --ink-muted: #64748B;
    --border: #E2E8F0;
    --surface: #FFFFFF;
  }
  * { box-sizing: border-box; margin: 0; padding: 0; }
  body {
    width: 1920px; height: 1080px; overflow: hidden;
    font-family: "Pretendard Variable", "Malgun Gothic", sans-serif;
    background:
      radial-gradient(ellipse 900px 620px at 88% 8%, rgba(15, 118, 110, 0.09) 0%, transparent 65%),
      radial-gradient(ellipse 860px 600px at 10% 88%, rgba(15, 76, 129, 0.08) 0%, transparent 65%),
      linear-gradient(155deg, #FFFFFF 0%, #F7FAFD 48%, #F1F6FA 100%);
    color: var(--ink);
    word-break: keep-all;
    font-variant-numeric: tabular-nums;
    position: relative;
    -webkit-font-smoothing: antialiased;
  }
  /* Subtle architectural dot grid for tactile depth */
  body::before {
    content: "";
    position: absolute; inset: 0;
    background-image: radial-gradient(rgba(15, 76, 129, 0.055) 1.25px, transparent 1.25px);
    background-size: 32px 32px;
    mask-image: linear-gradient(180deg, rgba(0,0,0,0.45) 0%, rgba(0,0,0,0.12) 100%);
    pointer-events: none;
  }
  .frame {
    width: 1920px; height: 1080px;
    /* Reserve generous bottom safe area so glass subtitles never overlap content */
    padding: 72px 104px 168px;
    display: flex; flex-direction: column;
    position: relative;
    z-index: 1;
  }
  .top {
    display: flex; justify-content: space-between; align-items: center;
    margin-bottom: 30px;
  }
  .eyebrow {
    font-size: 18px; font-weight: 700; letter-spacing: 0.11em;
    color: var(--teal); text-transform: uppercase;
    display: inline-flex; align-items: center; gap: 12px;
    background: var(--teal-soft);
    border: 1px solid var(--teal-line);
    padding: 8px 18px 8px 14px;
    border-radius: 999px;
  }
  .dot {
    width: 10px; height: 10px; border-radius: 50%;
    background: var(--teal);
    box-shadow: 0 0 0 4px rgba(15, 118, 110, 0.15);
  }
  .brand {
    display: flex; align-items: center; gap: 12px;
    font-size: 21px; font-weight: 800; color: var(--ink-2);
    letter-spacing: -0.02em;
  }
  .brand img {
    width: 38px; height: 38px; border-radius: 10px;
    background: #FFFFFF; padding: 3px;
    border: 1px solid var(--border);
    box-shadow: 0 4px 12px rgba(15, 76, 129, 0.08);
  }
  h1 {
    font-size: 56px; font-weight: 800; line-height: 1.18;
    letter-spacing: -0.03em; color: var(--ink);
  }
  h1 em {
    font-style: normal;
    color: var(--cobalt);
  }
  .sub {
    font-size: 25px; color: var(--ink-muted);
    margin-top: 14px; font-weight: 500; letter-spacing: -0.01em;
  }
  .body {
    flex: 1; display: flex; align-items: stretch;
    margin-top: 44px;
  }
  .pill {
    display: inline-flex; align-items: center; gap: 6px;
    padding: 7px 16px; border-radius: 999px;
    font-size: 16px; font-weight: 700; letter-spacing: 0.01em;
    align-self: flex-start;
  }
  .pill-teal   { background: var(--teal-soft);   color: var(--teal);   border: 1px solid var(--teal-line); }
  .pill-cobalt { background: var(--cobalt-soft); color: var(--cobalt); border: 1px solid var(--cobalt-line); }
  .pill-amber  { background: var(--amber-soft);  color: var(--amber);  border: 1px solid var(--amber-line); }
  .pill-red    { background: var(--danger-soft); color: var(--danger); border: 1px solid var(--danger-line); }

  .card {
    background: rgba(255, 255, 255, 0.94);
    border: 1px solid var(--border);
    border-radius: 28px;
    padding: 44px 42px;
    box-shadow:
      0 20px 48px rgba(15, 23, 42, 0.055),
      0 2px 8px rgba(15, 23, 42, 0.03);
    position: relative;
    overflow: hidden;
  }
  .card-accent-top {
    position: absolute; top: 0; left: 0; right: 0; height: 6px;
  }
  .code-chip {
    font-family: "JetBrains Mono", "Consolas", monospace;
    font-size: 0.9em;
    background: var(--cobalt-soft);
    color: var(--cobalt);
    padding: 2px 9px;
    border-radius: 7px;
    border: 1px solid var(--cobalt-line);
    font-weight: 600;
  }
`;

const cards = [
  {
    name: 'XRAY_01_dilemma.png',
    html: `<div class="frame">
      <div class="top">
        <div class="eyebrow"><span class="dot"></span>COLDCHAIN DILEMMA · 마운자로 6펜 · 2~8℃ 엄격 냉장</div>
        <div class="brand"><img src="${logoPath}"/>ColdTrip</div>
      </div>
      <h1>오사카 귀국일, 마운자로 6펜의 <em>3가지 위험</em></h1>
      <p class="sub">일찍 찾아도, 아이스팩을 잘못 써도, 늦게 찾아도 안전하지 않습니다.</p>
      <div class="body" style="gap:34px;">
        <div class="card" style="flex:1;display:flex;flex-direction:column;justify-content:center;gap:20px;">
          <div class="card-accent-top" style="background:linear-gradient(90deg,#F59E0B,#FBBF24);"></div>
          <span class="pill pill-amber">HEAT EXPOSURE</span>
          <div style="font-size:88px;font-weight:800;color:#B45309;letter-spacing:-0.03em;line-height:1;">8℃ ↑</div>
          <div style="font-size:32px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">일찍 수령 시 열 노출</div>
          <div style="font-size:22px;color:#475569;line-height:1.58;">귀국 전 야외 이동이 길어지면<br/>보냉 한계를 넘어 8℃를 초과합니다.</div>
        </div>
        <div class="card" style="flex:1;display:flex;flex-direction:column;justify-content:center;gap:20px;">
          <div class="card-accent-top" style="background:linear-gradient(90deg,#DC2626,#F87171);"></div>
          <span class="pill pill-red">FREEZING RISK</span>
          <div style="font-size:88px;font-weight:800;color:#B91C1C;letter-spacing:-0.03em;line-height:1;">0℃ ↓</div>
          <div style="font-size:32px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">아이스팩 접촉 동결</div>
          <div style="font-size:22px;color:#475569;line-height:1.58;">냉동 직후 아이스팩에 닿으면<br/>약이 얼어 해동해도 사용할 수 없습니다.</div>
        </div>
        <div class="card" style="flex:1;display:flex;flex-direction:column;justify-content:center;gap:20px;">
          <div class="card-accent-top" style="background:linear-gradient(90deg,#0F4C81,#3B82F6);"></div>
          <span class="pill pill-cobalt">AIRPORT DEADLINE</span>
          <div style="font-size:88px;font-weight:800;color:#0F4C81;letter-spacing:-0.03em;line-height:1;">-120분</div>
          <div style="font-size:32px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">공항 수속 마감 충돌</div>
          <div style="font-size:22px;color:#475569;line-height:1.58;">늦게 찾으러 회귀하면<br/>출발 2시간 전 수속 마감을 놓칩니다.</div>
        </div>
      </div>
    </div>`,
  },
  {
    name: 'XRAY_02_prompt.png',
    html: `<div class="frame">
      <div class="top">
        <div class="eyebrow"><span class="dot"></span>AI PROMPT ENGINEERING · QuickSetup</div>
        <div class="brand"><img src="${logoPath}"/>ColdTrip</div>
      </div>
      <h1><em>4단계 해석 규칙</em>으로 오추출을 해결했습니다</h1>
      <p class="sub">자연어 한 문장에서 도시·경로·시각을 분리하고, 모호한 조건만 자연스럽게 재질문합니다.</p>
      <div class="body" style="gap:30px;align-items:stretch;">
        <div class="card" style="flex:1;border-color:#FECACA;background:rgba(254,242,242,0.52);display:flex;flex-direction:column;justify-content:center;gap:24px;">
          <div class="card-accent-top" style="background:#DC2626;"></div>
          <span class="pill pill-red">BEFORE · 일반 명사 오인</span>
          <div style="background:#FFFFFF;border:1px solid #FECACA;border-radius:18px;padding:24px 26px;font-size:24px;color:#334155;font-weight:600;line-height:1.45;">“오사카에서 집에서 숙소까지<br/>오전 11시 도착 예정이야”</div>
          <div style="display:flex;flex-direction:column;gap:14px;font-size:22px;color:#991B1B;line-height:1.45;">
            <div>✕ 출발지: <strong>집</strong> (일반 명사를 검색어로 오추출)</div>
            <div>✕ 도착지: <strong>숙소</strong> (좌표 특정 불가)</div>
            <div>✕ 출발 시각: <strong>11:00</strong> (도착 시각을 출발로 오인)</div>
          </div>
        </div>
        <div style="display:flex;flex-direction:column;justify-content:center;align-items:center;gap:18px;width:270px;flex-shrink:0;">
          <div style="font-size:66px;font-weight:800;color:#0F766E;letter-spacing:-0.03em;line-height:1;">4단계</div>
          <div style="font-size:20px;font-weight:700;color:#334155;text-align:center;line-height:1.4;">4단계 해석 규칙<br/>오추출 차단</div>
          <div style="width:100%;font-size:18px;font-weight:600;color:#0F4C81;background:#FFFFFF;border:1.5px solid #BFDBFE;border-radius:18px;padding:18px 20px;text-align:left;line-height:1.75;box-shadow:0 10px 24px rgba(15,76,129,0.08);">
            ① 시간 역할 분리<br/>
            ② 이동 동사 추출<br/>
            ③ 고유 장소명 검증<br/>
            ④ 미확정 시 재질문
          </div>
        </div>
        <div class="card" style="flex:1;border-color:#99F6E4;background:rgba(240,253,250,0.68);display:flex;flex-direction:column;justify-content:center;gap:24px;">
          <div class="card-accent-top" style="background:linear-gradient(90deg,#0F766E,#14B8A6);"></div>
          <span class="pill pill-teal">AFTER · 멀티턴 재질문 완료</span>
          <div style="background:#FFFFFF;border:1px solid #99F6E4;border-radius:18px;padding:24px 26px;font-size:24px;color:#0F172A;font-weight:600;line-height:1.45;">“오사카에서 집에서 숙소까지<br/>오전 11시 도착 예정이야”</div>
          <div style="display:flex;flex-direction:column;gap:14px;font-size:22px;color:#115E59;line-height:1.45;">
            <div>✓ 일반 명사(‘집·숙소·우리 집’) 차단</div>
            <div>✓ 도착 시각과 출발 시각 역할 분리</div>
            <div>✓ 대화 중 여행지 초기화 방지</div>
          </div>
        </div>
      </div>
    </div>`,
  },
  {
    name: 'XRAY_03_redis.png',
    html: `<div class="frame">
      <div class="top">
        <div class="eyebrow"><span class="dot"></span>EXTERNAL API &amp; REDIS CACHE</div>
        <div class="brand"><img src="${logoPath}"/>ColdTrip</div>
      </div>
      <h1>변동 주기에 맞춰 <em>4단계로 나눠 캐시</em>합니다</h1>
      <p class="sub">외부 API 응답 속도와 안정성을 확보하기 위해 Redis TTL을 데이터 특성별로 분리했습니다.</p>
      <div class="body" style="gap:36px;">
        <div class="card" style="flex:1.25;display:flex;flex-direction:column;justify-content:center;gap:30px;">
          <div class="card-accent-top" style="background:linear-gradient(90deg,#0F4C81,#0F766E);"></div>
          <div style="display:flex;align-items:center;gap:24px;">
            <div style="width:230px;white-space:nowrap;font-size:24px;font-weight:700;color:#0F172A;">경로 (OSRM)</div>
            <div style="flex:1;height:44px;background:#F1F5F9;border-radius:12px;overflow:hidden;"><div style="width:100%;height:100%;background:linear-gradient(90deg,#0F4C81,#2563EB);border-radius:12px;"></div></div>
            <div style="width:96px;font-size:32px;font-weight:800;color:#0F4C81;text-align:right;">24h</div>
          </div>
          <div style="display:flex;align-items:center;gap:24px;">
            <div style="width:230px;white-space:nowrap;font-size:24px;font-weight:700;color:#0F172A;">환율 (JPY/USD)</div>
            <div style="flex:1;height:44px;background:#F1F5F9;border-radius:12px;overflow:hidden;"><div style="width:52%;height:100%;background:linear-gradient(90deg,#0F766E,#14B8A6);border-radius:12px;"></div></div>
            <div style="width:96px;font-size:32px;font-weight:800;color:#0F766E;text-align:right;">3h</div>
          </div>
          <div style="display:flex;align-items:center;gap:24px;">
            <div style="width:230px;white-space:nowrap;font-size:24px;font-weight:700;color:#0F172A;">기온 (Open-Meteo)</div>
            <div style="flex:1;height:44px;background:#F1F5F9;border-radius:12px;overflow:hidden;"><div style="width:30%;height:100%;background:linear-gradient(90deg,#D97706,#F59E0B);border-radius:12px;"></div></div>
            <div style="width:96px;font-size:32px;font-weight:800;color:#B45309;text-align:right;">1h</div>
          </div>
          <div style="display:flex;align-items:center;gap:24px;">
            <div style="width:230px;white-space:nowrap;font-size:24px;font-weight:700;color:#0F172A;">장소 검색</div>
            <div style="flex:1;height:44px;background:#F1F5F9;border-radius:12px;overflow:hidden;"><div style="width:16%;height:100%;background:linear-gradient(90deg,#475569,#94A3B8);border-radius:12px;"></div></div>
            <div style="width:96px;font-size:32px;font-weight:800;color:#475569;text-align:right;">10m</div>
          </div>
          <div style="font-size:20px;color:#64748B;margin-top:4px;padding-top:18px;border-top:1px solid #E2E8F0;">장애 대체값은 Redis에 저장하지 않아 정상 캐시를 보호합니다.</div>
        </div>
        <div class="card" style="flex:0.88;display:flex;flex-direction:column;justify-content:center;gap:28px;background:linear-gradient(170deg,#FFFFFF 0%,#F0FDFA 100%);border-color:#99F6E4;">
          <span class="pill pill-teal">실연동 측정 기록</span>
          <div>
            <div style="font-size:20px;color:#475569;font-weight:600;">도쿄 경로 동일 요청 3회</div>
            <div style="font-size:34px;font-weight:800;margin-top:10px;display:flex;align-items:baseline;gap:12px;flex-wrap:wrap;">
              <span style="color:#B91C1C;">3,067ms</span>
              <span style="color:#94A3B8;font-size:26px;">→</span>
              <span style="color:#B45309;">1,360ms</span>
              <span style="color:#94A3B8;font-size:26px;">→</span>
              <span style="color:#0F766E;font-size:54px;letter-spacing:-0.03em;">27ms</span>
            </div>
            <div style="font-size:18px;color:#64748B;margin-top:8px;">초기 지연 대체 → 공급자 응답 → Redis 캐시 히트</div>
          </div>
          <div style="height:1px;background:#CCFBF1;"></div>
          <div>
            <div style="font-size:20px;color:#475569;font-weight:600;">장소 검색 (‘오사카 난바’ 한국어 복원)</div>
            <div style="font-size:44px;font-weight:800;margin-top:10px;color:#0F172A;letter-spacing:-0.02em;">
              0.67초 <span style="color:#94A3B8;font-size:30px;">→</span> <span style="color:#0F766E;">0.011초</span>
            </div>
            <div style="font-size:18px;color:#64748B;margin-top:8px;">Wikipedia langlink · ‘역’ 접미사 매칭</div>
          </div>
        </div>
      </div>
    </div>`,
  },
  {
    name: 'XRAY_04_newton.png',
    html: `<div class="frame">
      <div class="top">
        <div class="eyebrow"><span class="dot"></span>DETERMINISTIC ENGINE · JAVA</div>
        <div class="brand"><img src="${logoPath}"/>ColdTrip</div>
      </div>
      <h1>정밀한 숫자와 판정은 <em>Java 엔진이 직접 계산</em>합니다</h1>
      <p class="sub">LLM은 숫자를 생성하지 않고, 검증된 4단계 계산 사실(javaFacts)만 받아 설명합니다.</p>
      <div class="body" style="gap:20px;align-items:stretch;">
        <div class="card" style="flex:1;padding:40px 32px;display:flex;flex-direction:column;justify-content:center;gap:20px;">
          <div class="card-accent-top" style="background:#0F4C81;"></div>
          <span class="pill pill-cobalt">STEP 01</span>
          <div style="font-size:32px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">정밀 시간 샘플링</div>
          <div style="font-size:21px;color:#475569;line-height:1.6;">매 정각 · 냉매 종료 · 경유지 · 귀가 시점을 모두 포함해 극값을 보존합니다.</div>
        </div>
        <div style="display:flex;align-items:center;font-size:38px;color:#0F766E;font-weight:800;">→</div>
        <div class="card" style="flex:1;padding:40px 32px;display:flex;flex-direction:column;justify-content:center;gap:20px;">
          <div class="card-accent-top" style="background:#0F766E;"></div>
          <span class="pill pill-teal">STEP 02</span>
          <div style="font-size:32px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">뉴턴 냉각 모델</div>
          <div style="font-size:21px;color:#475569;line-height:1.6;">현지 기온 감쇠와 야외·실내 열부하를 반영해 시간대별 약 온도를 계산합니다.</div>
        </div>
        <div style="display:flex;align-items:center;font-size:38px;color:#0F766E;font-weight:800;">→</div>
        <div class="card" style="flex:1;padding:40px 32px;display:flex;flex-direction:column;justify-content:center;gap:20px;">
          <div class="card-accent-top" style="background:#D97706;"></div>
          <span class="pill pill-amber">STEP 03</span>
          <div style="font-size:32px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">교차 노출 시간</div>
          <div style="font-size:21px;color:#475569;line-height:1.6;">8℃ 초과·0℃ 이하 위험 구간에 진입하고 빠져나오는 시각을 계산합니다.</div>
        </div>
        <div style="display:flex;align-items:center;font-size:38px;color:#0F766E;font-weight:800;">→</div>
        <div class="card" style="flex:1;padding:40px 32px;border-color:#99F6E4;background:linear-gradient(175deg,#FFFFFF 0%,#F0FDFA 100%);display:flex;flex-direction:column;justify-content:center;gap:20px;">
          <div class="card-accent-top" style="background:#B91C1C;"></div>
          <span class="pill pill-red">STEP 04</span>
          <div style="font-size:32px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">4중 판정 확정</div>
          <div style="font-size:21px;color:#475569;line-height:1.6;">보냉 한계 · 동결 위험 · 공항 -120분 · 12펜/$800 규정을 종합 판정합니다.</div>
        </div>
      </div>
    </div>`,
  },
  {
    name: 'XRAY_05_guardrail.png',
    html: `<div class="frame">
      <div class="top">
        <div class="eyebrow"><span class="dot"></span>RAG · GUARDRAIL · RELIABILITY</div>
        <div class="brand"><img src="${logoPath}"/>ColdTrip</div>
      </div>
      <h1>환각과 장애를 <em>3중 안전장치</em>로 막습니다</h1>
      <p class="sub">검증된 공식 근거 저장소, 자동 전환 라우팅, 서버 수치 검증으로 신뢰도를 지킵니다.</p>
      <div class="body" style="gap:34px;">
        <div class="card" style="flex:1;display:flex;flex-direction:column;justify-content:center;gap:24px;">
          <div class="card-accent-top" style="background:#0F4C81;"></div>
          <span class="pill pill-cobalt">① 근거 저장소 (RAG)</span>
          <div style="font-size:36px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">공식 5건 + 뉴스 20건</div>
          <div style="font-size:22px;color:#334155;line-height:1.78;">
            • NHS · 식약처 · CDC · FAA · TSA<br/>
            • 기동 시 <span class="code-chip">travel-news:{id}</span> 비동기 복원<br/>
            • 후기 요약 전 이메일·전화 <strong style="color:#0F766E;">[가림]</strong> 마스킹
          </div>
        </div>
        <div class="card" style="flex:1;border-color:#99F6E4;background:linear-gradient(175deg,#FFFFFF 0%,#F0FDFA 100%);display:flex;flex-direction:column;justify-content:center;gap:24px;">
          <div class="card-accent-top" style="background:#0F766E;"></div>
          <span class="pill pill-teal">② 안정성 &amp; 비용 관리</span>
          <div style="font-size:36px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">자동 전환 · 비용 상한</div>
          <div style="font-size:22px;color:#334155;line-height:1.78;">
            • 응답 지연·오류 시 예비 모델 자동 전환<br/>
            • 요청당 타임아웃 · 전체 <strong>10초 예산</strong> 제한<br/>
            • 토큰 비용 상한으로 과금 폭주 차단
          </div>
        </div>
        <div class="card" style="flex:1;border-color:#FCD34D;background:linear-gradient(175deg,#FFFFFF 0%,#FFFBEB 100%);display:flex;flex-direction:column;justify-content:center;gap:24px;">
          <div class="card-accent-top" style="background:#D97706;"></div>
          <span class="pill pill-amber">③ 숫자·출처 검증</span>
          <div style="font-size:36px;font-weight:800;color:#0F172A;letter-spacing:-0.02em;">실패 시 즉시 FALLBACK</div>
          <div style="font-size:22px;color:#334155;line-height:1.78;">
            • 미허용 숫자 / 없는 sourceId 즉시 폐기<br/>
            • 계산 결과와 공식 출처 원형 보존<br/>
            • 검증 실패 시 Java 안전 안내문 출력
          </div>
        </div>
      </div>
    </div>`,
  },
  {
    name: 'XRAY_06_ending.png',
    html: `<div class="frame" style="padding:72px 104px;justify-content:center;align-items:center;text-align:center;">
      <div style="width:152px;height:152px;border-radius:38px;background:#FFFFFF;border:1px solid #E2E8F0;box-shadow:0 28px 70px rgba(15,76,129,0.14);display:flex;align-items:center;justify-content:center;margin-bottom:40px;">
        <img src="${logoPath}" style="width:116px;height:116px;"/>
      </div>
      <div style="font-size:108px;font-weight:800;letter-spacing:-0.04em;color:#0F172A;line-height:1.02;margin-bottom:22px;">Cold<span style="color:#0F766E;">Trip</span></div>
      <div style="font-size:34px;color:#475569;font-weight:500;margin-bottom:58px;letter-spacing:-0.015em;">약이 얼거나 상할 걱정 없이 떠나는 여행</div>
      <div style="display:inline-flex;align-items:center;gap:12px;padding:18px 42px;border-radius:999px;background:linear-gradient(135deg,#EFF6FF 0%,#F0FDFA 100%);border:2px solid rgba(15,76,129,0.22);box-shadow:0 16px 40px rgba(15,76,129,0.10);font-size:32px;font-weight:800;color:#0F4C81;letter-spacing:-0.01em;">https://coldtrip.medandro.com</div>
    </div>`,
  },
];

const browser = await chromium.launch({ executablePath: CHROME_EXE, headless: true });
const page = await browser.newPage({ viewport: { width: 1920, height: 1080 }, deviceScaleFactor: 1 });

for (const c of cards) {
  await page.setContent(`<!doctype html><html lang="ko"><head><meta charset="utf-8"><style>${baseCss}</style></head><body>${c.html}</body></html>`, { waitUntil: 'networkidle' });
  await page.evaluate(() => document.fonts.ready);
  await page.waitForTimeout(120);
  const out = path.join(outDir, c.name);
  await page.screenshot({ path: out, type: 'png' });
  console.log('Rendered 1920x1080:', path.basename(out));
}
await browser.close();
console.log('=== ALL UPGRADED LIGHT XRAY CARDS DONE ===');
