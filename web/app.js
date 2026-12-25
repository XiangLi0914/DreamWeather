// Dream Weather — 纯端侧 iPhone Safari PWA（无后端、无广告、无统计埋点）

const STORAGE_KEYS = {
  LOCATIONS: 'dw_pwa_locations_v1',
  SETTINGS: 'dw_pwa_settings_v1',
  CACHE: 'dw_pwa_cache_v1',
  A2HS_DISMISSED: 'dw_pwa_a2hs_dismissed',
};

const SOURCES = [
  { id: 'open-meteo', name: 'Open-Meteo', desc: '免 Key · 全球 7 天预报 + 降雨概率 + 国标 CN AQI', model: null },
  { id: 'ecmwf', name: 'ECMWF (欧洲气象中心)', desc: '免 Key · 欧洲中心 IFS 高精度模型', model: 'ecmwf_ifs025' },
  { id: 'dwd-icon', name: 'DWD ICON (德国气象局)', desc: '免 Key · 德国气象局 ICON 全球模型', model: 'icon_seamless' },
  { id: 'noaa-gfs', name: 'NOAA GFS (美国气象局)', desc: '免 Key · 美国海洋大气局 GFS 模型', model: 'gfs_seamless' },
];

const ALL_CARDS = [
  { id: 'hourly', name: '逐小时预报（平滑曲线）' },
  { id: 'daily', name: '7 天温差预报' },
  { id: 'clothing', name: '穿衣建议' },
  { id: 'aqi', name: '空气质量 (国标 CN AQI)' },
  { id: 'details', name: '紫外线 / 风力 / 湿度 / 气压' },
];

const GLOBAL_CITIES = [
  { name: '北京', admin: '北京市', country: '中国', lat: 39.9042, lon: 116.4074, aliases: 'beijing bj' },
  { name: '上海', admin: '上海市', country: '中国', lat: 31.2304, lon: 121.4737, aliases: 'shanghai sh' },
  { name: '长沙', admin: '湖南省', country: '中国', lat: 28.2282, lon: 112.9388, aliases: 'changsha cs' },
  { name: '常德', admin: '湖南省', country: '中国', lat: 29.0316, lon: 111.6985, aliases: 'changde cd' },
  { name: '宁乡', admin: '湖南省 · 长沙市', country: '中国', lat: 28.2539, lon: 112.5532, aliases: 'ningxiang nx 宁乡市' },
  { name: '广州', admin: '广东省', country: '中国', lat: 23.1291, lon: 113.2644, aliases: 'guangzhou gz' },
  { name: '深圳', admin: '广东省', country: '中国', lat: 22.5431, lon: 114.0579, aliases: 'shenzhen sz' },
  { name: '成都', admin: '四川省', country: '中国', lat: 30.5728, lon: 104.0668, aliases: 'chengdu cd' },
  { name: '杭州', admin: '浙江省', country: '中国', lat: 30.2741, lon: 120.1551, aliases: 'hangzhou hz' },
  { name: '休斯顿', admin: '得克萨斯州', country: '美国', lat: 29.7604, lon: -95.3698, aliases: 'houston xsd 休斯敦' },
  { name: '纽约', admin: '纽约州', country: '美国', lat: 40.7128, lon: -74.006, aliases: 'new york niuyue ny' },
  { name: '洛杉矶', admin: '加利福尼亚州', country: '美国', lat: 34.0522, lon: -118.2437, aliases: 'los angeles lsj' },
  { name: '旧金山', admin: '加利福尼亚州', country: '美国', lat: 37.7749, lon: -122.4194, aliases: 'san francisco jjs' },
  { name: '东京', admin: '东京都', country: '日本', lat: 35.6762, lon: 139.6503, aliases: 'tokyo dongjing dj' },
  { name: '大阪', admin: '大阪府', country: '日本', lat: 34.6937, lon: 135.5023, aliases: 'osaka daban db' },
  { name: '首尔', admin: '首尔特别市', country: '韩国', lat: 37.5665, lon: 126.978, aliases: 'seoul shouer se' },
  { name: '新加坡', admin: '', country: '新加坡', lat: 1.3521, lon: 103.8198, aliases: 'singapore xjp' },
  { name: '伦敦', admin: '英格兰', country: '英国', lat: 51.5074, lon: -0.1278, aliases: 'london lundun ld' },
  { name: '巴黎', admin: '法兰西岛大区', country: '法国', lat: 48.8566, lon: 2.3522, aliases: 'paris bali bl' },
  { name: '悉尼', admin: '新南威尔士州', country: '澳大利亚', lat: -33.8688, lon: 151.2093, aliases: 'sydney xini xn' },
];

// ===== 应用状态 =====
let cnPlaces = [];
let state = {
  locations: loadJson(STORAGE_KEYS.LOCATIONS, [
    { id: '28.2282,112.9388', name: '长沙', admin: '湖南省', country: '中国', lat: 28.2282, lon: 112.9388, isGps: false },
    { id: '31.2304,121.4737', name: '上海', admin: '上海市', country: '中国', lat: 31.2304, lon: 121.4737, isGps: false },
  ]),
  settings: loadJson(STORAGE_KEYS.SETTINGS, {
    selectedId: '28.2282,112.9388',
    sourceId: 'open-meteo',
    theme: 'time', // time | light | dark
    unit: 'C',     // C | F
    cardOrder: ALL_CARDS.map((c) => c.id),
    hiddenCards: [],
  }),
  hourlyTab: 'conditions', // conditions | rain | aqi | wind
  loading: false,
  error: null,
  weather: null,
};

let bgEffect = { kind: 'clear', isDay: true };

// ===== 工具函数 =====
function loadJson(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    return raw ? { ...fallback, ...JSON.parse(raw) } : fallback;
  } catch {
    return fallback;
  }
}

function loadArray(key, fallback) {
  try {
    const raw = localStorage.getItem(key);
    const parsed = raw ? JSON.parse(raw) : null;
    return Array.isArray(parsed) && parsed.length > 0 ? parsed : fallback;
  } catch {
    return fallback;
  }
}

state.locations = loadArray(STORAGE_KEYS.LOCATIONS, state.locations);
if (!state.locations.some((l) => l.id === state.settings.selectedId)) {
  state.settings.selectedId = state.locations[0]?.id || '';
}

function saveState() {
  localStorage.setItem(STORAGE_KEYS.LOCATIONS, JSON.stringify(state.locations));
  localStorage.setItem(STORAGE_KEYS.SETTINGS, JSON.stringify(state.settings));
}

function activeLocation() {
  return state.locations.find((l) => l.id === state.settings.selectedId) || state.locations[0] || null;
}

function fmtTemp(c) {
  if (c == null || Number.isNaN(c)) return '—';
  const v = state.settings.unit === 'F' ? c * 9 / 5 + 32 : c;
  return `${Math.round(v)}°`;
}

function isDarkNow() {
  if (state.settings.theme === 'dark') return true;
  if (state.settings.theme === 'light') return false;
  const h = new Date().getHours();
  return h >= 19 || h < 7;
}

function applyTheme() {
  const dark = isDarkNow();
  document.body.classList.toggle('theme-dark', dark);
  document.body.classList.toggle('theme-light', !dark);
  const meta = document.getElementById('theme-color-meta');
  if (meta) meta.setAttribute('content', dark ? '#0B1528' : '#C7E2FA');
}

// ===== 国标 CN AQI (HJ 633-2012) =====
function calcIaqi(val, bp) {
  const aqiBp = [0, 50, 100, 150, 200, 300, 400, 500];
  if (val <= 0) return 0;
  for (let i = 0; i < bp.length - 1; i++) {
    if (val <= bp[i + 1]) {
      return Math.min(500, Math.ceil(((aqiBp[i + 1] - aqiBp[i]) / (bp[i + 1] - bp[i])) * (val - bp[i]) + aqiBp[i]));
    }
  }
  return 500;
}

function computeCnAqi(pm25, pm10, o3, no2) {
  const vals = [];
  if (pm25 != null && pm25 >= 0) vals.push(calcIaqi(pm25, [0, 35, 75, 115, 150, 250, 350, 500]));
  if (pm10 != null && pm10 >= 0) vals.push(calcIaqi(pm10, [0, 50, 150, 250, 350, 420, 500, 600]));
  if (o3 != null && o3 >= 0) vals.push(calcIaqi(o3, [0, 160, 200, 300, 400, 800, 1000, 1200]));
  if (no2 != null && no2 >= 0) vals.push(calcIaqi(no2, [0, 100, 200, 700, 1200, 2340, 3090, 3840]));
  return vals.length ? Math.max(...vals) : null;
}

function aqiLevelText(aqi) {
  if (aqi == null) return '未知';
  if (aqi <= 50) return '优';
  if (aqi <= 100) return '良';
  if (aqi <= 150) return '轻度污染';
  if (aqi <= 200) return '中度污染';
  if (aqi <= 300) return '重度污染';
  return '严重污染';
}

function wmoInfo(code, isDay = true) {
  if (code === 0) return { text: '晴', icon: isDay ? '☀️' : '🌙', kind: 'clear' };
  if (code <= 2) return { text: '多云', icon: isDay ? '⛅' : '☁️', kind: 'cloudy' };
  if (code === 3) return { text: '阴', icon: '☁️', kind: 'cloudy' };
  if (code === 45 || code === 48) return { text: '雾', icon: '🌫️', kind: 'cloudy' };
  if (code >= 51 && code <= 57) return { text: '毛毛雨', icon: '🌦️', kind: 'rain' };
  if (code >= 61 && code <= 67) return { text: code >= 65 ? '大雨' : '雨', icon: '🌧️', kind: 'rain' };
  if (code >= 71 && code <= 77) return { text: '雪', icon: '❄️', kind: 'snow' };
  if (code >= 80 && code <= 82) return { text: '阵雨', icon: '🌦️', kind: 'rain' };
  if (code >= 85 && code <= 86) return { text: '阵雪', icon: '🌨️', kind: 'snow' };
  if (code >= 95) return { text: '雷阵雨', icon: '⛈️', kind: 'rain' };
  return { text: '多云', icon: '⛅', kind: 'cloudy' };
}

function windDirText(deg) {
  if (deg == null) return '微风';
  const dirs = ['北风', '东北风', '东风', '东南风', '南风', '西南风', '西风', '西北风'];
  return dirs[Math.round(((deg % 360) / 45)) % 8];
}

function clothingAdvice(tempC, rainProb, windMs) {
  let head = '气温舒适，薄长袖或轻外套即可';
  if (tempC >= 30) head = '天气炎热，建议短袖透气的清凉穿搭';
  else if (tempC >= 23) head = '温暖舒适，短袖或薄衬衣出行';
  else if (tempC >= 16) head = '早晚微凉，长袖搭配轻薄外套';
  else if (tempC >= 8) head = '偏凉，建议毛衣、卫衣加防风外套';
  else if (tempC >= 0) head = '寒冷，羽绒服或厚大衣保暖为主';
  else head = '严寒天气，注意厚羽绒与围巾手套';

  const tags = [];
  if (rainProb >= 40) tags.push('☔ 建议带伞');
  if (windMs >= 6) tags.push('💨 注意防风');
  if (tempC >= 26) tags.push('🕶️ 注意防晒补水');
  if (tempC <= 5) tags.push('🧣 注意保暖');
  if (!tags.length) tags.push('✨ 适宜户外活动');
  return { head, tags };
}

// ===== 加载全国 3,577 省市区县离线坐标索引 =====
async function loadCnIndex() {
  try {
    const resp = await fetch('./data/cn_places.tsv');
    if (!resp.ok) return;
    const text = await resp.text();
    const rows = text.split('\n');
    const out = [];
    for (const raw of rows) {
      if (!raw.trim()) continue;
      const p = raw.split('\t');
      if (p.length < 7) continue;
      const adm1 = p[2];
      const adm2 = p[3];
      const admin = [adm1, adm2].filter((x) => x && x !== p[1]).join(' · ');
      out.push({
        name: p[1],
        admin,
        country: '中国',
        lat: parseFloat(p[4]),
        lon: parseFloat(p[5]),
        aliases: p[6].toLowerCase(),
      });
    }
    cnPlaces = out;
  } catch {
    // 静默忽略，仍有内置热门城市与在线检索
  }
}

function findNearestCn(lat, lon) {
  if (!cnPlaces.length || lat < 18 || lat > 54 || lon < 73 || lon > 135.5) return null;
  let best = null;
  let bestD = Infinity;
  for (const p of cnPlaces) {
    const d = (p.lat - lat) ** 2 + (p.lon - lon) ** 2;
    if (d < bestD) {
      bestD = d;
      best = p;
    }
  }
  return bestD <= 1.5 ? best : null;
}

function searchLocalPlaces(query) {
  const q = query.trim().toLowerCase();
  if (!q) return [];
  const stripped = q.replace(/(自治县|自治州|自治区|市|县|区|省|镇|乡)$/, '') || q;
  const pool = [...GLOBAL_CITIES, ...cnPlaces];
  const scored = [];
  const seen = new Set();
  for (const item of pool) {
    const n = item.name.toLowerCase();
    const adm = (item.admin || '').toLowerCase();
    const ali = (item.aliases || '').toLowerCase();
    let score = 0;
    if (n === q || n === stripped || ali === q) score = 100;
    else if (n.startsWith(stripped) || ali.startsWith(q)) score = 80;
    else if (n.includes(stripped) || adm.includes(stripped) || ali.includes(q)) score = 50;
    if (score > 0) {
      const key = `${item.name}|${item.country}|${item.admin}`;
      if (!seen.has(key)) {
        seen.add(key);
        scored.push({ item, score });
      }
    }
  }
  return scored.sort((a, b) => b.score - a.score).slice(0, 12).map((x) => x.item);
}

// ===== 拉取天气数据（CORS 直连）=====
async function fetchWeather(loc, sourceId, force = false) {
  const cacheKey = `${loc.id}|${sourceId}`;
  const cacheMap = loadJson(STORAGE_KEYS.CACHE, {});
  const cached = cacheMap[cacheKey];
  if (!force && cached && Date.now() - cached.fetchedAt < 20 * 60 * 1000) {
    return { data: cached.data, fromCache: true };
  }

  const src = SOURCES.find((s) => s.id === sourceId) || SOURCES[0];
  const fUrl = new URL('https://api.open-meteo.com/v1/forecast');
  fUrl.searchParams.set('latitude', loc.lat.toFixed(4));
  fUrl.searchParams.set('longitude', loc.lon.toFixed(4));
  if (src.model) fUrl.searchParams.set('models', src.model);
  fUrl.searchParams.set(
    'current',
    'temperature_2m,relative_humidity_2m,apparent_temperature,is_day,precipitation,weather_code,pressure_msl,wind_speed_10m,wind_direction_10m,uv_index',
  );
  fUrl.searchParams.set('hourly', 'temperature_2m,precipitation_probability,precipitation,weather_code,wind_speed_10m,is_day');
  fUrl.searchParams.set('daily', 'weather_code,temperature_2m_max,temperature_2m_min,precipitation_probability_max,sunrise,sunset,uv_index_max');
  fUrl.searchParams.set('timezone', 'auto');
  fUrl.searchParams.set('wind_speed_unit', 'ms');
  fUrl.searchParams.set('forecast_days', '7');
  fUrl.searchParams.set('forecast_hours', '24');

  const aUrl = new URL('https://air-quality-api.open-meteo.com/v1/air-quality');
  aUrl.searchParams.set('latitude', loc.lat.toFixed(4));
  aUrl.searchParams.set('longitude', loc.lon.toFixed(4));
  aUrl.searchParams.set('current', 'pm2_5,pm10,ozone,nitrogen_dioxide,us_aqi');
  aUrl.searchParams.set('timezone', 'auto');

  const [fResp, aResp] = await Promise.all([
    fetch(fUrl.toString()),
    fetch(aUrl.toString()).catch(() => null),
  ]);
  if (!fResp.ok) throw new Error(`HTTP ${fResp.status}`);
  const fJson = await fResp.json();
  const aJson = aResp && aResp.ok ? await aResp.json().catch(() => null) : null;

  const aqCur = aJson?.current || null;
  const cnAqi = aqCur ? computeCnAqi(aqCur.pm2_5, aqCur.pm10, aqCur.ozone, aqCur.nitrogen_dioxide) : null;

  const data = {
    fetchedAt: Date.now(),
    sourceName: src.name,
    current: fJson.current,
    hourly: fJson.hourly,
    daily: fJson.daily,
    aqi: cnAqi != null || aqCur?.us_aqi != null
      ? {
          value: cnAqi ?? aqCur.us_aqi,
          standard: cnAqi != null ? 'CN' : 'US',
          pm25: aqCur?.pm2_5 != null ? `${Math.round(aqCur.pm2_5)} μg/m³` : null,
          pm10: aqCur?.pm10 != null ? `${Math.round(aqCur.pm10)} μg/m³` : null,
        }
      : null,
  };

  cacheMap[cacheKey] = { fetchedAt: Date.now(), data };
  // 限制最多缓存 12 份，控制极小存储空间
  const keys = Object.keys(cacheMap);
  if (keys.length > 12) delete cacheMap[keys[0]];
  localStorage.setItem(STORAGE_KEYS.CACHE, JSON.stringify(cacheMap));
  return { data, fromCache: false };
}

// ===== 渲染主界面 =====
function renderDock() {
  const wrap = document.getElementById('dock-cities');
  wrap.innerHTML = '';
  for (const loc of state.locations) {
    const btn = document.createElement('button');
    btn.className = `dock-pill ${loc.id === state.settings.selectedId ? 'active' : ''}`;
    btn.textContent = (loc.isGps ? '📍 ' : '') + loc.name;
    btn.onclick = () => {
      state.settings.selectedId = loc.id;
      saveState();
      loadActiveWeather(false);
    };
    wrap.appendChild(btn);
  }
}

function renderHourlyCard(w) {
  const h = w.hourly;
  if (!h?.time?.length) return '';
  const count = Math.min(24, h.time.length);
  const tab = state.hourlyTab;

  const values = [];
  for (let i = 0; i < count; i++) {
    if (tab === 'conditions') values.push(h.temperature_2m[i] ?? 0);
    else if (tab === 'rain') values.push(h.precipitation_probability?.[i] ?? 0);
    else if (tab === 'aqi') values.push(w.aqi?.value ?? 0);
    else values.push(h.wind_speed_10m?.[i] ?? 0);
  }

  let minV = Math.min(...values);
  let maxV = Math.max(...values);
  let topTick = '';
  let botTick = '';
  if (tab === 'conditions') {
    const pad = Math.max(1.5, (maxV - minV) * 0.25);
    topTick = fmtTemp(maxV);
    botTick = fmtTemp(minV);
    minV -= pad;
    maxV += pad;
  } else if (tab === 'rain') {
    minV = 0; maxV = 100; topTick = '100%'; botTick = '0%';
  } else if (tab === 'aqi') {
    minV = 0; maxV = Math.max(100, (Math.floor((w.aqi?.value ?? 50) / 50) + 1) * 50);
    topTick = `${maxV}`; botTick = '0';
  } else {
    minV = 0; maxV = Math.max(5, maxV * 1.25);
    topTick = `${Math.round(maxV)}m/s`; botTick = '0';
  }

  const colW = 62;
  const totalW = colW * count;
  const svgH = 72;
  const topPad = 10;
  const botPad = 10;
  const span = Math.max(0.01, maxV - minV);
  const lineColor = tab === 'aqi' ? '#4CAF50' : tab === 'wind' ? '#26C6DA' : '#38BDF8';

  const pts = values.map((v, idx) => {
    const x = colW * idx + colW / 2;
    const frac = Math.max(0, Math.min(1, (v - minV) / span));
    const y = topPad + (1 - frac) * (svgH - topPad - botPad);
    return { x, y };
  });

  let d = `M ${pts[0].x} ${pts[0].y}`;
  for (let i = 0; i < pts.length - 1; i++) {
    const cx = (pts[i].x + pts[i + 1].x) / 2;
    d += ` C ${cx} ${pts[i].y}, ${cx} ${pts[i + 1].y}, ${pts[i + 1].x} ${pts[i + 1].y}`;
  }
  const fillD = `${d} L ${pts[pts.length - 1].x} ${svgH - botPad} L ${pts[0].x} ${svgH - botPad} Z`;

  const timeCells = [];
  const valCells = [];
  for (let i = 0; i < count; i++) {
    const tLabel = i === 0 ? '现在' : h.time[i].slice(11, 16);
    const info = wmoInfo(h.weather_code[i], h.is_day?.[i] === 1);
    timeCells.push(`
      <div class="hourly-cell">
        <div class="hourly-time ${i === 0 ? 'now' : ''}">${tLabel}</div>
        <div class="hourly-ico">${info.icon}</div>
      </div>
    `);
    let pText = '';
    let sText = '';
    if (tab === 'conditions') {
      pText = fmtTemp(h.temperature_2m[i]);
      const rp = h.precipitation_probability?.[i] ?? 0;
      sText = rp > 0 ? `${rp}%` : '';
    } else if (tab === 'rain') {
      pText = `${h.precipitation_probability?.[i] ?? 0}%`;
      sText = `${(h.precipitation?.[i] ?? 0).toFixed(1)}mm`;
    } else if (tab === 'aqi') {
      pText = w.aqi?.value != null ? `${w.aqi.value}` : '—';
      sText = w.aqi?.standard || '';
    } else {
      pText = `${(h.wind_speed_10m?.[i] ?? 0).toFixed(1)}m/s`;
      sText = fmtTemp(h.temperature_2m[i]);
    }
    valCells.push(`
      <div class="hourly-cell">
        <div class="hourly-val">${pText}</div>
        <div class="hourly-sub">${sText}</div>
      </div>
    `);
  }

  const tabs = [
    ['conditions', '天气状况'],
    ['rain', '降雨概率'],
    ['aqi', '空气质量'],
    ['wind', '风速'],
  ];

  return `
    <section class="glass-card">
      <div class="card-title">未来 24 小时预报</div>
      <div class="tab-pills">
        ${tabs.map(([id, label]) => `<button class="tab-pill ${tab === id ? 'active' : ''}" data-htab="${id}">${label}</button>`).join('')}
      </div>
      <div class="hourly-wrap">
        <div class="hourly-ticks">
          <span>${topTick}</span>
          <span>${botTick}</span>
        </div>
        <div class="hourly-scroll">
          <div style="width:${totalW}px">
            <div class="hourly-row">${timeCells.join('')}</div>
            <svg width="${totalW}" height="${svgH}" viewBox="0 0 ${totalW} ${svgH}" style="display:block">
              <defs>
                <linearGradient id="hFill" x1="0" y1="0" x2="0" y2="1">
                  <stop offset="0%" stop-color="${lineColor}" stop-opacity="0.28" />
                  <stop offset="100%" stop-color="${lineColor}" stop-opacity="0" />
                </linearGradient>
              </defs>
              <line x1="0" y1="${topPad}" x2="${totalW}" y2="${topPad}" stroke="currentColor" stroke-opacity="0.14" stroke-dasharray="4 4" />
              <line x1="0" y1="${svgH - botPad}" x2="${totalW}" y2="${svgH - botPad}" stroke="currentColor" stroke-opacity="0.14" stroke-dasharray="4 4" />
              <path d="${fillD}" fill="url(#hFill)" />
              <path d="${d}" fill="none" stroke="${lineColor}" stroke-width="3" stroke-linecap="round" stroke-linejoin="round" />
              ${pts.map((p, i) => `<circle cx="${p.x}" cy="${p.y}" r="${i === 0 ? 4 : 2.5}" fill="${i === 0 ? 'currentColor' : lineColor}" />`).join('')}
            </svg>
            <div class="hourly-row">${valCells.join('')}</div>
          </div>
        </div>
      </div>
    </section>
  `;
}

function renderDailyCard(w) {
  const d = w.daily;
  if (!d?.time?.length) return '';
  const minAll = Math.min(...d.temperature_2m_min);
  const maxAll = Math.max(...d.temperature_2m_max);
  const span = Math.max(1, maxAll - minAll);
  const weekdays = ['周日', '周一', '周二', '周三', '周四', '周五', '周六'];
  const curTemp = w.current.temperature_2m;

  const rows = d.time.map((dateStr, idx) => {
    const dt = new Date(`${dateStr}T12:00:00`);
    const label = idx === 0 ? '今天' : weekdays[dt.getDay()];
    const md = dateStr.slice(5).replace('-', '/');
    const info = wmoInfo(d.weather_code[idx], true);
    const lo = d.temperature_2m_min[idx];
    const hi = d.temperature_2m_max[idx];
    const prob = d.precipitation_probability_max?.[idx] ?? 0;
    const leftPct = ((lo - minAll) / span) * 100;
    const widthPct = Math.max(6, ((hi - lo) / span) * 100);
    const curPct = Math.max(leftPct, Math.min(leftPct + widthPct, ((curTemp - minAll) / span) * 100));

    return `
      <div class="daily-row">
        <div class="daily-day">${label}<small>${md}</small></div>
        <div class="daily-ico">${info.icon}${prob > 0 ? `<small>${prob}%</small>` : ''}</div>
        <div class="daily-lo">${fmtTemp(lo)}</div>
        <div class="temp-bar-track">
          <div class="temp-bar-fill" style="left:${leftPct}%;width:${widthPct}%"></div>
          ${idx === 0 ? `<div class="temp-bar-dot" style="left:${curPct}%"></div>` : ''}
        </div>
        <div class="daily-hi">${fmtTemp(hi)}</div>
      </div>
    `;
  }).join('');

  return `<section class="glass-card"><div class="card-title">7 天预报</div><div class="daily-list">${rows}</div></section>`;
}

function renderClothingCard(w) {
  const cur = w.current;
  const prob = w.daily?.precipitation_probability_max?.[0] ?? 0;
  const adv = clothingAdvice(cur.temperature_2m, prob, cur.wind_speed_10m ?? 0);
  return `
    <section class="glass-card">
      <div class="card-title">穿衣建议</div>
      <div class="clothing-head">${adv.head}</div>
      <div class="tag-row">${adv.tags.map((t) => `<span class="tag-chip">${t}</span>`).join('')}</div>
    </section>
  `;
}

function renderAqiCard(w) {
  const aq = w.aqi;
  if (!aq) return '';
  const pct = Math.max(2, Math.min(98, (aq.value / 300) * 100));
  return `
    <section class="glass-card">
      <div class="card-title">空气质量</div>
      <div class="aqi-top">
        <div class="aqi-main">
          <span class="aqi-num">${aq.value}</span>
          <span class="aqi-level">${aqiLevelText(aq.value)}</span>
        </div>
        <span class="aqi-badge">${aq.standard} 标准</span>
      </div>
      <div class="aqi-bar">
        <div class="temp-bar-dot" style="left:${pct}%"></div>
      </div>
      <div class="aqi-pollutants">
        ${aq.pm25 ? `<span>PM2.5 &nbsp;${aq.pm25}</span>` : ''}
        ${aq.pm10 ? `<span>PM10 &nbsp;${aq.pm10}</span>` : ''}
      </div>
    </section>
  `;
}

function renderDetailsCard(w) {
  const cur = w.current;
  const uv = cur.uv_index ?? w.daily?.uv_index_max?.[0] ?? 0;
  const uvLevel = uv < 3 ? '低 · 无需特别防护' : uv < 6 ? '中等 · 建议遮阳防晒' : '较强 · 注意涂防晒霜';
  const sr = w.daily?.sunrise?.[0]?.slice(11, 16) || '—';
  const ss = w.daily?.sunset?.[0]?.slice(11, 16) || '—';

  return `
    <section class="metrics-grid">
      <div class="metric-box">
        <div class="metric-label">紫外线指数</div>
        <div class="metric-val">${uv.toFixed(1)}</div>
        <div class="metric-note">${uvLevel}</div>
      </div>
      <div class="metric-box">
        <div class="metric-label">风力与风向</div>
        <div class="metric-val">${(cur.wind_speed_10m ?? 0).toFixed(1)} m/s</div>
        <div class="metric-note">${windDirText(cur.wind_direction_10m)}</div>
      </div>
      <div class="metric-box">
        <div class="metric-label">相对湿度</div>
        <div class="metric-val">${cur.relative_humidity_2m ?? '—'}%</div>
        <div class="metric-note">体感 ${fmtTemp(cur.apparent_temperature)}</div>
      </div>
      <div class="metric-box">
        <div class="metric-label">气压与日出日落</div>
        <div class="metric-val">${cur.pressure_msl ? Math.round(cur.pressure_msl) : '—'} hPa</div>
        <div class="metric-note">日出 ${sr} · 日落 ${ss}</div>
      </div>
    </section>
  `;
}

function renderMain() {
  applyTheme();
  renderDock();
  const loc = activeLocation();
  const headerCity = document.getElementById('header-city');
  const headerSub = document.getElementById('header-sub');
  const main = document.getElementById('main-content');

  headerCity.textContent = loc ? loc.name : 'Dream Weather';
  headerSub.textContent = loc ? [loc.country, loc.admin].filter(Boolean).join(' · ') : '添加城市开始使用';

  if (state.loading && !state.weather) {
    main.innerHTML = `<div class="center-state">正在获取实时天气…</div>`;
    return;
  }
  if (state.error && !state.weather) {
    main.innerHTML = `<div class="center-state"><p>${state.error}</p><button class="primary-btn" style="max-width:180px;margin:12px auto" id="btn-retry">重新加载</button></div>`;
    document.getElementById('btn-retry')?.addEventListener('click', () => loadActiveWeather(true));
    return;
  }
  if (!state.weather) return;

  const w = state.weather;
  const cur = w.current;
  const isDay = cur.is_day === 1;
  const info = wmoInfo(cur.weather_code, isDay);
  bgEffect = { kind: info.kind, isDay: !isDarkNow() };

  const hi = w.daily?.temperature_2m_max?.[0];
  const lo = w.daily?.temperature_2m_min?.[0];
  const upd = new Date(w.fetchedAt).toTimeString().slice(0, 5);

  const heroHtml = `
    <section class="hero">
      <div class="hero-icon">${info.icon}</div>
      <div class="hero-temp">${fmtTemp(cur.temperature_2m)}</div>
      <div class="hero-cond">${info.text}</div>
      <div class="hero-meta">最高 ${fmtTemp(hi)} · 最低 ${fmtTemp(lo)} &nbsp; 体感 ${fmtTemp(cur.apparent_temperature)}</div>
      <div class="hero-source-row">
        <span>${upd} 更新</span>
        <button class="source-chip" id="btn-hero-source">${w.sourceName} ▾</button>
      </div>
    </section>
  `;

  const hidden = new Set(state.settings.hiddenCards || []);
  const order = state.settings.cardOrder || ALL_CARDS.map((c) => c.id);
  const cardsHtml = order
    .filter((id) => !hidden.has(id))
    .map((id) => {
      if (id === 'hourly') return renderHourlyCard(w);
      if (id === 'daily') return renderDailyCard(w);
      if (id === 'clothing') return renderClothingCard(w);
      if (id === 'aqi') return renderAqiCard(w);
      if (id === 'details') return renderDetailsCard(w);
      return '';
    })
    .join('');

  main.innerHTML = `${heroHtml}${cardsHtml}<div class="attribution">数据来源：${w.sourceName} · 国标 CN AQI · GPL-3.0 开源</div>`;

  document.getElementById('btn-hero-source')?.addEventListener('click', openSettingsSheet);
  main.querySelectorAll('[data-htab]').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.hourlyTab = btn.dataset.htab;
      renderMain();
    });
  });
}

async function loadActiveWeather(force = false) {
  const loc = activeLocation();
  if (!loc) return;
  state.loading = true;
  state.error = null;
  if (force) state.weather = null;
  renderMain();
  try {
    const res = await fetchWeather(loc, state.settings.sourceId, force);
    state.weather = res.data;
    state.loading = false;
    renderMain();
  } catch (err) {
    state.loading = false;
    state.error = `网络不可用或超时（${err.message}）`;
    renderMain();
  }
}

// ===== 抽屉面板（城市与地点 / 自定义卡片 / 设置）=====
const backdrop = document.getElementById('sheet-backdrop');
const sheetTitle = document.getElementById('sheet-title');
const sheetBody = document.getElementById('sheet-body');

function openSheet(title, html) {
  sheetTitle.textContent = title;
  sheetBody.innerHTML = html;
  backdrop.classList.remove('hidden');
}

function closeSheet() {
  backdrop.classList.add('hidden');
}

function openCitiesSheet() {
  openSheet('城市与地点', `
    <input id="city-search" class="search-input" placeholder="搜索国内外城市、区县、拼音（如 宁乡 / 休斯顿）" autocomplete="off" />
    <button id="btn-gps" class="primary-btn">📍 使用当前位置（iPhone 定位）</button>
    <div id="search-results"></div>
    <div style="font-size:12.5px;color:var(--text-sub);margin-top:4px">已添加的城市与地点</div>
    <div id="saved-list"></div>
  `);

  const resultsEl = document.getElementById('search-results');
  const savedEl = document.getElementById('saved-list');

  function renderSaved() {
    savedEl.innerHTML = state.locations.map((loc) => `
      <div class="list-item" style="margin-bottom:8px">
        <div class="list-item-main" data-pick="${loc.id}">
          <div class="list-item-title">${loc.isGps ? '📍 ' : ''}${loc.name}</div>
          <div class="list-item-sub">${[loc.country, loc.admin].filter(Boolean).join(' · ')}</div>
        </div>
        ${state.locations.length > 1 ? `<button class="small-btn" data-del="${loc.id}">删除</button>` : ''}
      </div>
    `).join('');

    savedEl.querySelectorAll('[data-pick]').forEach((el) => {
      el.onclick = () => {
        state.settings.selectedId = el.dataset.pick;
        saveState();
        closeSheet();
        loadActiveWeather(false);
      };
    });
    savedEl.querySelectorAll('[data-del]').forEach((el) => {
      el.onclick = () => {
        state.locations = state.locations.filter((l) => l.id !== el.dataset.del);
        if (state.settings.selectedId === el.dataset.del) {
          state.settings.selectedId = state.locations[0]?.id || '';
        }
        saveState();
        renderSaved();
        renderDock();
      };
    });
  }

  function addPlace(place, isGps = false) {
    const id = `${place.lat.toFixed(4)},${place.lon.toFixed(4)}`;
    if (!state.locations.some((l) => l.id === id)) {
      if (isGps) {
        state.locations = state.locations.filter((l) => !l.isGps);
        state.locations.unshift({ id, ...place, isGps: true });
      } else {
        state.locations.push({ id, ...place, isGps: false });
      }
    }
    state.settings.selectedId = id;
    saveState();
    closeSheet();
    loadActiveWeather(true);
  }

  renderSaved();

  let timer = null;
  document.getElementById('city-search').addEventListener('input', (e) => {
    const q = e.target.value.trim();
    clearTimeout(timer);
    if (!q) {
      resultsEl.innerHTML = '';
      return;
    }
    const localHits = searchLocalPlaces(q);
    renderResults(localHits);

    if (q.length >= 2) {
      timer = setTimeout(async () => {
        try {
          const u = new URL('https://geocoding-api.open-meteo.com/v1/search');
          u.searchParams.set('name', q);
          u.searchParams.set('count', '8');
          u.searchParams.set('language', 'zh');
          const r = await fetch(u.toString());
          if (!r.ok) return;
          const j = await r.json();
          const remote = (j.results || []).map((it) => ({
            name: it.name,
            admin: [it.admin1, it.admin2].filter((x) => x && x !== it.name).join(' · '),
            country: it.country || '',
            lat: it.latitude,
            lon: it.longitude,
          }));
          const merged = [...localHits];
          for (const rem of remote) {
            if (!merged.some((m) => Math.abs(m.lat - rem.lat) < 0.08 && Math.abs(m.lon - rem.lon) < 0.08)) {
              merged.push(rem);
            }
          }
          renderResults(merged.slice(0, 12));
        } catch {
          // 保持本地 0ms 结果
        }
      }, 220);
    }
  });

  function renderResults(list) {
    if (!list.length) {
      resultsEl.innerHTML = `<div style="font-size:13px;color:var(--text-muted);padding:4px 0">未找到匹配地点</div>`;
      return;
    }
    resultsEl.innerHTML = list.map((p, idx) => `
      <div class="list-item" style="margin-bottom:8px">
        <div class="list-item-main" data-add="${idx}">
          <div class="list-item-title">${p.name}</div>
          <div class="list-item-sub">${[p.country, p.admin].filter(Boolean).join(' · ')}</div>
        </div>
        <button class="small-btn" data-add="${idx}">添加</button>
      </div>
    `).join('');
    resultsEl.querySelectorAll('[data-add]').forEach((el) => {
      el.onclick = () => addPlace(list[Number(el.dataset.add)], false);
    });
  }

  document.getElementById('btn-gps').onclick = () => {
    const btn = document.getElementById('btn-gps');
    if (!navigator.geolocation) {
      btn.textContent = '当前浏览器不支持定位';
      return;
    }
    btn.textContent = '正在获取 iPhone 精准位置…';
    navigator.geolocation.getCurrentPosition(
      (pos) => {
        const lat = pos.coords.latitude;
        const lon = pos.coords.longitude;
        const near = findNearestCn(lat, lon);
        addPlace(
          near
            ? { name: near.name, admin: near.admin, country: '中国', lat, lon }
            : { name: '当前位置', admin: `${lat.toFixed(2)}, ${lon.toFixed(2)}`, country: '', lat, lon },
          true,
        );
      },
      () => {
        btn.textContent = '定位被拒绝，请在 Safari 允许定位或手动搜索';
      },
      { enableHighAccuracy: true, timeout: 8000 },
    );
  };
}

function openCustomizeSheet() {
  const order = [...(state.settings.cardOrder || ALL_CARDS.map((c) => c.id))];
  const hidden = new Set(state.settings.hiddenCards || []);

  function render() {
    openSheet('自定义首页卡片', order.map((id, idx) => {
      const meta = ALL_CARDS.find((c) => c.id === id);
      const on = !hidden.has(id);
      return `
        <div class="list-item">
          <div class="list-item-main">
            <div class="list-item-title">${meta?.name || id}</div>
          </div>
          <button class="small-btn" data-up="${idx}" ${idx === 0 ? 'disabled' : ''}>↑</button>
          <button class="small-btn" data-dn="${idx}" ${idx === order.length - 1 ? 'disabled' : ''}>↓</button>
          <button class="small-btn" data-toggle="${id}">${on ? '已开启' : '已隐藏'}</button>
        </div>
      `;
    }).join(''));

    sheetBody.querySelectorAll('[data-up]').forEach((b) => {
      b.onclick = () => {
        const i = Number(b.dataset.up);
        [order[i - 1], order[i]] = [order[i], order[i - 1]];
        state.settings.cardOrder = [...order];
        saveState();
        render();
        renderMain();
      };
    });
    sheetBody.querySelectorAll('[data-dn]').forEach((b) => {
      b.onclick = () => {
        const i = Number(b.dataset.dn);
        [order[i + 1], order[i]] = [order[i], order[i + 1]];
        state.settings.cardOrder = [...order];
        saveState();
        render();
        renderMain();
      };
    });
    sheetBody.querySelectorAll('[data-toggle]').forEach((b) => {
      b.onclick = () => {
        const id = b.dataset.toggle;
        if (hidden.has(id)) hidden.delete(id); else hidden.add(id);
        state.settings.hiddenCards = [...hidden];
        saveState();
        render();
        renderMain();
      };
    });
  }
  render();
}

function openSettingsSheet() {
  openSheet('设置与数据源', `
    <div style="font-size:13px;color:var(--text-sub)">免 Key 气象数据源</div>
    ${SOURCES.map((s) => `
      <div class="list-item" data-src="${s.id}" style="cursor:pointer;${s.id === state.settings.sourceId ? 'border-color:var(--accent)' : ''}">
        <div class="list-item-main">
          <div class="list-item-title">${s.name}</div>
          <div class="list-item-sub">${s.desc}</div>
        </div>
        <span>${s.id === state.settings.sourceId ? '✓' : ''}</span>
      </div>
    `).join('')}

    <div style="font-size:13px;color:var(--text-sub);margin-top:6px">深色模式</div>
    <div class="seg-group">
      ${[['time', '按时间'], ['light', '浅色'], ['dark', '深色']].map(([v, l]) => `<button class="seg-btn ${state.settings.theme === v ? 'active' : ''}" data-theme="${v}">${l}</button>`).join('')}
    </div>

    <div style="font-size:13px;color:var(--text-sub);margin-top:6px">温度单位</div>
    <div class="seg-group" style="grid-template-columns:repeat(2,1fr)">
      <button class="seg-btn ${state.settings.unit === 'C' ? 'active' : ''}" data-unit="C">摄氏度 (°C)</button>
      <button class="seg-btn ${state.settings.unit === 'F' ? 'active' : ''}" data-unit="F">华氏度 (°F)</button>
    </div>

    <div class="list-item" style="margin-top:6px">
      <div class="list-item-main">
        <div class="list-item-title">iPhone 添加到主屏幕</div>
        <div class="list-item-sub">在 Safari 点击底部「分享」图标 →「添加到主屏幕」，即可免签名、永不过期全屏使用。</div>
      </div>
    </div>
  `);

  sheetBody.querySelectorAll('[data-src]').forEach((el) => {
    el.onclick = () => {
      state.settings.sourceId = el.dataset.src;
      saveState();
      closeSheet();
      loadActiveWeather(true);
    };
  });
  sheetBody.querySelectorAll('[data-theme]').forEach((el) => {
    el.onclick = () => {
      state.settings.theme = el.dataset.theme;
      saveState();
      openSettingsSheet();
      renderMain();
    };
  });
  sheetBody.querySelectorAll('[data-unit]').forEach((el) => {
    el.onclick = () => {
      state.settings.unit = el.dataset.unit;
      saveState();
      openSettingsSheet();
      renderMain();
    };
  });
}

// ===== 轻量实时动态天气背景（星空弯月 / 雨丝 / 飘雪 / 光晕）=====
function startBgAnimation() {
  const canvas = document.getElementById('weather-bg');
  const ctx = canvas.getContext('2d');
  const particles = Array.from({ length: 48 }, () => ({
    x: Math.random(),
    y: Math.random(),
    s: 0.4 + Math.random() * 1.4,
    v: 0.002 + Math.random() * 0.006,
    p: Math.random() * Math.PI * 2,
  }));

  function resize() {
    canvas.width = window.innerWidth * devicePixelRatio;
    canvas.height = window.innerHeight * devicePixelRatio;
  }
  resize();
  window.addEventListener('resize', resize);

  function frame(ts) {
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);

    if (bgEffect.kind === 'rain') {
      ctx.strokeStyle = bgEffect.isDay ? 'rgba(56, 189, 248, 0.35)' : 'rgba(125, 211, 252, 0.32)';
      ctx.lineWidth = 1.6 * devicePixelRatio;
      for (const pt of particles) {
        pt.y += pt.v * 2.2;
        pt.x -= pt.v * 0.3;
        if (pt.y > 1) { pt.y = -0.05; pt.x = Math.random(); }
        ctx.beginPath();
        ctx.moveTo(pt.x * w, pt.y * h);
        ctx.lineTo((pt.x - 0.008) * w, (pt.y + 0.035) * h);
        ctx.stroke();
      }
    } else if (bgEffect.kind === 'snow') {
      ctx.fillStyle = 'rgba(255,255,255,0.65)';
      for (const pt of particles) {
        pt.y += pt.v * 0.55;
        pt.x += Math.sin(ts / 1200 + pt.p) * 0.0005;
        if (pt.y > 1) { pt.y = -0.02; pt.x = Math.random(); }
        ctx.beginPath();
        ctx.arc(pt.x * w, pt.y * h, pt.s * 2.2 * devicePixelRatio, 0, Math.PI * 2);
        ctx.fill();
      }
    } else if (!bgEffect.isDay) {
      // 夜间繁星
      for (const pt of particles) {
        const alpha = 0.25 + 0.55 * (0.5 + 0.5 * Math.sin(ts / 900 + pt.p));
        ctx.fillStyle = `rgba(255, 255, 255, ${alpha.toFixed(2)})`;
        ctx.beginPath();
        ctx.arc(pt.x * w, pt.y * h * 0.65, pt.s * 1.1 * devicePixelRatio, 0, Math.PI * 2);
        ctx.fill();
      }
    }
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);
}

// ===== 启动初始化 =====
document.getElementById('btn-cities').onclick = openCitiesSheet;
document.getElementById('btn-customize').onclick = openCustomizeSheet;
document.getElementById('btn-settings').onclick = openSettingsSheet;
document.getElementById('btn-refresh').onclick = () => loadActiveWeather(true);
document.getElementById('btn-close-sheet').onclick = closeSheet;
backdrop.onclick = (e) => { if (e.target === backdrop) closeSheet(); };

// 仅在非独立 PWA 模式时显示“添加到主屏幕”引导
const isStandalone = window.matchMedia('(display-mode: standalone)').matches || window.navigator.standalone === true;
if (!isStandalone && !localStorage.getItem(STORAGE_KEYS.A2HS_DISMISSED)) {
  document.getElementById('a2hs-banner')?.classList.remove('hidden');
}
document.getElementById('btn-close-a2hs')?.addEventListener('click', () => {
  localStorage.setItem(STORAGE_KEYS.A2HS_DISMISSED, '1');
  document.getElementById('a2hs-banner')?.classList.add('hidden');
});

if ('serviceWorker' in navigator) {
  navigator.serviceWorker.register('./sw.js').catch(() => {});
}

startBgAnimation();
loadCnIndex();
loadActiveWeather(false);
