// ============================================================
// 초르핸일기장♥ — iOS 홈 화면 달력 위젯 (Scriptable 무료 앱용)
// ------------------------------------------------------------
// [사용 방법]
// 1. App Store에서 무료 앱 "Scriptable" 설치
// 2. Scriptable → 오른쪽 위 + → 아래 CONFIG 값을 채우고(연결 4개 + 꾸미기 2개) 이름을 "초르핸 달력"으로 저장
// 3. 홈 화면 길게 누르기 → + → Scriptable → Medium(중형) 또는 Large(대형) 위젯 추가
// 4. 위젯 길게 누르기 → Edit Widget → Script 에서 "초르핸 달력" 선택
// ※ 위젯을 탭하면 PWA_URL(초르핸일기장♥ 웹앱)이 열립니다!
// ※ iOS 위젯은 시스템 정책상 15~60분마다 자동 새로고침돼요. (실시간 1~2초 반영은 PWA 앱 안에서!)
// ============================================================

// ==================== CONFIG (여기만 채우면 돼요!) ====================
const CONFIG = {
  // Supabase → Project Settings → API 에서 복사 (안드로이드 앱·PWA와 같은 값!)
  SUPABASE_URL: '',            // 예: 'https://abcdefgh.supabase.co'
  SUPABASE_ANON_KEY: '',       // anon public key (eyJ...)
  COUPLE_CODE: 'chohrhaen',    // 안드로이드 앱·PWA 설정에 입력한 것과 같은 방 코드
  PWA_URL: '',                 // 예: 'https://아이디.github.io/chohrhaen-diary/' (탭하면 열릴 웹앱 주소)

  // ---- 위젯 꾸미기 (원하는 값으로 바꿔 보세요!) ----
  FONT_SCALE: 1.0,             // 글자 크기: 0.85(작게) / 1.0(보통) / 1.15(크게) / 1.3(아주 크게)
  THEME: 'auto'                // 테마: 'light'(라이트) / 'dark'(다크) / 'auto'(아이폰 다크모드 따라가기)
};
// ====================================================================

const LIGHT_COLORS = {
  creamBg: '#FFF9F5',
  cardBg: '#FFFDFB',
  white: '#FFFFFF',
  rose: '#F06292',
  pinkPastel: '#FF9EB5',
  pinkSoft: '#FFE4EC',
  textDark: '#4A3B42',
  textSoft: '#9A8A92',
  textLight: '#C4B5BB',
  sunday: '#F06292',
  saturday: '#7E9BD6',
  todayBg: '#F06292',
  todayText: '#FFFFFF',
  pillIdle: '#FFFFFF',
  holiday: '#D9405C'
};

const DARK_COLORS = {
  creamBg: '#1F1B22',
  cardBg: '#2B2530',
  white: '#F6EDF2',
  rose: '#FF8FB1',
  pinkPastel: '#FF8FB1',
  pinkSoft: '#3D2C37',
  textDark: '#F6EDF2',
  textSoft: '#B7A7B2',
  textLight: '#6E5F69',
  sunday: '#FF8FB1',
  saturday: '#8FB2F0',
  todayBg: '#F06292',
  todayText: '#FFFFFF',
  pillIdle: '#F6EDF2',
  holiday: '#FF8A9B'
};

let COLORS = LIGHT_COLORS;

function fontScale() {
  const s = Number(CONFIG.FONT_SCALE);
  if (!s || isNaN(s)) return 1.0;
  return Math.max(0.85, Math.min(1.3, s));
}

function fs(size) {
  return Math.round(size * fontScale() * 2) / 2;
}

function resolvePalette() {
  const theme = String(CONFIG.THEME || 'auto').toLowerCase();
  let dark = false;
  if (theme === 'dark') {
    dark = true;
  } else if (theme === 'light') {
    dark = false;
  } else {
    try {
      dark = Device.isUsingDarkAppearance();
    } catch (e) {
      dark = false;
    }
  }
  return dark ? DARK_COLORS : LIGHT_COLORS;
}

// 8 selectable event pill colors (same as Android ColorPalette.EVENT_COLORS / PWA EVENT_COLORS)
const EVENT_COLORS = [
  { key: 'green', label: '초록', hex: '#208658' },
  { key: 'pink', label: '핑크', hex: '#D8356C' },
  { key: 'coral', label: '코랄', hex: '#D04549' },
  { key: 'blue', label: '파랑', hex: '#2C77CF' },
  { key: 'purple', label: '보라', hex: '#815DE5' },
  { key: 'orange', label: '주황', hex: '#B05D14' },
  { key: 'teal', label: '민트', hex: '#298281' },
  { key: 'gray', label: '회색', hex: '#6E787F' }
];
const TAG_DEFAULT_KEY = { '데이트': 'pink', '기념일': 'coral', '여행': 'blue', '병원': 'green', '일상': 'purple' };

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토'];

// ---------------------- 대한민국 공휴일 · 대체공휴일 (2025~2030) ----------------------
// 2025~2027: 우주항공청 월력요항 · 「관공서의 공휴일에 관한 규정」 제3조
// 2028~2030: 한국천문연구원 달력자료·특일 정보와 현행 규정으로 계산한 예정일 (월력요항 발표 시 달라질 수 있음)
// 2026년부터 노동절(5/1)·제헌절(7/17)이 공휴일, 기독탄신일(12/25)도 주말과 겹치면 대체공휴일. 임시공휴일 제외.
const HOLIDAYS = {
  '2025-01-01': '신정', '2025-01-28': '설 연휴', '2025-01-29': '설날', '2025-01-30': '설 연휴', '2025-03-01': '삼일절', '2025-03-03': '대체공휴일',
  '2025-05-05': '어린이날', '2025-05-06': '대체공휴일', '2025-06-06': '현충일', '2025-08-15': '광복절', '2025-10-03': '개천절', '2025-10-05': '추석 연휴',
  '2025-10-06': '추석', '2025-10-07': '추석 연휴', '2025-10-08': '대체공휴일', '2025-10-09': '한글날', '2025-12-25': '크리스마스', '2026-01-01': '신정',
  '2026-02-16': '설 연휴', '2026-02-17': '설날', '2026-02-18': '설 연휴', '2026-03-01': '삼일절', '2026-03-02': '대체공휴일', '2026-05-01': '노동절',
  '2026-05-05': '어린이날', '2026-05-24': '부처님오신날', '2026-05-25': '대체공휴일', '2026-06-03': '지방선거', '2026-06-06': '현충일', '2026-07-17': '제헌절',
  '2026-08-15': '광복절', '2026-08-17': '대체공휴일', '2026-09-24': '추석 연휴', '2026-09-25': '추석', '2026-09-26': '추석 연휴', '2026-10-03': '개천절',
  '2026-10-05': '대체공휴일', '2026-10-09': '한글날', '2026-12-25': '크리스마스', '2027-01-01': '신정', '2027-02-06': '설 연휴', '2027-02-07': '설날',
  '2027-02-08': '설 연휴', '2027-02-09': '대체공휴일', '2027-03-01': '삼일절', '2027-05-01': '노동절', '2027-05-03': '대체공휴일', '2027-05-05': '어린이날',
  '2027-05-13': '부처님오신날', '2027-06-06': '현충일', '2027-07-17': '제헌절', '2027-07-19': '대체공휴일', '2027-08-15': '광복절', '2027-08-16': '대체공휴일',
  '2027-09-14': '추석 연휴', '2027-09-15': '추석', '2027-09-16': '추석 연휴', '2027-10-03': '개천절', '2027-10-04': '대체공휴일', '2027-10-09': '한글날',
  '2027-10-11': '대체공휴일', '2027-12-25': '크리스마스', '2027-12-27': '대체공휴일', '2028-01-01': '신정', '2028-01-26': '설 연휴', '2028-01-27': '설날',
  '2028-01-28': '설 연휴', '2028-03-01': '삼일절', '2028-04-12': '총선', '2028-05-01': '노동절', '2028-05-02': '부처님오신날', '2028-05-05': '어린이날',
  '2028-06-06': '현충일', '2028-07-17': '제헌절', '2028-08-15': '광복절', '2028-10-02': '추석 연휴', '2028-10-03': '추석', '2028-10-04': '추석 연휴',
  '2028-10-05': '대체공휴일', '2028-10-09': '한글날', '2028-12-25': '크리스마스', '2029-01-01': '신정', '2029-02-12': '설 연휴', '2029-02-13': '설날',
  '2029-02-14': '설 연휴', '2029-03-01': '삼일절', '2029-05-01': '노동절', '2029-05-05': '어린이날', '2029-05-07': '대체공휴일', '2029-05-20': '부처님오신날',
  '2029-05-21': '대체공휴일', '2029-06-06': '현충일', '2029-07-17': '제헌절', '2029-08-15': '광복절', '2029-09-21': '추석 연휴', '2029-09-22': '추석',
  '2029-09-23': '추석 연휴', '2029-09-24': '대체공휴일', '2029-10-03': '개천절', '2029-10-09': '한글날', '2029-12-25': '크리스마스', '2030-01-01': '신정',
  '2030-02-02': '설 연휴', '2030-02-03': '설날', '2030-02-04': '설 연휴', '2030-02-05': '대체공휴일', '2030-03-01': '삼일절', '2030-05-01': '노동절',
  '2030-05-05': '어린이날', '2030-05-06': '대체공휴일', '2030-05-09': '부처님오신날', '2030-06-06': '현충일', '2030-07-17': '제헌절', '2030-08-15': '광복절',
  '2030-09-11': '추석 연휴', '2030-09-12': '추석', '2030-09-13': '추석 연휴', '2030-10-03': '개천절', '2030-10-09': '한글날', '2030-12-25': '크리스마스'
};
function holidayName(ds) {
  return Object.prototype.hasOwnProperty.call(HOLIDAYS, String(ds || '').trim()) ? HOLIDAYS[String(ds || '').trim()] : '';
}

// ---------------------- date helpers ----------------------
function pad2(n) { return (n < 10 ? '0' : '') + n; }

function dateStr(d) {
  return d.getFullYear() + '-' + pad2(d.getMonth() + 1) + '-' + pad2(d.getDate());
}

function todayStr() { return dateStr(new Date()); }

function parseDateStr(s) {
  const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(s || '').trim());
  if (!m) return null;
  const d = new Date(parseInt(m[1], 10), parseInt(m[2], 10) - 1, parseInt(m[3], 10));
  if (isNaN(d.getTime())) return null;
  return d;
}

function daysBetween(fromStr, toStr) {
  const a = parseDateStr(fromStr);
  const b = parseDateStr(toStr);
  if (!a || !b) return 0;
  return Math.round((b.getTime() - a.getTime()) / 86400000);
}

function color(hex, alpha) {
  return new Color(hex, alpha === undefined ? 1 : alpha);
}

function normalizeHex(value) {
  const s = String(value === null || value === undefined ? '' : value).trim();
  if (!/^#?[0-9a-fA-F]{6}$/.test(s)) return null;
  return '#' + s.replace('#', '').toUpperCase();
}

function colorByKey(key) {
  for (let i = 0; i < EVENT_COLORS.length; i++) {
    if (EVENT_COLORS[i].key === key) return EVENT_COLORS[i];
  }
  return EVENT_COLORS[4];
}

function colorKeyOfHex(hex) {
  const h = normalizeHex(hex);
  if (!h) return 'purple';
  for (let i = 0; i < EVENT_COLORS.length; i++) {
    if (EVENT_COLORS[i].hex.toUpperCase() === h) return EVENT_COLORS[i].key;
  }
  function rgb(x) { return [parseInt(x.substr(1, 2), 16), parseInt(x.substr(3, 2), 16), parseInt(x.substr(5, 2), 16)]; }
  const a = rgb(h);
  let best = 'purple';
  let bestD = Infinity;
  EVENT_COLORS.forEach(function (c) {
    const b = rgb(c.hex);
    const d = Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2);
    if (d < bestD) { bestD = d; best = c.key; }
  });
  return best;
}

function defaultHexForTag(tag) {
  return colorByKey(TAG_DEFAULT_KEY[tag] || 'purple').hex;
}

function normalizeIsoDate(value) {
  const s = String(value === null || value === undefined ? '' : value).trim();
  if (!/^\d{4}-\d{2}-\d{2}$/.test(s)) return null;
  return parseDateStr(s) ? s : null;
}

// "태그|#RRGGBB", "태그|#RRGGBB|YYYY-MM-DD" (v1.5.0 multi-day), "#RRGGBB", palette key, or legacy Korean tag → { tag, hex, key, endDate }
function parseColorTag(raw) {
  const value = String(raw === null || raw === undefined ? '' : raw).trim();
  if (!value) return { tag: '일상', hex: defaultHexForTag('일상'), key: 'purple', endDate: null };
  if (value.indexOf('|') !== -1) {
    const parts = value.split('|');
    const rawTag = parts[0].trim();
    const tag = TAG_DEFAULT_KEY[rawTag] ? rawTag : '일상';
    const hex = normalizeHex(parts[1]) || defaultHexForTag(tag);
    const endDate = parts.length >= 3 ? normalizeIsoDate(parts[2]) : null;
    return { tag: tag, hex: hex, key: colorKeyOfHex(hex), endDate: endDate };
  }
  const bare = normalizeHex(value);
  if (bare) return { tag: '일상', hex: bare, key: colorKeyOfHex(bare), endDate: null };
  const lower = value.toLowerCase();
  for (let i = 0; i < EVENT_COLORS.length; i++) {
    if (EVENT_COLORS[i].key === lower) return { tag: '일상', hex: EVENT_COLORS[i].hex, key: lower, endDate: null };
  }
  if (TAG_DEFAULT_KEY[value]) return { tag: value, hex: defaultHexForTag(value), key: TAG_DEFAULT_KEY[value], endDate: null };
  return { tag: '일상', hex: defaultHexForTag('일상'), key: 'purple', endDate: null };
}

// ---------------- v1.5.0 multi-day event helpers ----------------
function eventEndDate(e) {
  if (!e || !e.date) return (e && e.date) || '';
  const parsed = parseColorTag(e.colorTag);
  return (parsed.endDate && parsed.endDate > e.date) ? parsed.endDate : e.date;
}

function eventSpanDays(e) {
  return Math.max(1, daysBetween(e.date, eventEndDate(e)) + 1);
}

function eventOccursOn(e, ds) {
  return !!e && !!e.date && !!ds && ds >= e.date && ds <= eventEndDate(e);
}

function eventRangeShort(e) {
  const span = eventSpanDays(e);
  if (span <= 1) return '';
  const s = parseDateStr(e.date);
  const en = parseDateStr(eventEndDate(e));
  if (!s || !en) return '';
  return (s.getMonth() + 1) + '/' + s.getDate() + '~' + (en.getMonth() + 1) + '/' + en.getDate();
}

function expandEventsByDate(events) {
  const byDate = {};
  const sorted = (events || []).filter(function (e) { return e && e.date; }).slice().sort(function (a, b) {
    const ak = (a.date || '') + ' ' + (a.time || '') + ' ' + (a.title || '');
    const bk = (b.date || '') + ' ' + (b.time || '') + ' ' + (b.title || '');
    return ak < bk ? -1 : ak > bk ? 1 : 0;
  });
  sorted.forEach(function (e) {
    const start = parseDateStr(e.date);
    if (!start) return;
    const end = parseDateStr(eventEndDate(e)) || start;
    const total = Math.min(366, Math.max(1, Math.round((end.getTime() - start.getTime()) / 86400000) + 1));
    for (let i = 0; i < total; i++) {
      const d = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i);
      const ds = dateStr(d);
      const position = total === 1 ? 'single' : (i === 0 ? 'start' : (i === total - 1 ? 'end' : 'mid'));
      if (!byDate[ds]) byDate[ds] = [];
      byDate[ds].push({ event: e, position: position, spanDays: total });
    }
  });
  return byDate;
}

function pillTextColor(hex) {
  const h = normalizeHex(hex) || defaultHexForTag('일상');
  const r = parseInt(h.substr(1, 2), 16) / 255;
  const g = parseInt(h.substr(3, 2), 16) / 255;
  const b = parseInt(h.substr(5, 2), 16) / 255;
  function ch(c) { return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4); }
  const lum = 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b);
  return (1.05 / (lum + 0.05)) >= 4.0 ? '#FFFFFF' : '#1F1B22';
}

function tagColor(tag) {
  return parseColorTag(tag).hex;
}

// ---------------------- data layer ----------------------
function isConfigured() {
  return !!(CONFIG.SUPABASE_URL && CONFIG.SUPABASE_ANON_KEY && CONFIG.COUPLE_CODE &&
    /^https?:\/\//.test(CONFIG.SUPABASE_URL));
}

function cacheFilePath() {
  const fm = FileManager.local();
  return fm.joinPath(fm.cacheDirectory(), 'chohrhaen_events_cache.json');
}

function loadCache() {
  try {
    const fm = FileManager.local();
    const path = cacheFilePath();
    if (!fm.fileExists(path)) return null;
    const parsed = JSON.parse(fm.readString(path));
    if (!parsed || !Array.isArray(parsed.events)) return null;
    return parsed;
  } catch (e) {
    return null;
  }
}

function saveCache(events) {
  try {
    const fm = FileManager.local();
    fm.writeString(cacheFilePath(), JSON.stringify({ events: events, fetchedAt: Date.now() }));
  } catch (e) {}
}

function eventFromDto(d) {
  return {
    id: String(d.id),
    title: d.title || '',
    date: d.event_date || '',
    time: d.event_time || '',
    colorTag: d.color_tag || '일상',
    memo: d.memo || '',
    author: d.author || '초르',
    updatedAt: Number(d.updated_at) || 0
  };
}

async function fetchEventsFromSupabase() {
  const base = CONFIG.SUPABASE_URL.trim().replace(/\/+$/, '');
  const url = base + '/rest/v1/events?select=*&couple_code=eq.' + encodeURIComponent(CONFIG.COUPLE_CODE) +
    '&deleted=eq.false&order=event_date.asc';
  const req = new Request(url);
  req.method = 'GET';
  req.headers = {
    apikey: CONFIG.SUPABASE_ANON_KEY,
    Authorization: 'Bearer ' + CONFIG.SUPABASE_ANON_KEY
  };
  req.timeoutInterval = 12;
  const data = await req.loadJSON();
  if (!Array.isArray(data)) throw new Error('unexpected response');
  return data.map(eventFromDto);
}

async function loadEvents() {
  if (!isConfigured()) {
    return { events: demoSampleEvents(), configured: false, fromCache: false, error: null };
  }
  try {
    const events = await fetchEventsFromSupabase();
    saveCache(events);
    return { events: events, configured: true, fromCache: false, error: null };
  } catch (e) {
    const cached = loadCache();
    if (cached) {
      return { events: cached.events, configured: true, fromCache: true, error: null };
    }
    return { events: [], configured: true, fromCache: false, error: String(e && e.message ? e.message : e) };
  }
}

function demoSampleEvents() {
  const today = todayStr();
  const d = parseDateStr(today);
  function plus(days) {
    return dateStr(new Date(d.getFullYear(), d.getMonth(), d.getDate() + days));
  }
  return [
    { id: 'demo_1', title: '우리 일기장 시작 ♥', date: today, time: '', colorTag: '일상', memo: '', author: '초르', updatedAt: 0 },
    { id: 'demo_2', title: '크리스마스 데이트', date: plus(2), time: '18:00', colorTag: '데이트', memo: '', author: '핸', updatedAt: 0 },
    { id: 'demo_3', title: '우리끼리 여행 ✈️', date: plus(9), time: '09:00', colorTag: '여행', memo: '', author: '초르', updatedAt: 0 },
    { id: 'demo_4', title: '기념일 저녁 식사', date: plus(16), time: '19:00', colorTag: '기념일', memo: '', author: '핸', updatedAt: 0 }
  ];
}

function upcomingEvents(events) {
  const today = todayStr();
  return events
    .filter(function (e) { return e.date && eventEndDate(e) >= today; })
    .sort(function (a, b) {
      const ak = (a.date || '') + ' ' + (a.time || '');
      const bk = (b.date || '') + ' ' + (b.time || '');
      return ak < bk ? -1 : ak > bk ? 1 : 0;
    });
}

// v1.5.0: includes every day a multi-day event covers (start ~ end)
function eventsForDate(events, dateStrVal) {
  return events
    .filter(function (e) { return eventOccursOn(e, dateStrVal); })
    .sort(function (a, b) {
      const at = (a.date || '') + ' ' + (a.time || '');
      const bt = (b.date || '') + ' ' + (b.time || '');
      return at < bt ? -1 : at > bt ? 1 : 0;
    });
}

// ---------------------- widget building blocks ----------------------
function addCard(widget, padding) {
  const card = widget.addStack();
  card.layoutVertically();
  card.backgroundColor = color(COLORS.cardBg);
  card.cornerRadius = 18;
  card.setPadding(padding, padding, padding, padding);
  card.spacing = 2;
  return card;
}

function addHeader(parent, year, month, compact) {
  const row = parent.addStack();
  row.layoutHorizontally();
  row.centerAlignContent();
  const title = row.addText('♡ ' + year + '년 ' + (month + 1) + '월');
  title.font = Font.boldSystemFont(fs(compact ? 12 : 15));
  title.textColor = color(COLORS.rose);
  row.addSpacer();
  const label = row.addText('초르핸일기장♥');
  label.font = Font.systemFont(fs(compact ? 8 : 9));
  label.textColor = color(COLORS.pinkPastel);
  return row;
}

function addWeekdayRow(parent, cellW, fontSize) {
  const row = parent.addStack();
  row.layoutHorizontally();
  row.addSpacer();
  for (let i = 0; i < 7; i++) {
    const cell = row.addStack();
    cell.size = new Size(cellW, fontSize + 4);
    cell.layoutHorizontally();
    cell.centerAlignContent();
    cell.addSpacer();
    const t = cell.addText(WEEKDAYS[i]);
    t.font = Font.boldSystemFont(fs(fontSize));
    t.textColor = color(i === 0 ? COLORS.sunday : (i === 6 ? COLORS.saturday : COLORS.textSoft));
    cell.addSpacer();
  }
  row.addSpacer();
  return row;
}

function addDayCell(row, opts) {
  const cell = row.addStack();
  cell.layoutVertically();
  cell.size = new Size(opts.cellW, opts.cellH);
  cell.centerAlignContent();
  cell.spacing = 1;

  const scaledFont = fs(opts.fontSize);
  const pillHeight = Math.min(opts.cellH, scaledFont + 5);
  const pill = cell.addStack();
  pill.layoutHorizontally();
  pill.centerAlignContent();
  pill.size = new Size(opts.cellW, pillHeight);
  pill.cornerRadius = Math.round(pillHeight / 2);
  pill.backgroundColor = opts.isToday ? color(COLORS.todayBg) : color(COLORS.pillIdle, 0);
  pill.addSpacer();
  const dayText = pill.addText(String(opts.dayNum));
  dayText.font = opts.isToday ? Font.boldSystemFont(scaledFont) : Font.systemFont(scaledFont);
  if (opts.isToday) {
    dayText.textColor = color(COLORS.todayText);
  } else if (opts.isDim) {
    dayText.textColor = color(COLORS.textLight);
  } else if (opts.holiday) {
    dayText.textColor = color(COLORS.holiday);
  } else if (opts.dow === 0) {
    dayText.textColor = color(COLORS.sunday);
  } else if (opts.dow === 6) {
    dayText.textColor = color(COLORS.saturday);
  } else {
    dayText.textColor = color(COLORS.textDark);
  }
  pill.addSpacer();

  if (opts.showDots) {
    const dots = cell.addStack();
    dots.layoutHorizontally();
    dots.centerAlignContent();
    dots.spacing = 2;
    dots.addSpacer();
    const count = Math.min(3, opts.dotColors.length);
    for (let i = 0; i < count; i++) {
      const dot = dots.addStack();
      dot.size = new Size(3.5, 3.5);
      dot.cornerRadius = 2;
      dot.backgroundColor = color(opts.dotColors[i]);
    }
    dots.addSpacer();
  }
}

function addEventPill(cell, cellW, occ, muted) {
  const ev = occ.event;
  const parsed = parseColorTag(ev.colorTag);
  const pillH = Math.max(9, fs(7) + 4);
  const isSpan = occ.position !== 'single';
  const pill = cell.addStack();
  pill.layoutHorizontally();
  pill.centerAlignContent();
  // v1.5.0: multi-day bars span the full cell width so they touch across days; middle days are square
  pill.size = new Size(isSpan ? cellW : Math.max(10, cellW - 2), pillH);
  pill.cornerRadius = isSpan ? (occ.position === 'mid' ? 0 : 3) : 3;
  pill.backgroundColor = color(parsed.hex, muted ? 0.62 : 1);
  pill.addSpacer(isSpan ? 1 : 2);
  const label = pill.addText(ev.title);
  label.font = Font.boldSystemFont(fs(6.5));
  label.textColor = color(pillTextColor(parsed.hex));
  label.lineLimit = 1;
  label.minimumScaleFactor = 0.7;
  pill.addSpacer(isSpan ? 1 : 2);
}

function addMorePill(cell, cellW, count) {
  const pillH = Math.max(9, fs(7) + 4);
  const pill = cell.addStack();
  pill.layoutHorizontally();
  pill.centerAlignContent();
  pill.size = new Size(Math.max(10, cellW - 2), pillH);
  pill.cornerRadius = 3;
  pill.backgroundColor = color('#6E787F');
  pill.addSpacer(2);
  const label = pill.addText('+' + count);
  label.font = Font.boldSystemFont(fs(6.5));
  label.textColor = color('#FFFFFF');
  label.lineLimit = 1;
  pill.addSpacer(2);
}

function addDayCellWithPills(row, opts) {
  const cell = row.addStack();
  cell.layoutVertically();
  cell.size = new Size(opts.cellW, opts.cellH);
  cell.spacing = 1;

  // Day number (today highlighted as a filled circle)
  const numSize = Math.max(13, fs(opts.fontSize) + 3);
  const numWrap = cell.addStack();
  numWrap.layoutHorizontally();
  numWrap.centerAlignContent();
  numWrap.addSpacer();
  const numStack = numWrap.addStack();
  numStack.layoutHorizontally();
  numStack.centerAlignContent();
  numStack.size = new Size(numSize, numSize);
  numStack.cornerRadius = numSize / 2;
  if (opts.isToday) numStack.backgroundColor = color(COLORS.todayBg);
  numStack.addSpacer();
  const dayText = numStack.addText(String(opts.dayNum));
  const dayBold = opts.isToday || !!opts.holiday;
  dayText.font = dayBold ? Font.boldSystemFont(fs(opts.fontSize)) : Font.systemFont(fs(opts.fontSize));
  if (opts.isToday) {
    dayText.textColor = color(COLORS.todayText);
  } else if (opts.isDim) {
    dayText.textColor = color(COLORS.textLight);
  } else if (opts.holiday) {
    dayText.textColor = color(COLORS.holiday);
  } else if (opts.dow === 0) {
    dayText.textColor = color(COLORS.sunday);
  } else if (opts.dow === 6) {
    dayText.textColor = color(COLORS.saturday);
  } else {
    dayText.textColor = color(COLORS.textDark);
  }
  numStack.addSpacer();
  // v1.3.0: 날짜 옆에 공휴일 짧은 이름 (예: 25 크리스마스) — 알약과 겹치지 않게 같은 줄에 표시
  if (opts.holiday) {
    numWrap.addSpacer(1);
    const holText = numWrap.addText(opts.holiday);
    holText.font = Font.boldSystemFont(fs(5.5));
    holText.textColor = color(opts.isDim ? COLORS.textLight : COLORS.holiday);
    holText.lineLimit = 1;
    holText.minimumScaleFactor = 0.55;
  }
  numWrap.addSpacer();

  // Up to 2 colored pill bars with the event title (3+ → first title + "+N")
  const evs = opts.occurrences || [];
  if (evs.length > 0) {
    addEventPill(cell, opts.cellW, evs[0], opts.isDim);
    if (evs.length === 2) {
      addEventPill(cell, opts.cellW, evs[1], opts.isDim);
    } else if (evs.length > 2) {
      addMorePill(cell, opts.cellW, evs.length - 1);
    }
  }
}

function addMonthGrid(parent, year, month, eventsByDate, opts) {
  const first = new Date(year, month, 1);
  const startOffset = first.getDay();
  const today = todayStr();
  for (let week = 0; week < 6; week++) {
    const row = parent.addStack();
    row.layoutHorizontally();
    row.addSpacer();
    for (let dow = 0; dow < 7; dow++) {
      const cellIndex = week * 7 + dow;
      const d = new Date(year, month, 1 - startOffset + cellIndex);
      const ds = dateStr(d);
      const dim = d.getMonth() !== month || d.getFullYear() !== year;
      // v1.5.0: eventsByDate holds DayOccurrence items ({ event, position, spanDays })
      const dayOccurrences = eventsByDate[ds] || [];
      const hol = holidayName(ds);
      if (opts.showPills) {
        addDayCellWithPills(row, {
          dayNum: d.getDate(),
          isToday: ds === today,
          isDim: dim,
          dow: d.getDay(),
          holiday: hol,
          occurrences: dayOccurrences,
          cellW: opts.cellW,
          cellH: opts.cellH,
          fontSize: opts.fontSize
        });
      } else {
        const dotColors = dayOccurrences.slice(0, 3).map(function (o) { return tagColor(o.event.colorTag); });
        addDayCell(row, {
          dayNum: d.getDate(),
          isToday: ds === today,
          isDim: dim,
          dow: d.getDay(),
          holiday: hol,
          dotColors: dotColors,
          cellW: opts.cellW,
          cellH: opts.cellH,
          fontSize: opts.fontSize,
          showDots: opts.showDots
        });
      }
    }
    row.addSpacer();
  }
}

function addUpcomingList(parent, events, maxCount, headerText, compact) {
  if (headerText) {
    const title = parent.addText(headerText);
    title.font = Font.boldSystemFont(fs(compact ? 9 : 10));
    title.textColor = color(COLORS.rose);
    parent.addSpacer(3);
  }
  if (!events.length) {
    const empty = parent.addText('다가오는 일정이 없어요 ♥');
    empty.font = Font.systemFont(fs(compact ? 9 : 10));
    empty.textColor = color(COLORS.textSoft);
    return;
  }
  const today = todayStr();
  const shown = Math.min(maxCount, events.length);
  for (let i = 0; i < shown; i++) {
    const e = events[i];
    const row = parent.addStack();
    row.layoutHorizontally();
    row.centerAlignContent();
    row.spacing = 4;

    const dot = row.addStack();
    dot.size = new Size(6, 6);
    dot.cornerRadius = 3;
    dot.backgroundColor = color(tagColor(e.colorTag));

    const diff = daysBetween(today, e.date);
    let dayLabel;
    if (diff <= 0) dayLabel = '오늘';
    else if (diff === 1) dayLabel = '내일';
    else {
      const ed = parseDateStr(e.date);
      dayLabel = ed ? ((ed.getMonth() + 1) + '/' + ed.getDate()) : e.date;
    }
    const labelText = row.addText(dayLabel);
    labelText.font = Font.boldSystemFont(fs(compact ? 8.5 : 9.5));
    labelText.textColor = color(tagColor(e.colorTag));
    labelText.lineLimit = 1;

    const rangeShort = eventRangeShort(e);
    const titleText = row.addText(e.title + (e.time ? ' · ' + e.time : '') + (rangeShort ? ' · ' + rangeShort : ''));
    titleText.font = Font.systemFont(fs(compact ? 9.5 : 10.5));
    titleText.textColor = color(COLORS.textDark);
    titleText.lineLimit = 1;
    titleText.minimumScaleFactor = 0.7;

    if (i < shown - 1) parent.addSpacer(3);
  }
}

function addStatusNote(widget, info) {
  if (info.configured && !info.fromCache && !info.error) return;
  let text;
  if (!info.configured) {
    text = '⚙️ Scriptable CONFIG에 Supabase 정보를 입력해 주세요 ♥';
  } else if (info.fromCache) {
    text = '오프라인 캐시로 표시 중 ♥';
  } else {
    text = '일정을 불러오지 못했어요 ㅠㅠ';
  }
  const note = widget.addText(text);
  note.font = Font.systemFont(fs(8));
  note.textColor = color(COLORS.rose);
  note.lineLimit = 1;
  note.minimumScaleFactor = 0.7;
}

// ---------------------- widget layouts ----------------------
function buildLargeWidget(events, info) {
  const widget = new ListWidget();
  widget.backgroundColor = color(COLORS.creamBg);
  if (CONFIG.PWA_URL) widget.url = CONFIG.PWA_URL;
  widget.setPadding(10, 10, 10, 10);

  const card = addCard(widget, 8);
  const now = new Date();
  addHeader(card, now.getFullYear(), now.getMonth(), false);
  card.addSpacer(2);

  const byDate = expandEventsByDate(events);

  addWeekdayRow(card, 40, 9);
  addMonthGrid(card, now.getFullYear(), now.getMonth(), byDate, {
    cellW: 40, cellH: 34, fontSize: 10, showDots: false, showPills: true
  });
  card.addSpacer(4);
  addUpcomingList(card, upcomingEvents(events), 2, '다가오는 일정 ♥', false);

  if (!info.configured || info.fromCache || info.error) {
    widget.addSpacer(3);
    addStatusNote(widget, info);
  }
  return widget;
}

function buildMediumWidget(events, info) {
  const widget = new ListWidget();
  widget.backgroundColor = color(COLORS.creamBg);
  if (CONFIG.PWA_URL) widget.url = CONFIG.PWA_URL;
  widget.setPadding(10, 10, 10, 10);

  const card = addCard(widget, 8);
  const now = new Date();
  addHeader(card, now.getFullYear(), now.getMonth(), true);
  card.addSpacer(3);

  const body = card.addStack();
  body.layoutHorizontally();
  body.topAlignContent();

  // Left: mini month calendar
  const left = body.addStack();
  left.layoutVertically();
  left.spacing = 1;
  const byDate = expandEventsByDate(events);
  addWeekdayRow(left, 19, 8);
  addMonthGrid(left, now.getFullYear(), now.getMonth(), byDate, {
    cellW: 19, cellH: 16, fontSize: 9, showDots: true
  });

  body.addSpacer(8);

  // Right: today + upcoming events
  const right = body.addStack();
  right.layoutVertically();
  right.spacing = 2;
  addUpcomingList(right, upcomingEvents(events), 4, '오늘 · 다가오는 일정 ♥', true);

  if (!info.configured || info.fromCache || info.error) {
    widget.addSpacer(2);
    addStatusNote(widget, info);
  }
  return widget;
}

function buildSmallWidget(events, info) {
  const widget = new ListWidget();
  widget.backgroundColor = color(COLORS.creamBg);
  if (CONFIG.PWA_URL) widget.url = CONFIG.PWA_URL;
  widget.setPadding(8, 8, 8, 8);

  const card = addCard(widget, 8);
  card.spacing = 2;
  const now = new Date();
  const today = todayStr();
  const title = card.addText('♡ ' + now.getFullYear() + '년 ' + (now.getMonth() + 1) + '월');
  title.font = Font.boldSystemFont(fs(11));
  title.textColor = color(COLORS.rose);

  const dayNames = ['일', '월', '화', '수', '목', '금', '토'];
  const todayHol = holidayName(today);
  const todayLabel = card.addText('오늘 ' + (now.getMonth() + 1) + '월 ' + now.getDate() + '일 (' + dayNames[now.getDay()] + ')' + (todayHol ? ' · ' + todayHol : ''));
  todayLabel.font = Font.systemFont(fs(8.5));
  todayLabel.textColor = color(COLORS.textSoft);
  card.addSpacer(3);

  const todays = eventsForDate(events, today);
  if (todays.length) {
    for (let i = 0; i < Math.min(2, todays.length); i++) {
      const e = todays[i];
      const row = card.addStack();
      row.layoutHorizontally();
      row.centerAlignContent();
      row.spacing = 4;
      const dot = row.addStack();
      dot.size = new Size(6, 6);
      dot.cornerRadius = 3;
      dot.backgroundColor = color(tagColor(e.colorTag));
      const t = row.addText((e.time ? e.time + ' ' : '') + e.title);
      t.font = Font.systemFont(fs(9.5));
      t.textColor = color(COLORS.textDark);
      t.lineLimit = 1;
      t.minimumScaleFactor = 0.7;
      card.addSpacer(2);
    }
  } else {
    const next = upcomingEvents(events)[0];
    if (next) {
      const diff = daysBetween(today, next.date);
      const dLabel = diff <= 0 ? 'D-DAY' : ('D-' + diff);
      const dText = card.addText(dLabel);
      dText.font = Font.boldSystemFont(fs(18));
      dText.textColor = color(tagColor(next.colorTag));
      const nText = card.addText(next.title);
      nText.font = Font.boldSystemFont(fs(10));
      nText.textColor = color(COLORS.textDark);
      nText.lineLimit = 2;
      nText.minimumScaleFactor = 0.7;
    } else {
      const none = card.addText('다가오는 일정이 없어요 ♥');
      none.font = Font.systemFont(fs(9));
      none.textColor = color(COLORS.textSoft);
    }
  }

  card.addSpacer();
  if (!info.configured || info.fromCache || info.error) {
    const note = card.addText(!info.configured ? '⚙️ CONFIG 입력 필요' : (info.fromCache ? '오프라인 캐시 ♥' : '불러오기 실패 ㅠㅠ'));
    note.font = Font.systemFont(fs(7.5));
    note.textColor = color(COLORS.rose);
    note.lineLimit = 1;
  } else if (CONFIG.PWA_URL) {
    const hint = card.addText('탭해서 앱 열기 ♥');
    hint.font = Font.systemFont(fs(7.5));
    hint.textColor = color(COLORS.pinkPastel);
  }
  return widget;
}

// ---------------------- main ----------------------
async function main() {
  COLORS = resolvePalette();
  const info = await loadEvents();
  const family = (typeof config !== 'undefined' && config.widgetFamily) ? config.widgetFamily : 'large';
  let widget;
  if (family === 'small') {
    widget = buildSmallWidget(info.events, info);
  } else if (family === 'medium') {
    widget = buildMediumWidget(info.events, info);
  } else {
    widget = buildLargeWidget(info.events, info);
  }
  widget.refreshAfterDate = new Date(Date.now() + 15 * 60 * 1000);

  if (typeof config !== 'undefined' && config.runsInWidget) {
    Script.setWidget(widget);
  } else {
    if (family === 'small') await widget.presentSmall();
    else if (family === 'medium') await widget.presentMedium();
    else await widget.presentLarge();
  }
  Script.complete();
}

main().catch(function (e) {
  try {
    try { COLORS = resolvePalette(); } catch (err2) {}
    const w = new ListWidget();
    w.backgroundColor = color(COLORS.creamBg);
    const t = w.addText('초르핸일기장♥\n잠시 후 다시 시도해 주세요 ㅠㅠ\n' + String(e));
    t.font = Font.systemFont(fs(11));
    t.textColor = color(COLORS.rose);
    if (typeof config !== 'undefined' && config.runsInWidget) {
      Script.setWidget(w);
    } else {
      w.presentMedium();
    }
  } catch (err) {}
  Script.complete();
});
