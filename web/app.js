/* ============================================================
   초르핸일기장♥ PWA
   - Same Supabase tables as the Android app: events / memos / photos
   - Same DTO field names (couple_code, event_date, event_time, color_tag, items_json, ...)
   - Same Realtime WebSocket protocol (Phoenix v1.0.0, realtime:public:<table>)
   - Offline-first: localStorage cache; photos compressed on canvas (max 1280px, JPEG 0.8)
   ============================================================ */
(function () {
  'use strict';

  var STORAGE_DATA = 'chohrhaen_data_v1';
  var STORAGE_SETTINGS = 'chohrhaen_settings_v1';
  var SAMPLE_PREFIX = 'sample_';
  var AUTHOR_NAMES = ['초르', '핸'];
  var COLOR_TAGS = ['데이트', '기념일', '여행', '병원', '일상'];
  var TABLES = ['events', 'memos', 'photos'];
  var DEFAULT_COUPLE = 'chohrhaen';
  var MAX_DIMENSION = 1280;
  var JPEG_QUALITY = 0.8;

  var TAG_COLORS = {
    '데이트': ['#FF8FB1', '#FFE4EC', '💕'],
    '기념일': ['#F06292', '#FFD6E2', '🎀'],
    '여행': ['#5FB7D4', '#E0F3FA', '✈️'],
    '병원': ['#5FAF7B', '#E3F4E8', '🏥'],
    '일상': ['#9B7EDE', '#EFE8FF', '🌸']
  };

  // 8 selectable event pill colors (same as Android ColorPalette.EVENT_COLORS — white text contrast >= 4.5)
  var EVENT_COLORS = [
    { key: 'green', label: '초록', hex: '#208658' },
    { key: 'pink', label: '핑크', hex: '#D8356C' },
    { key: 'coral', label: '코랄', hex: '#D04549' },
    { key: 'blue', label: '파랑', hex: '#2C77CF' },
    { key: 'purple', label: '보라', hex: '#815DE5' },
    { key: 'orange', label: '주황', hex: '#B05D14' },
    { key: 'teal', label: '민트', hex: '#298281' },
    { key: 'gray', label: '회색', hex: '#6E787F' }
  ];
  var TAG_DEFAULT_KEY = { '데이트': 'pink', '기념일': 'coral', '여행': 'blue', '병원': 'green', '일상': 'purple' };
  var SPLASH_PHOTO_KEY = 'chohrhaen_splash_photo_v1';
  var BG_PHOTO_KEY = 'chohrhaen_bg_photo_v1';
  // v1.4.0: 미니 커플 사진 (최대 3장 · 이 기기의 localStorage 에만 비공개 보관)
  var MINI_PHOTO_KEYS = ['chohrhaen_mini_photo_v1_1', 'chohrhaen_mini_photo_v1_2', 'chohrhaen_mini_photo_v1_3'];
  var MINI_VISIBLE_KEY = 'chohrhaen_mini_visible_v1';
  var MINI_GALLERY_FALLBACK_KEY = 'chohrhaen_mini_gallery_fallback_v1';
  var DDAY_TITLE = '__DDAY__';
  var DDAY_EMOJIS = ['♥', '💍', '🎂', '✈️', '🎉', '🌸'];
  var SETTINGS_PAGES = ['main', 'nickname', 'supabase', 'dday', 'home', 'splash', 'background', 'miniphoto', 'about'];
  var APP_VERSION = '1.5.0';

  var state = {
    settings: loadSettings(),
    data: loadData(),
    tab: 'calendar',
    calYear: new Date().getFullYear(),
    calMonth: new Date().getMonth(),
    selectedDate: todayStr(),
    localPhotoUrls: {},
    pendingPhotoBlobs: {},
    realtimeStatus: 'disconnected',
    syncMessage: '',
    syncing: false,
    supabaseExpanded: true,
    todayBannerDismissed: false,
    settingsPage: 'main',
    miniPhotoTargetSlot: 1
  };

  var realtime = {
    ws: null,
    shouldRun: false,
    reconnectAttempt: 0,
    reconnectTimer: null,
    heartbeatTimer: null
  };

  var toastTimer = null;
  var syncDebounceTimer = null;
  var syncTail = Promise.resolve();
  var syncQueued = false;
  var splashTimer = null;

  /* ---------------- tiny utils ---------------- */
  function byId(id) { return document.getElementById(id); }

  function pad2(n) { return (n < 10 ? '0' : '') + n; }

  function uid() {
    try {
      if (window.crypto && typeof window.crypto.randomUUID === 'function') return window.crypto.randomUUID();
    } catch (e) {}
    return 'p-' + Date.now().toString(36) + '-' + Math.random().toString(36).slice(2, 10) + '-' + Math.random().toString(36).slice(2, 10);
  }

  function esc(value) {
    return String(value === null || value === undefined ? '' : value)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function isSample(id) { return String(id || '').indexOf(SAMPLE_PREFIX) === 0; }

  function dateToStr(d) {
    return d.getFullYear() + '-' + pad2(d.getMonth() + 1) + '-' + pad2(d.getDate());
  }

  function todayStr() { return dateToStr(new Date()); }

  function parseDateStr(value) {
    var m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(String(value || '').trim());
    if (!m) return null;
    var y = parseInt(m[1], 10);
    var mo = parseInt(m[2], 10);
    var da = parseInt(m[3], 10);
    var d = new Date(y, mo - 1, da);
    if (d.getFullYear() !== y || d.getMonth() !== mo - 1 || d.getDate() !== da) return null;
    return d;
  }

  function weekdayKo(dateStr) {
    var d = parseDateStr(dateStr);
    if (!d) return '';
    return ['일', '월', '화', '수', '목', '금', '토'][d.getDay()] + '요일';
  }

  function daysBetween(fromStr, toStr) {
    var a = parseDateStr(fromStr);
    var b = parseDateStr(toStr);
    if (!a || !b) return 0;
    return Math.round((b.getTime() - a.getTime()) / 86400000);
  }

  function addDaysStr(dateStr, days) {
    var d = parseDateStr(dateStr);
    if (!d) return dateStr;
    return dateToStr(new Date(d.getFullYear(), d.getMonth(), d.getDate() + Number(days || 0)));
  }

  function fmtTimestamp(ms) {
    if (!ms) return '';
    var d = new Date(Number(ms));
    if (isNaN(d.getTime())) return '';
    return (d.getMonth() + 1) + '월 ' + d.getDate() + '일 ' + pad2(d.getHours()) + ':' + pad2(d.getMinutes());
  }

  function fmtDateKo(dateStr) {
    var d = parseDateStr(dateStr);
    if (!d) return String(dateStr || '');
    return d.getFullYear() + '년 ' + (d.getMonth() + 1) + '월 ' + d.getDate() + '일 (' + weekdayKo(dateStr) + ')';
  }

  function tagColor(tag) { var t = parseColorTag(tag).tag; return (TAG_COLORS[t] || TAG_COLORS['일상'])[0]; }
  function tagBg(tag) { var t = parseColorTag(tag).tag; return (TAG_COLORS[t] || TAG_COLORS['일상'])[1]; }
  function tagEmoji(tag) { var t = parseColorTag(tag).tag; return (TAG_COLORS[t] || TAG_COLORS['일상'])[2]; }

  /* ---------------- event color tags (color_tag column, zero SQL migration) ---------------- */
  function normalizeHex(value) {
    var s = String(value || '').trim();
    if (!/^#?[0-9a-fA-F]{6}$/.test(s)) return null;
    return '#' + s.replace('#', '').toUpperCase();
  }

  function colorByKey(key) {
    for (var i = 0; i < EVENT_COLORS.length; i++) {
      if (EVENT_COLORS[i].key === key) return EVENT_COLORS[i];
    }
    return EVENT_COLORS[4];
  }

  function colorKeyOfHex(hex) {
    var h = normalizeHex(hex);
    if (!h) return 'purple';
    for (var i = 0; i < EVENT_COLORS.length; i++) {
      if (EVENT_COLORS[i].hex.toUpperCase() === h) return EVENT_COLORS[i].key;
    }
    function rgb(x) { return [parseInt(x.substr(1, 2), 16), parseInt(x.substr(3, 2), 16), parseInt(x.substr(5, 2), 16)]; }
    var a = rgb(h);
    var best = 'purple';
    var bestD = Infinity;
    EVENT_COLORS.forEach(function (c) {
      var b = rgb(c.hex);
      var d = Math.pow(a[0] - b[0], 2) + Math.pow(a[1] - b[1], 2) + Math.pow(a[2] - b[2], 2);
      if (d < bestD) { bestD = d; best = c.key; }
    });
    return best;
  }

  function defaultHexForTag(tag) {
    return colorByKey(TAG_DEFAULT_KEY[tag] || 'purple').hex;
  }

  // "태그|#RRGGBB", "태그|#RRGGBB|YYYY-MM-DD" (v1.5.0 multi-day), "#RRGGBB", palette key, or legacy Korean tag → { tag, hex, key, endDate }
  function normalizeIsoDate(value) {
    var s = String(value === null || value === undefined ? '' : value).trim();
    if (!/^\d{4}-\d{2}-\d{2}$/.test(s)) return null;
    return parseDateStr(s) ? s : null;
  }

  function parseColorTag(raw) {
    var value = String(raw === null || raw === undefined ? '' : raw).trim();
    if (!value) return { tag: '일상', hex: defaultHexForTag('일상'), key: 'purple', endDate: null };
    if (value.indexOf('|') !== -1) {
      var parts = value.split('|');
      var rawTag = parts[0].trim();
      var tag = TAG_DEFAULT_KEY[rawTag] ? rawTag : '일상';
      var hex = normalizeHex(parts[1]) || defaultHexForTag(tag);
      var endDate = parts.length >= 3 ? normalizeIsoDate(parts[2]) : null;
      return { tag: tag, hex: hex, key: colorKeyOfHex(hex), endDate: endDate };
    }
    var bare = normalizeHex(value);
    if (bare) return { tag: '일상', hex: bare, key: colorKeyOfHex(bare), endDate: null };
    var lower = value.toLowerCase();
    for (var i = 0; i < EVENT_COLORS.length; i++) {
      if (EVENT_COLORS[i].key === lower) return { tag: '일상', hex: EVENT_COLORS[i].hex, key: lower, endDate: null };
    }
    if (TAG_DEFAULT_KEY[value]) return { tag: value, hex: defaultHexForTag(value), key: TAG_DEFAULT_KEY[value], endDate: null };
    return { tag: '일상', hex: defaultHexForTag('일상'), key: 'purple', endDate: null };
  }

  function encodeColorTag(tag, hex, endDate) {
    var t = TAG_DEFAULT_KEY[tag] ? tag : '일상';
    var base = t + '|' + (normalizeHex(hex) || defaultHexForTag('일상'));
    var end = normalizeIsoDate(endDate);
    return end ? (base + '|' + end) : base;
  }

  /* ---------------- v1.5.0 multi-day event helpers ---------------- */
  function eventEndDate(e) {
    if (!e || !e.date) return (e && e.date) || '';
    var end = parseColorTag(e.colorTag).endDate;
    return (end && end > e.date) ? end : e.date;
  }

  function eventSpanDays(e) {
    var end = eventEndDate(e);
    return Math.max(1, daysBetween(e.date, end) + 1);
  }

  function eventOccursOn(e, ds) {
    return !!e && !e.deleted && !!e.date && !!ds && ds >= e.date && ds <= eventEndDate(e);
  }

  // "1/21 ~ 1/24 (4일)" for multi-day events, '' for single-day events
  function eventRangeLabel(e) {
    var span = eventSpanDays(e);
    if (span <= 1) return '';
    var s = parseDateStr(e.date);
    var en = parseDateStr(eventEndDate(e));
    if (!s || !en) return '';
    return (s.getMonth() + 1) + '/' + s.getDate() + ' ~ ' + (en.getMonth() + 1) + '/' + en.getDate() + ' (' + span + '일)';
  }

  // "4일간 일정 (01.21 ~ 01.24)" cute editor summary badge
  function eventSpanSummary(startStr, endStr) {
    var s = parseDateStr(startStr);
    var en = parseDateStr(endStr);
    if (!s || !en) return '';
    var span = daysBetween(startStr, endStr) + 1;
    if (span <= 1) return '';
    return span + '일간 일정 (' + pad2(s.getMonth() + 1) + '.' + pad2(s.getDate()) + ' ~ ' + pad2(en.getMonth() + 1) + '.' + pad2(en.getDate()) + ')';
  }

  // Expands each event across every day from start through end (max 366 days safety cap).
  // Ordering follows (start date, time, title) so multi-day bars keep a stable lane.
  function expandEventsByDate(events) {
    var byDate = {};
    var sorted = sortEvents((events || []).filter(function (e) { return !e.deleted && e.date; }));
    sorted.forEach(function (e) {
      var start = parseDateStr(e.date);
      if (!start) return;
      var end = parseDateStr(eventEndDate(e)) || start;
      var total = Math.min(366, Math.max(1, Math.round((end.getTime() - start.getTime()) / 86400000) + 1));
      for (var i = 0; i < total; i++) {
        var d = new Date(start.getFullYear(), start.getMonth(), start.getDate() + i);
        var ds = dateToStr(d);
        var position = total === 1 ? 'single' : (i === 0 ? 'start' : (i === total - 1 ? 'end' : 'mid'));
        if (!byDate[ds]) byDate[ds] = [];
        byDate[ds].push({ event: e, position: position, spanDays: total });
      }
    });
    return byDate;
  }

  function pillHex(raw) { return parseColorTag(raw).hex; }

  function pillTextColor(hex) {
    var h = normalizeHex(hex) || defaultHexForTag('일상');
    var r = parseInt(h.substr(1, 2), 16) / 255;
    var g = parseInt(h.substr(3, 2), 16) / 255;
    var b = parseInt(h.substr(5, 2), 16) / 255;
    function ch(c) { return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4); }
    var lum = 0.2126 * ch(r) + 0.7152 * ch(g) + 0.0722 * ch(b);
    return (1.05 / (lum + 0.05)) >= 4.0 ? '#FFFFFF' : '#1F1B22';
  }

  function showToast(message) {
    var el = byId('toast');
    if (!el) return;
    el.textContent = message;
    el.classList.remove('hidden');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(function () { el.classList.add('hidden'); }, 2400);
  }

  /* ---------------- v1.3.0: holidays · D-Day · background photo helpers ---------------- */
  function holidayName(dateStr) {
    try {
      if (typeof window.chohrhaenHolidayName === 'function') return window.chohrhaenHolidayName(dateStr) || '';
      var map = window.CHOHRHAEN_HOLIDAYS || {};
      return map[String(dateStr || '').trim()] || '';
    } catch (e) { return ''; }
  }

  function isDdayMemo(m) { return !!m && m.title === DDAY_TITLE; }

  function parseDdayMemo(m) {
    if (!isDdayMemo(m)) return null;
    try {
      var rec = JSON.parse(m.body || '{}');
      if (!rec || !rec.label || !rec.date) return null;
      return {
        id: m.id, label: String(rec.label), date: String(rec.date),
        mode: rec.mode === 'until' ? 'until' : 'since',
        emoji: rec.emoji ? String(rec.emoji) : '♥'
      };
    } catch (e) { return null; }
  }

  function listDdays() {
    return state.data.memos
      .filter(function (m) { return !m.deleted && isDdayMemo(m); })
      .map(parseDdayMemo)
      .filter(function (r) { return !!r; })
      .sort(function (a, b) {
        var am = a.mode === 'since' ? 0 : 1;
        var bm = b.mode === 'since' ? 0 : 1;
        if (am !== bm) return am - bm;
        return a.date < b.date ? -1 : a.date > b.date ? 1 : 0;
      });
  }

  function ddayBadge(rec) {
    if (!rec || !parseDateStr(rec.date)) return '';
    var diff = daysBetween(todayStr(), rec.date);
    if (rec.mode === 'until') {
      if (diff === 0) return 'D-DAY';
      return diff > 0 ? ('D-' + diff) : ('D+' + (-diff));
    }
    return diff > 0 ? ('D-' + diff) : ('+' + (-diff + 1) + '일');
  }

  function saveDday(originalId, rec) {
    var id = originalId || ('dday-' + uid());
    saveMemo(originalId || null, {
      id: id,
      title: DDAY_TITLE,
      body: JSON.stringify({ label: rec.label, date: rec.date, mode: rec.mode, emoji: rec.emoji || '♥' }),
      items: [],
      checklistMode: false,
      pinned: false,
      author: state.settings.myNickname || '초르'
    });
  }

  function supabaseConfigured() {
    var s = state.settings;
    return !!(s.supabaseUrl && s.supabaseAnonKey && s.coupleCode && /^https?:\/\//.test(s.supabaseUrl));
  }

  /* ---------------- v1.3.0: in-app background photo (device-private) ---------------- */
  function loadBgPhoto() {
    try { return localStorage.getItem(BG_PHOTO_KEY) || ''; } catch (e) { return ''; }
  }
  function saveBgPhoto(dataUrl) {
    try { localStorage.setItem(BG_PHOTO_KEY, dataUrl); return true; } catch (e) { return false; }
  }
  function removeBgPhoto() {
    try { localStorage.removeItem(BG_PHOTO_KEY); } catch (e) {}
  }
  function bgOverlayAlpha(mode) {
    if (mode === 'soft') return 0.84;
    if (mode === 'clear') return 0.52;
    return 0.70;
  }
  function applyBgPhotoToBody() {
    var photo = loadBgPhoto();
    var body = document.body;
    if (!body) return;
    if (photo) {
      body.classList.add('has-bg-photo');
      body.style.setProperty('--bg-photo', 'url("' + photo + '")');
      body.style.setProperty('--bg-overlay', 'rgba(255, 249, 245, ' + bgOverlayAlpha(state.settings.bgMode) + ')');
    } else {
      body.classList.remove('has-bg-photo');
      body.style.removeProperty('--bg-photo');
      body.style.removeProperty('--bg-overlay');
    }
  }
  function renderBgSettings() {
    var photo = loadBgPhoto();
    var wrap = byId('bg-preview-wrap');
    if (wrap) {
      wrap.innerHTML = photo
        ? '<img class="bg-setting-thumb" src="' + photo + '" alt="앱 배경사진 미리보기" />'
        : '<div class="bg-setting-empty">아직 배경사진이 없어요 ♡<br />사진을 고르면 앱 화면 뒤에 은은하게 비춰요</div>';
    }
    var delBtn = byId('bg-delete-btn');
    if (delBtn) delBtn.classList.toggle('hidden', !photo);
    var mode = state.settings.bgMode || 'normal';
    var chips = byId('bg-mode-chips');
    if (chips) {
      chips.innerHTML = [['soft', '은은하게'], ['normal', '보통'], ['clear', '선명하게']].map(function (m) {
        var sel = mode === m[0];
        var style = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
        return '<button type="button" class="choice-chip' + (sel ? ' selected' : '') + '" data-bg-mode="' + m[0] + '" style="' + style + '">' + m[1] + '</button>';
      }).join('');
    }
  }
  function handleBgFile(file) {
    if (!file) return;
    compressSplashPhoto(file).then(function (dataUrl) {
      var ok = saveBgPhoto(dataUrl);
      if (!ok) {
        compressSplashPhoto(file, 0.62).then(function (again) {
          if (saveBgPhoto(again)) {
            applyBgPhotoToBody();
            renderBgSettings();
            showToast('앱 배경사진을 저장했어요 ♥ (이 기기에만 보관)');
          } else {
            showToast('저장 공간이 부족해서 사진을 넣지 못했어요 ㅠㅠ');
          }
        }).catch(function () { showToast('사진을 불러오지 못했어요 ㅠㅠ'); });
        return;
      }
      applyBgPhotoToBody();
      renderBgSettings();
      showToast('앱 배경사진을 저장했어요 ♥ (이 기기에만 보관)');
    }).catch(function (err) {
      showToast(err && err.message ? err.message : '사진을 불러오지 못했어요 ㅠㅠ');
    });
    var input = byId('bg-input');
    if (input) input.value = '';
  }

  /* ---------------- v1.4.0: cute mini couple photos (device-private) ---------------- */
  function loadMiniPhoto(slot) {
    try { return localStorage.getItem(MINI_PHOTO_KEYS[slot - 1]) || ''; } catch (e) { return ''; }
  }
  function saveMiniPhoto(slot, dataUrl) {
    try { localStorage.setItem(MINI_PHOTO_KEYS[slot - 1], dataUrl); return true; } catch (e) { return false; }
  }
  function removeMiniPhoto(slot) {
    try { localStorage.removeItem(MINI_PHOTO_KEYS[slot - 1]); } catch (e) {}
  }
  function countMiniPhotos() {
    var n = 0;
    for (var i = 1; i <= MINI_PHOTO_KEYS.length; i++) {
      if (loadMiniPhoto(i)) n += 1;
    }
    return n;
  }
  // fallback: newest shared gallery photos (slot 1 -> newest, slot 2 -> 2nd, slot 3 -> 3rd)
  function recentGalleryPhotoSrc(index) {
    var photos = state.data.photos.filter(function (p) { return !p.deleted; }).slice().sort(function (a, b) {
      if (a.date !== b.date) return a.date < b.date ? 1 : -1;
      return (b.updatedAt || 0) - (a.updatedAt || 0);
    });
    var srcs = [];
    for (var i = 0; i < photos.length && srcs.length <= index; i++) {
      var src = photoSrc(photos[i]);
      if (src) srcs.push(src);
    }
    return srcs[index] || '';
  }
  // v1.4.0 steering: the user decides whether mini photos show at all & whether empty slots borrow gallery photos
  function isMiniPhotosVisible() {
    try { return localStorage.getItem(MINI_VISIBLE_KEY) !== '0'; } catch (e) { return true; }
  }
  function setMiniPhotosVisible(visible) {
    try { localStorage.setItem(MINI_VISIBLE_KEY, visible ? '1' : '0'); } catch (e) {}
  }
  function useMiniPhotoGalleryFallback() {
    try { return localStorage.getItem(MINI_GALLERY_FALLBACK_KEY) !== '0'; } catch (e) { return true; }
  }
  function setUseMiniPhotoGalleryFallback(enabled) {
    try { localStorage.setItem(MINI_GALLERY_FALLBACK_KEY, enabled ? '1' : '0'); } catch (e) {}
  }
  // { src, visible, custom, gallery } for a slot 1..3
  function miniPhotoSlot(slot) {
    var custom = loadMiniPhoto(slot);
    var master = isMiniPhotosVisible();
    if (custom) return { src: custom, visible: master, custom: true, gallery: false };
    if (useMiniPhotoGalleryFallback()) {
      var g = recentGalleryPhotoSrc(slot - 1) || '';
      return { src: g, visible: master, custom: false, gallery: !!g };
    }
    // fallback OFF → an empty slot stays hidden across the app
    return { src: '', visible: false, custom: false, gallery: false };
  }
  // preview src for the Settings slot card (custom, else gallery when fallback ON, else '')
  function miniPhotoPreviewSrc(slot) {
    var custom = loadMiniPhoto(slot);
    if (custom) return custom;
    if (useMiniPhotoGalleryFallback()) return recentGalleryPhotoSrc(slot - 1) || '';
    return '';
  }
  function miniPhotoSrc(slot) {
    return miniPhotoSlot(slot).src;
  }
  function miniAvatarInner(src) {
    return src ? '<img src="' + esc(src) + '" alt="미니 커플 사진" />' : '♥';
  }
  function renderMiniCoupleBadge(el) {
    if (!el) return;
    var vis = [];
    var a = miniPhotoSlot(1);
    var b = miniPhotoSlot(2);
    if (a.visible) vis.push(a);
    if (b.visible) vis.push(b);
    if (!vis.length) {
      // hidden: master switch OFF, or empty slots with gallery fallback OFF
      el.innerHTML = '';
      el.classList.add('hidden');
      el.classList.remove('single');
      return;
    }
    el.classList.remove('hidden');
    if (vis.length === 1) {
      el.classList.add('single');
      el.innerHTML = '<span class="mini-avatar av1">' + miniAvatarInner(vis[0].src) + '</span>';
      return;
    }
    el.classList.remove('single');
    el.innerHTML = '<span class="mini-avatar av1">' + miniAvatarInner(vis[0].src) + '</span>' +
      '<span class="mini-avatar-heart">♥</span>' +
      '<span class="mini-avatar av2">' + miniAvatarInner(vis[1].src) + '</span>';
  }
  function renderMiniChrome() {
    renderMiniCoupleBadge(byId('header-mini-couple'));
    renderMiniCoupleBadge(byId('profile-avatars'));
    var sticker = byId('memo-mini-sticker');
    if (sticker) {
      var slot1 = miniPhotoSlot(1);
      if (slot1.visible) {
        sticker.classList.remove('hidden');
        sticker.innerHTML = slot1.src ? '<img src="' + esc(slot1.src) + '" alt="미니 커플 사진" />' : '<span class="placeholder">♥</span>';
      } else {
        sticker.classList.add('hidden');
        sticker.innerHTML = '';
      }
    }
    var nick = state.settings.myNickname || '초르';
    var nb = byId('profile-nick-badge');
    if (nb) nb.textContent = '♥ ' + nick;
    var mc = byId('profile-mini-count');
    if (mc) mc.textContent = isMiniPhotosVisible()
      ? ('미니 커플 사진 ' + countMiniPhotos() + '/3장')
      : ('미니 사진 숨김 중 · ' + countMiniPhotos() + '/3장');
    var pb = byId('nickname-preview-badge');
    if (pb) pb.textContent = '♥ ' + nick;
  }
  function renderMiniPhotosSettings() {
    var master = isMiniPhotosVisible();
    var fallback = useMiniPhotoGalleryFallback();
    var visToggle = byId('mini-visible-toggle');
    if (visToggle) visToggle.checked = master;
    var galToggle = byId('mini-gallery-toggle');
    if (galToggle) galToggle.checked = fallback;
    var visHint = byId('mini-visible-hint');
    if (visHint) visHint.textContent = master
      ? '켜짐 · 달력 헤더 · 디데이 줄 · 메모장 · 설정 프로필에 보여요'
      : '꺼짐 · 앱 곳곳의 미니 사진이 모두 숨겨져요';
    var galHint = byId('mini-gallery-hint');
    if (galHint) galHint.textContent = fallback
      ? '켜짐 · 아직 고르지 않은 자리에 최근 공유 사진이 대신 보여요 (사진도 없으면 하트)'
      : '꺼짐 · 비어 있는 자리는 앱에 표시하지 않아요 (설정 화면에서만 하트로 보여요)';

    var wrap = byId('mini-photo-slots');
    if (wrap) {
      var html = '';
      for (var slot = 1; slot <= MINI_PHOTO_KEYS.length; slot++) {
        var custom = loadMiniPhoto(slot);
        var previewSrc = miniPhotoPreviewSrc(slot);
        var statusText;
        var statusCls = '';
        if (custom) {
          statusText = master ? '설정됨 ✓' : '설정됨 ✓ · 지금은 숨김';
          statusCls = ' custom';
        } else if (!fallback) {
          statusText = '비어 있음 · 앱에 표시 안 함';
          statusCls = ' hidden-state';
        } else if (previewSrc) {
          statusText = '최근 공유 사진으로 대신 보여주는 중';
        } else {
          statusText = '아직 없음 · 귀여운 하트로 보여줘요';
        }
        html += '<div class="mini-slot">' +
          '<span class="mini-slot-thumb">' + (previewSrc ? '<img src="' + esc(previewSrc) + '" alt="' + slot + '번 미니 커플 사진" />' : '♥') + '</span>' +
          '<span class="mini-slot-info">' +
            '<span class="mini-slot-title">' + slot + '번 미니 사진</span>' +
            '<span class="mini-slot-status' + statusCls + '">' + statusText + '</span>' +
          '</span>' +
          '<span class="mini-slot-actions">' +
            '<button type="button" class="btn outline pill" data-mini-pick="' + slot + '">' + (custom ? '사진 바꾸기' : '사진 선택') + '</button>' +
            (custom ? '<button type="button" class="mini-slot-del" data-mini-delete="' + slot + '">빼기(삭제)</button>' : '') +
          '</span>' +
        '</div>';
      }
      wrap.innerHTML = html;
    }
    var show = byId('mini-preview-showcase');
    if (show) {
      var s1 = miniPhotoSlot(1);
      var s2 = miniPhotoSlot(2);
      var s3 = miniPhotoSlot(3);
      var out = '';
      if (!master) {
        out += '<div class="mini-preview-item">지금은 ‘앱 안에 미니 사진 표시하기’가 꺼져 있어서 앱 어디에도 보이지 않아요 ♡</div>';
      }
      var coupleVis = (s1.visible ? 1 : 0) + (s2.visible ? 1 : 0);
      var coupleHtml;
      if (coupleVis === 0) coupleHtml = '';
      else if (coupleVis === 1) {
        var only = s1.visible ? s1 : s2;
        coupleHtml = '<span class="mini-couple-badge single"><span class="mini-avatar av1">' + miniAvatarInner(only.src) + '</span></span>';
      } else {
        coupleHtml = '<span class="mini-couple-badge">' +
          '<span class="mini-avatar av1">' + miniAvatarInner(s1.src) + '</span>' +
          '<span class="mini-avatar-heart">♥</span>' +
          '<span class="mini-avatar av2">' + miniAvatarInner(s2.src) + '</span></span>';
      }
      out += '<div class="mini-preview-item">' + coupleHtml + '<span>' + (coupleVis ? '달력 헤더 · 설정 프로필 카드 (겹친 동그라미 두 장)' : '달력 헤더 · 설정 프로필 카드 (지금은 숨김)') + '</span></div>';
      out += '<div class="mini-preview-item">' +
        (s3.visible ? '<span class="mini-preview-circle">' + miniAvatarInner(s3.src) + '</span>' : '') +
        '<span>' + (s3.visible ? '디데이 줄 옆 미니 배지' : '디데이 줄 옆 미니 배지 (지금은 숨김)') + '</span></div>';
      out += '<div class="mini-preview-item">' +
        (s1.visible ? '<span class="mini-polaroid-sticker">' + (s1.src ? '<img src="' + esc(s1.src) + '" alt="미니 커플 사진" />' : '<span class="placeholder">♥</span>') + '</span>' : '') +
        '<span>' + (s1.visible ? '메모장 헤더의 살짝 기울어진 폴라로이드 스티커' : '메모장 헤더 폴라로이드 스티커 (지금은 숨김)') + '</span></div>';
      show.innerHTML = out;
    }
  }
  function handleMiniPhotoFile(slot, file) {
    if (!file) return;
    function applyMiniData(dataUrl) {
      if (saveMiniPhoto(slot, dataUrl)) {
        renderMiniPhotosSettings();
        renderMiniChrome();
        renderSettingsMenu();
        renderDdayStrip();
        showToast(slot + '번 미니 커플 사진을 저장했어요 ♥ (이 기기에만 보관)');
        return true;
      }
      return false;
    }
    compressDataUrl(file, 420, 0.82).then(function (dataUrl) {
      if (applyMiniData(dataUrl)) return;
      compressDataUrl(file, 320, 0.62).then(function (again) {
        if (!applyMiniData(again)) showToast('저장 공간이 부족해서 사진을 넣지 못했어요 ㅠㅠ');
      }).catch(function () { showToast('사진을 불러오지 못했어요 ㅠㅠ'); });
    }).catch(function (err) {
      showToast(err && err.message ? err.message : '사진을 불러오지 못했어요 ㅠㅠ');
    });
  }

  /* ---------------- settings / data persistence ---------------- */
  function loadSettings() {
    var base = { supabaseUrl: '', supabaseAnonKey: '', coupleCode: DEFAULT_COUPLE, myNickname: '초르', lastSyncAt: 0, splashEnabled: true, bgMode: 'normal' };
    try {
      var raw = localStorage.getItem(STORAGE_SETTINGS);
      if (!raw) return base;
      var p = JSON.parse(raw);
      return {
        supabaseUrl: typeof p.supabaseUrl === 'string' ? p.supabaseUrl : '',
        supabaseAnonKey: typeof p.supabaseAnonKey === 'string' ? p.supabaseAnonKey : '',
        coupleCode: typeof p.coupleCode === 'string' && p.coupleCode.trim() ? p.coupleCode.trim() : DEFAULT_COUPLE,
        myNickname: p.myNickname === '핸' ? '핸' : '초르',
        lastSyncAt: Number(p.lastSyncAt) || 0,
        splashEnabled: p.splashEnabled !== false,
        bgMode: (p.bgMode === 'soft' || p.bgMode === 'clear') ? p.bgMode : 'normal'
      };
    } catch (e) {
      return base;
    }
  }

  function persistSettings() {
    try { localStorage.setItem(STORAGE_SETTINGS, JSON.stringify(state.settings)); } catch (e) {}
  }

  // v1.5.0: private one-tap setup link (#url=...&key=...&code=...). Hash fragments never leave the device,
  // are applied once on load, and are immediately wiped from the address bar via history.replaceState.
  function importSettingsFromHash() {
    var hash = String(window.location.hash || '');
    if (hash.length < 2) return false;
    var raw = hash.charAt(0) === '#' ? hash.slice(1) : hash;
    if (raw.indexOf('=') === -1) return false;
    var params = {};
    raw.split('&').forEach(function (pair) {
      var idx = pair.indexOf('=');
      if (idx <= 0) return;
      var k = decodeURIComponent(pair.slice(0, idx)).toLowerCase();
      var v = decodeURIComponent(pair.slice(idx + 1).replace(/\+/g, ' '));
      params[k] = v;
    });
    var url = (params.url || params.supabase_url || '').trim().replace(/\/+$/, '');
    var key = (params.key || params.anon_key || params.supabase_anon_key || '').trim();
    var code = (params.code || params.couple_code || params.couple || '').trim();
    var changed = false;
    if (url && /^https?:\/\//.test(url)) { state.settings.supabaseUrl = url; changed = true; }
    if (key) { state.settings.supabaseAnonKey = key; changed = true; }
    if (code) { state.settings.coupleCode = code; changed = true; }
    if (changed) persistSettings();
    try {
      if (window.history && typeof window.history.replaceState === 'function') {
        window.history.replaceState(null, '', window.location.pathname + window.location.search);
      } else {
        window.location.hash = '';
      }
    } catch (e) {}
    return changed;
  }

  function isConfigured() {
    var s = state.settings;
    return !!(s.supabaseUrl && s.supabaseAnonKey && s.coupleCode && /^https?:\/\//.test(s.supabaseUrl));
  }

  function loadData() {
    try {
      var raw = localStorage.getItem(STORAGE_DATA);
      if (raw) {
        var parsed = JSON.parse(raw);
        return {
          events: Array.isArray(parsed.events) ? parsed.events : [],
          memos: Array.isArray(parsed.memos) ? parsed.memos : [],
          photos: Array.isArray(parsed.photos) ? parsed.photos : []
        };
      }
    } catch (e) {}
    var seeded = createSampleData();
    try { localStorage.setItem(STORAGE_DATA, JSON.stringify(seeded)); } catch (e) {}
    return seeded;
  }

  function persistData() {
    try { localStorage.setItem(STORAGE_DATA, JSON.stringify(state.data)); } catch (e) {}
  }

  function sortEvents(list) {
    return list.slice().sort(function (a, b) {
      var ak = (a.date || '') + ' ' + (a.time || '') + ' ' + (a.title || '');
      var bk = (b.date || '') + ' ' + (b.time || '') + ' ' + (b.title || '');
      return ak < bk ? -1 : ak > bk ? 1 : 0;
    });
  }

  function createSampleData() {
    var today = todayStr();
    var now = Date.now();
    function plus(days) {
      var d = new Date();
      d.setDate(d.getDate() + days);
      return dateToStr(d);
    }
    return {
      events: [
        {
          id: 'sample_event_1', title: '우리 일기장 시작 ♥', date: today, time: '', colorTag: '일상',
          memo: '초르핸일기장에 오신 걸 환영해요! 설정에서 샘플 데이터를 지울 수 있어요.', author: '초르', updatedAt: now, deleted: false
        },
        {
          id: 'sample_event_2', title: '크리스마스 데이트', date: plus(2), time: '18:00', colorTag: '데이트',
          memo: '예약한 레스토랑 잊지 않기! (샘플 일정이에요)', author: '핸', updatedAt: now, deleted: false
        },
        {
          id: 'sample_event_3', title: '우리끼리 여행 ✈️', date: plus(9), time: '09:00', colorTag: '여행',
          memo: '짐 싸기 체크리스트 확인하기 (샘플 일정이에요)', author: '초르', updatedAt: now, deleted: false
        },
        {
          id: 'sample_event_4', title: '기념일 저녁 식사', date: plus(16), time: '19:00', colorTag: '기념일',
          memo: '조용한 파스타집 예약하기 (샘플 일정이에요)', author: '핸', updatedAt: now, deleted: false
        }
      ],
      memos: [
        {
          id: 'sample_memo_1', title: '장보기 체크리스트 🛒', body: '주말 데이트 전에 장보기! (샘플 메모예요)',
          items: [
            { id: 'sample_item_1', text: '우유', checked: false },
            { id: 'sample_item_2', text: '계란', checked: true },
            { id: 'sample_item_3', text: '딸기', checked: false },
            { id: 'sample_item_4', text: '초콜릿', checked: false }
          ],
          checklistMode: true, pinned: true, author: '초르', updatedAt: now, deleted: false
        },
        {
          id: 'sample_memo_2', title: '여행 준비물 메모',
          body: '충전기, 보조배터리, 여권, 환전...\n샘플 메모예요. 자유롭게 수정하거나 삭제해도 돼요 ♥',
          items: [], checklistMode: false, pinned: false, author: '핸', updatedAt: now - 1000, deleted: false
        }
      ],
      photos: []
    };
  }

  /* ---------------- DTO mapping (MUST mirror Android RemoteDtos.kt) ---------------- */
  function eventToDto(e, coupleCode) {
    return {
      id: e.id, couple_code: coupleCode, title: e.title || '', event_date: e.date,
      event_time: e.time || '', color_tag: e.colorTag || '일상', memo: e.memo || '',
      author: e.author || '초르', updated_at: e.updatedAt || 0, deleted: !!e.deleted
    };
  }

  function eventFromDto(d) {
    return {
      id: String(d.id), title: d.title || '', date: d.event_date || '', time: d.event_time || '',
      colorTag: d.color_tag || '일상', memo: d.memo || '', author: d.author || '초르',
      updatedAt: Number(d.updated_at) || 0, deleted: !!d.deleted
    };
  }

  function memoToDto(m, coupleCode) {
    return {
      id: m.id, couple_code: coupleCode, title: m.title || '', body: m.body || '',
      items_json: JSON.stringify(m.items || []), checklist_mode: !!m.checklistMode,
      pinned: !!m.pinned, author: m.author || '초르', updated_at: m.updatedAt || 0, deleted: !!m.deleted
    };
  }

  function memoFromDto(d) {
    var items = [];
    try {
      var parsed = JSON.parse(d.items_json || '[]');
      if (Array.isArray(parsed)) {
        items = parsed.map(function (it) {
          return { id: String(it.id || uid()), text: String(it.text || ''), checked: !!it.checked };
        });
      }
    } catch (e) {
      items = [];
    }
    return {
      id: String(d.id), title: d.title || '', body: d.body || '', items: items,
      checklistMode: !!d.checklist_mode, pinned: !!d.pinned, author: d.author || '초르',
      updatedAt: Number(d.updated_at) || 0, deleted: !!d.deleted
    };
  }

  function photoToDto(p, coupleCode) {
    return {
      id: p.id, couple_code: coupleCode, photo_date: p.date || '', caption: p.caption || '',
      author: p.author || '초르', storage_path: p.storagePath || '',
      width: Number(p.width) || 0, height: Number(p.height) || 0,
      updated_at: p.updatedAt || 0, deleted: !!p.deleted
    };
  }

  function photoFromDto(d) {
    return {
      id: String(d.id), date: d.photo_date || '', caption: d.caption || '', author: d.author || '초르',
      localPath: '', storagePath: d.storage_path || '', uploaded: !!d.storage_path,
      width: Number(d.width) || 0, height: Number(d.height) || 0,
      updatedAt: Number(d.updated_at) || 0, deleted: !!d.deleted
    };
  }

  /* ---------------- CRUD (local first, then auto-sync) ---------------- */
  function saveEvent(originalId, event) {
    var finalId = isSample(event.id) ? uid() : event.id;
    var saved = {
      id: finalId, title: event.title, date: event.date, time: event.time || '',
      colorTag: event.colorTag || '일상', memo: event.memo || '', author: event.author || '초르',
      updatedAt: Date.now(), deleted: false
    };
    state.data.events = sortEvents(
      state.data.events.filter(function (e) { return e.id !== originalId && e.id !== finalId; }).concat([saved])
    );
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function deleteEvent(id) {
    if (isSample(id)) {
      state.data.events = state.data.events.filter(function (e) { return e.id !== id; });
    } else {
      var now = Date.now();
      state.data.events = state.data.events.map(function (e) {
        return e.id === id ? Object.assign({}, e, { deleted: true, updatedAt: now }) : e;
      });
    }
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function saveMemo(originalId, memo) {
    var finalId = isSample(memo.id) ? uid() : memo.id;
    var saved = {
      id: finalId, title: memo.title, body: memo.body || '', items: memo.items || [],
      checklistMode: !!memo.checklistMode, pinned: !!memo.pinned, author: memo.author || '초르',
      updatedAt: Date.now(), deleted: false
    };
    state.data.memos = state.data.memos
      .filter(function (m) { return m.id !== originalId && m.id !== finalId; })
      .concat([saved]);
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function deleteMemo(id) {
    if (isSample(id)) {
      state.data.memos = state.data.memos.filter(function (m) { return m.id !== id; });
    } else {
      var now = Date.now();
      state.data.memos = state.data.memos.map(function (m) {
        return m.id === id ? Object.assign({}, m, { deleted: true, updatedAt: now }) : m;
      });
    }
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function toggleMemoPin(id) {
    var now = Date.now();
    state.data.memos = state.data.memos.map(function (m) {
      return m.id === id ? Object.assign({}, m, { pinned: !m.pinned, updatedAt: now }) : m;
    });
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function toggleCheckItem(memoId, itemId) {
    var now = Date.now();
    state.data.memos = state.data.memos.map(function (m) {
      if (m.id !== memoId) return m;
      var items = (m.items || []).map(function (it) {
        return it.id === itemId ? Object.assign({}, it, { checked: !it.checked }) : it;
      });
      return Object.assign({}, m, { items: items, updatedAt: now });
    });
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function deletePhoto(id) {
    if (isSample(id)) {
      state.data.photos = state.data.photos.filter(function (p) { return p.id !== id; });
    } else {
      var now = Date.now();
      state.data.photos = state.data.photos.map(function (p) {
        return p.id === id ? Object.assign({}, p, { deleted: true, updatedAt: now }) : p;
      });
    }
    if (state.localPhotoUrls[id]) {
      try { URL.revokeObjectURL(state.localPhotoUrls[id]); } catch (e) {}
      delete state.localPhotoUrls[id];
    }
    delete state.pendingPhotoBlobs[id];
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function updatePhotoMeta(photoId, date, caption, author) {
    var now = Date.now();
    state.data.photos = state.data.photos.map(function (p) {
      return p.id === photoId ? Object.assign({}, p, { date: date, caption: caption, author: author, updatedAt: now }) : p;
    });
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function clearSamples() {
    state.data.events = state.data.events.filter(function (e) { return !isSample(e.id); });
    state.data.memos = state.data.memos.filter(function (m) { return !isSample(m.id); });
    state.data.photos = state.data.photos.filter(function (p) { return !isSample(p.id); });
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function clearAllData() {
    var now = Date.now();
    Object.keys(state.localPhotoUrls).forEach(function (id) {
      try { URL.revokeObjectURL(state.localPhotoUrls[id]); } catch (e) {}
    });
    state.localPhotoUrls = {};
    state.pendingPhotoBlobs = {};
    state.data.events = state.data.events.filter(function (e) { return !isSample(e.id); })
      .map(function (e) { return Object.assign({}, e, { deleted: true, updatedAt: now }); });
    state.data.memos = state.data.memos.filter(function (m) { return !isSample(m.id); })
      .map(function (m) { return Object.assign({}, m, { deleted: true, updatedAt: now }); });
    state.data.photos = state.data.photos.filter(function (p) { return !isSample(p.id); })
      .map(function (p) { return Object.assign({}, p, { deleted: true, updatedAt: now }); });
    persistData();
    renderAll();
    scheduleSyncSoon();
  }

  function applySyncedData(events, memos, photos) {
    var cur = state.data;
    var sampleEvents = cur.events.filter(function (e) { return isSample(e.id); });
    var sampleMemos = cur.memos.filter(function (m) { return isSample(m.id); });
    var samplePhotos = cur.photos.filter(function (p) { return isSample(p.id); });
    state.data = {
      events: sortEvents(sampleEvents.concat(events.filter(function (e) { return !e.deleted; }))),
      memos: sampleMemos.concat(memos.filter(function (m) { return !m.deleted; })),
      photos: samplePhotos.concat(photos.filter(function (p) { return !p.deleted; }))
    };
    persistData();
    renderAll();
  }

  /* ---------------- Supabase REST / Storage ---------------- */
  function baseUrl() {
    return (state.settings.supabaseUrl || '').trim().replace(/\/+$/, '');
  }

  function apiHeaders(extra) {
    var key = state.settings.supabaseAnonKey;
    var headers = { apikey: key, Authorization: 'Bearer ' + key };
    if (extra) {
      Object.keys(extra).forEach(function (k) { headers[k] = extra[k]; });
    }
    return headers;
  }

  async function apiFetch(table, coupleCode) {
    var url = baseUrl() + '/rest/v1/' + table + '?select=*&couple_code=eq.' + encodeURIComponent(coupleCode);
    var res = await fetch(url, { headers: apiHeaders(), cache: 'no-store' });
    if (!res.ok) {
      var t = await res.text();
      throw new Error('Supabase ' + res.status + ': ' + t.slice(0, 180));
    }
    var text = await res.text();
    if (!text) return [];
    var json = JSON.parse(text);
    return Array.isArray(json) ? json : [];
  }

  async function apiUpsert(table, rows) {
    if (!rows || !rows.length) return;
    var url = baseUrl() + '/rest/v1/' + table + '?on_conflict=id';
    var res = await fetch(url, {
      method: 'POST',
      headers: apiHeaders({ 'Content-Type': 'application/json', Prefer: 'resolution=merge-duplicates' }),
      body: JSON.stringify(rows)
    });
    if (!res.ok) {
      var t = await res.text();
      throw new Error('Supabase ' + res.status + ': ' + t.slice(0, 180));
    }
  }

  async function uploadPhotoBlob(storagePath, blob) {
    var url = baseUrl() + '/storage/v1/object/diary-photos/' + encodeURIComponent(storagePath);
    var res = await fetch(url, {
      method: 'POST',
      headers: apiHeaders({ 'x-upsert': 'true', 'Content-Type': 'image/jpeg' }),
      body: blob
    });
    if (!res.ok) {
      var t = await res.text();
      throw new Error('Storage ' + res.status + ': ' + t.slice(0, 180));
    }
  }

  function photoSrc(photo) {
    if (state.localPhotoUrls[photo.id]) return state.localPhotoUrls[photo.id];
    if (photo.storagePath && isConfigured()) {
      return baseUrl() + '/storage/v1/object/public/diary-photos/' + encodeURIComponent(photo.storagePath);
    }
    return '';
  }

  function mergeById(localArr, remoteArr) {
    var map = {};
    localArr.forEach(function (item) { map[item.id] = item; });
    remoteArr.forEach(function (item) {
      var cur = map[item.id];
      if (!cur || (Number(item.updatedAt) || 0) > (Number(cur.updatedAt) || 0)) map[item.id] = item;
    });
    return Object.keys(map).map(function (k) { return map[k]; });
  }

  /* ---------------- Sync engine (two-way, last-write-wins + tombstones) ---------------- */
  function scheduleSyncSoon(delayMs) {
    if (!isConfigured()) return;
    clearTimeout(syncDebounceTimer);
    syncDebounceTimer = setTimeout(function () {
      syncNow(false);
    }, typeof delayMs === 'number' ? delayMs : 250);
  }

  function syncNow(showToastFlag) {
    if (!isConfigured()) {
      if (showToastFlag) showToast('Project URL · Anon Key · 방 코드를 먼저 입력해 주세요!');
      return Promise.resolve(false);
    }
    syncQueued = true;
    syncTail = syncTail.then(function () {
      if (!syncQueued) return false;
      syncQueued = false;
      return runSync().then(function (ok) {
        if (showToastFlag) showToast(ok ? (state.syncMessage || '동기화 완료 ♥') : (state.syncMessage || '동기화 실패'));
        return ok;
      });
    }).catch(function () { return false; });
    return syncTail;
  }

  async function runSync() {
    if (!isConfigured()) return false;
    if (state.syncing) return false;
    state.syncing = true;
    updateSyncUI();
    try {
      var code = state.settings.coupleCode;
      var localEvents = state.data.events.filter(function (e) { return !isSample(e.id); });
      var localMemos = state.data.memos.filter(function (m) { return !isSample(m.id); });
      var localPhotos = state.data.photos.filter(function (p) { return !isSample(p.id); });

      var remoteEvents = await apiFetch('events', code);
      var remoteMemos = await apiFetch('memos', code);
      var remotePhotos = await apiFetch('photos', code);

      var remoteEventModels = remoteEvents.map(eventFromDto);
      var remoteMemoModels = remoteMemos.map(memoFromDto);
      var remotePhotoModels = remotePhotos.map(photoFromDto);

      var mergedEvents = sortEvents(mergeById(localEvents, remoteEventModels));
      var mergedMemos = mergeById(localMemos, remoteMemoModels);
      var mergedPhotosRaw = mergeById(localPhotos, remotePhotoModels);

      var localEventKeys = {};
      localEvents.forEach(function (e) { localEventKeys[e.id + ':' + (e.updatedAt || 0)] = true; });
      var localMemoKeys = {};
      localMemos.forEach(function (m) { localMemoKeys[m.id + ':' + (m.updatedAt || 0)] = true; });
      var localPhotoKeys = {};
      localPhotos.forEach(function (p) { localPhotoKeys[p.id + ':' + (p.updatedAt || 0)] = true; });

      var pulledEvents = mergedEvents.filter(function (e) { return !localEventKeys[e.id + ':' + (e.updatedAt || 0)]; }).length;
      var pulledMemos = mergedMemos.filter(function (m) { return !localMemoKeys[m.id + ':' + (m.updatedAt || 0)]; }).length;

      // Upload pending photo blobs first, then push metadata
      var finalPhotos = [];
      var remotePhotoById = {};
      remotePhotoModels.forEach(function (p) { remotePhotoById[p.id] = p; });
      for (var i = 0; i < mergedPhotosRaw.length; i++) {
        var base = mergedPhotosRaw[i];
        var photo = Object.assign({}, base);
        if (!photo.storagePath) photo.storagePath = photo.id + '.jpg';
        var blob = state.pendingPhotoBlobs[photo.id];
        var remoteMeta = remotePhotoById[photo.id];
        if (!photo.deleted && blob && (!photo.uploaded || !remoteMeta)) {
          await uploadPhotoBlob(photo.storagePath, blob);
          photo.uploaded = true;
          delete state.pendingPhotoBlobs[photo.id];
        } else if (!photo.deleted && !photo.uploaded && remoteMeta && remoteMeta.storage_path === photo.storagePath && !remoteMeta.deleted) {
          photo.uploaded = true;
        }
        finalPhotos.push(photo);
      }

      var pulledPhotos = finalPhotos.filter(function (p) { return !localPhotoKeys[p.id + ':' + (p.updatedAt || 0)]; }).length;

      await apiUpsert('events', mergedEvents.map(function (e) { return eventToDto(e, code); }));
      await apiUpsert('memos', mergedMemos.map(function (m) { return memoToDto(m, code); }));
      await apiUpsert('photos', finalPhotos.map(function (p) { return photoToDto(p, code); }));

      applySyncedData(mergedEvents, mergedMemos, finalPhotos);

      var now = Date.now();
      state.settings.lastSyncAt = now;
      persistSettings();
      var pulledTotal = pulledEvents + pulledMemos + pulledPhotos;
      state.syncMessage = pulledTotal > 0
        ? ('동기화 완료 ♥ (새로 받은 항목 ' + pulledTotal + '개)')
        : '동기화 완료 ♥ (최신 상태예요)';
      return true;
    } catch (err) {
      state.syncMessage = '동기화 실패: ' + (err && err.message ? err.message : '네트워크를 확인해 주세요');
      return false;
    } finally {
      state.syncing = false;
      updateSyncUI();
      updateRealtimeUI();
    }
  }

  /* ---------------- Supabase Realtime (Phoenix v1.0.0 over WebSocket) ---------------- */
  function buildWsUrl() {
    var raw = (state.settings.supabaseUrl || '').trim().replace(/\/+$/, '');
    if (!raw) return '';
    var wsBase;
    if (raw.indexOf('https://') === 0) wsBase = 'wss://' + raw.slice('https://'.length);
    else if (raw.indexOf('http://') === 0) wsBase = 'ws://' + raw.slice('http://'.length);
    else if (raw.indexOf('wss://') === 0 || raw.indexOf('ws://') === 0) wsBase = raw;
    else wsBase = 'wss://' + raw;
    return wsBase + '/realtime/v1/websocket?apikey=' + encodeURIComponent(state.settings.supabaseAnonKey) + '&vsn=1.0.0';
  }

  function setRealtimeStatus(status) {
    if (state.realtimeStatus === status) return;
    state.realtimeStatus = status;
    updateRealtimeUI();
  }

  function startRealtime() {
    if (!isConfigured()) {
      stopRealtime();
      return;
    }
    if (realtime.ws && (realtime.ws.readyState === 0 || realtime.ws.readyState === 1)) return;
    realtime.shouldRun = true;
    connectRealtime();
  }

  function stopRealtime() {
    realtime.shouldRun = false;
    clearTimeout(realtime.reconnectTimer);
    clearInterval(realtime.heartbeatTimer);
    realtime.reconnectTimer = null;
    realtime.heartbeatTimer = null;
    if (realtime.ws) {
      var old = realtime.ws;
      realtime.ws = null;
      try {
        old.onopen = null;
        old.onmessage = null;
        old.onclose = null;
        old.onerror = null;
        old.close(1000, 'bye');
      } catch (e) {}
    }
    setRealtimeStatus('disconnected');
  }

  function connectRealtime() {
    if (!isConfigured()) return;
    var url = buildWsUrl();
    if (!url) return;
    setRealtimeStatus('connecting');
    var ws;
    try {
      ws = new WebSocket(url);
    } catch (e) {
      scheduleReconnect();
      return;
    }
    realtime.ws = ws;
    var hbRef = 0;

    ws.onopen = function () {
      if (realtime.ws !== ws) {
        try { ws.close(1000, 'replaced'); } catch (e) {}
        return;
      }
      realtime.reconnectAttempt = 0;
      TABLES.forEach(function (table) {
        try {
          ws.send(JSON.stringify({
            topic: 'realtime:public:' + table,
            event: 'phx_join',
            payload: {
              config: {
                broadcast: { ack: false, self: false },
                presence: { key: '' },
                postgres_changes: [{ event: '*', schema: 'public', table: table }],
                private: false
              },
              access_token: state.settings.supabaseAnonKey
            },
            ref: 'join_' + table + '_' + Date.now()
          }));
        } catch (e) {}
      });
      setRealtimeStatus('connected');
      clearInterval(realtime.heartbeatTimer);
      realtime.heartbeatTimer = setInterval(function () {
        if (realtime.ws === ws && ws.readyState === 1) {
          hbRef += 1;
          try {
            ws.send(JSON.stringify({ topic: 'phoenix', event: 'heartbeat', payload: {}, ref: 'hb_' + hbRef }));
          } catch (e) {}
        }
      }, 25000);
    };

    ws.onmessage = function (evt) {
      handleRealtimeMessage(evt.data);
    };

    ws.onclose = function () {
      if (realtime.ws !== ws) return;
      realtime.ws = null;
      clearInterval(realtime.heartbeatTimer);
      if (realtime.shouldRun) {
        scheduleReconnect();
      } else {
        setRealtimeStatus('disconnected');
      }
    };

    ws.onerror = function () {
      try { ws.close(); } catch (e) {}
    };
  }

  function scheduleReconnect() {
    if (!realtime.shouldRun) return;
    setRealtimeStatus('connecting');
    var attempt = Math.min(realtime.reconnectAttempt, 5);
    realtime.reconnectAttempt = Math.min(realtime.reconnectAttempt + 1, 6);
    var waitMs = Math.min(30000, 1000 * Math.pow(2, attempt));
    clearTimeout(realtime.reconnectTimer);
    realtime.reconnectTimer = setTimeout(function () {
      if (realtime.shouldRun) connectRealtime();
    }, waitMs);
  }

  function handleRealtimeMessage(raw) {
    var msg;
    try {
      msg = JSON.parse(raw);
    } catch (e) {
      return;
    }
    if (!msg || !msg.event) return;
    if (msg.event === 'postgres_changes') {
      var data = msg.payload && msg.payload.data;
      if (!data || TABLES.indexOf(data.table) === -1) return;
      var code = state.settings.coupleCode;
      var newCode = data.new && data.new.couple_code;
      var oldCode = data.old && data.old.couple_code;
      var matchNew = !newCode || newCode === code;
      var matchOld = !oldCode || oldCode === code;
      if (matchNew && matchOld) scheduleSyncSoon(400);
    } else if (msg.event === 'phx_error' || msg.event === 'phx_close') {
      if (typeof msg.topic === 'string' && msg.topic.indexOf('realtime:') === 0) {
        try {
          if (realtime.ws) realtime.ws.close(4000, 'channel error');
        } catch (e) {}
      }
    }
  }

  /* ---------------- UI: header / status ---------------- */
  function updateRealtimeUI() {
    var badge = byId('live-badge');
    var pill = byId('realtime-pill');
    var nb = byId('nick-badge');
    var configured = isConfigured();
    var status = state.realtimeStatus;
    var pillText;
    var pillCls;
    if (!configured) {
      pillText = '로컬 모드 (이 기기에만 저장)';
      pillCls = '';
    } else if (status === 'connected') {
      pillText = '실시간 연결됨 ●';
      pillCls = 'connected';
    } else if (status === 'connecting') {
      pillText = '연결 중... ●';
      pillCls = 'connecting';
    } else {
      pillText = '연결 끊김 ● (다시 연결 중...)';
      pillCls = 'disconnected';
    }
    if (pill) {
      pill.textContent = pillText;
      pill.className = 'status-pill' + (pillCls ? ' ' + pillCls : '');
    }
    if (badge) {
      if (!configured) {
        badge.classList.add('hidden');
      } else {
        badge.classList.remove('hidden');
        if (status === 'connected') {
          badge.textContent = '실시간 연결됨 ●';
          badge.className = 'live-badge';
        } else if (status === 'connecting') {
          badge.textContent = '연결 중... ●';
          badge.className = 'live-badge connecting';
        } else {
          badge.textContent = '연결 끊김 ●';
          badge.className = 'live-badge offline';
        }
      }
    }
    if (nb) nb.textContent = '♥ ' + (state.settings.myNickname || '초르');
    // v1.4.0: 설정 메뉴의 Supabase 상태 요약도 바로 갱신
    renderSettingsMenu();
  }

  function updateSyncUI() {
    var msgEl = byId('sync-message');
    var lastEl = byId('last-sync');
    var btn = byId('sync-now-btn');
    if (msgEl) msgEl.textContent = state.syncMessage || '';
    if (lastEl) {
      lastEl.textContent = state.settings.lastSyncAt
        ? ('마지막 동기화: ' + fmtTimestamp(state.settings.lastSyncAt))
        : '아직 동기화한 적이 없어요';
    }
    if (btn) {
      btn.disabled = state.syncing || !isConfigured();
      btn.textContent = state.syncing ? '동기화 중...' : '지금 동기화';
    }
  }

  /* ---------------- UI: calendar ---------------- */
  function renderTodayBanner() {
    var el = byId('today-banner');
    if (!el) return;
    if (state.todayBannerDismissed) { el.innerHTML = ''; return; }
    var today = todayStr();
    var todays = state.data.events.filter(function (e) { return eventOccursOn(e, today); })
      .sort(function (a, b) {
        var at = a.time || '';
        var bt = b.time || '';
        return at < bt ? -1 : at > bt ? 1 : 0;
      });
    if (!todays.length) { el.innerHTML = ''; return; }
    var first = todays[0];
    var hol = holidayName(today);
    var range = eventRangeLabel(first);
    var text = (hol ? hol + ' · ' : '') + '오늘의 일정: ' + (first.time ? first.time + ' ' : '') + first.title +
      (range ? ' (' + range + ')' : '') +
      (todays.length > 1 ? ' 외 ' + (todays.length - 1) + '개' : '');
    el.innerHTML = '<div class="today-banner"><span>🔔 ' + esc(text) + '</span>' +
      '<button type="button" class="today-banner-x" id="today-banner-close" aria-label="오늘의 일정 배너 닫기">✕</button></div>';
  }

  function renderDdayStrip() {
    var el = byId('dday-strip');
    if (!el) return;
    var today = todayStr();
    var ddays = listDdays();
    var ddayChips = ddays.map(function (rec) {
      return '<button type="button" class="dday-chip dday-item" data-dday-id="' + esc(rec.id) + '">' +
        esc(rec.emoji || '♥') + ' ' + esc(rec.label) + ' <b>' + esc(ddayBadge(rec)) + '</b></button>';
    }).join('');
    var addChip = '<button type="button" class="dday-chip dday-add" id="dday-add-chip">＋ 디데이</button>';
    // v1.4.0: 디데이 줄 옆 미니 커플 사진 배지 ♥ (사용자가 숨김으로 바꿨거나 자리가 비면 안 보여요)
    var ddayMiniSlot = miniPhotoSlot(3);
    var miniPhotoBtn = ddayMiniSlot.visible
      ? ('<button type="button" class="dday-mini-photo" id="dday-mini-photo" aria-label="미니 커플 사진 설정">' +
          (ddayMiniSlot.src ? '<img src="' + esc(ddayMiniSlot.src) + '" alt="미니 커플 사진" />' : '♥') + '</button>')
      : '';
    var html = '<div class="dday-row">' + miniPhotoBtn + ddayChips + addChip + '</div>';

    var upcoming = state.data.events.filter(function (e) { return !e.deleted && eventEndDate(e) >= today; })
      .sort(function (a, b) {
        var ak = (a.date || '') + (a.time || '');
        var bk = (b.date || '') + (b.time || '');
        return ak < bk ? -1 : ak > bk ? 1 : 0;
      })
      .slice(0, 5);
    if (upcoming.length) {
      var chips = upcoming.map(function (e) {
        var parsed = parseColorTag(e.colorTag);
        var c = TAG_COLORS[parsed.tag] || TAG_COLORS['일상'];
        var diff = daysBetween(today, e.date);
        var ongoing = e.date < today && eventEndDate(e) >= today;
        var label = ongoing ? '진행 중' : (diff <= 0 ? 'D-DAY' : ('D-' + diff));
        return '<button type="button" class="dday-chip event-chip" data-date="' + esc(e.date) + '" style="background:' + c[1] + ';">' +
          '<b style="color:' + parsed.hex + ';">' + label + '</b><span>' + esc(e.title) + '</span></button>';
      }).join('');
      html += '<p class="dday-title">다가오는 일정 ♥</p><div class="dday-row">' + chips + '</div>';
    }
    el.innerHTML = html;
  }

  function renderEventCard(e) {
    var parsed = parseColorTag(e.colorTag);
    var c = TAG_COLORS[parsed.tag] || TAG_COLORS['일상'];
    var range = eventRangeLabel(e);
    return '<div class="event-card" style="--bar-color:' + parsed.hex + ';">' +
      '<div class="event-meta-row">' +
        '<span class="tag-badge" style="background:' + c[1] + ';color:' + c[0] + ';">' + c[2] + ' ' + esc(parsed.tag) + '</span>' +
        (e.time ? '<span class="event-time">🕒 ' + esc(e.time) + '</span>' : '') +
        '<span style="flex:1;"></span>' +
        (isSample(e.id) ? '<span class="sample-badge">샘플</span>' : '') +
        '<span class="author-badge">♥ ' + esc(e.author) + '</span>' +
      '</div>' +
      '<div class="event-title-row">' +
        '<p class="event-title">' + esc(e.title) + '</p>' +
        (range ? '<span class="event-range-badge">🗓 ' + esc(range) + '</span>' : '') +
      '</div>' +
      (e.memo ? '<p class="event-memo">' + esc(e.memo) + '</p>' : '') +
      '<div class="card-actions">' +
        '<button type="button" class="btn ghost" data-action="edit-event" data-id="' + esc(e.id) + '">수정</button>' +
        '<button type="button" class="btn ghost danger" data-action="delete-event" data-id="' + esc(e.id) + '">삭제</button>' +
      '</div>' +
    '</div>';
  }

  function renderCalPill(occ, dim) {
    var e = occ.event;
    var p = parseColorTag(e.colorTag);
    return '<span class="cal-pill span-' + occ.position + (dim ? ' muted' : '') + '" style="background:' + p.hex + ';color:' + pillTextColor(p.hex) + ';">' + esc(e.title) + '</span>';
  }

  function renderCalendar() {
    renderTodayBanner();
    renderDdayStrip();
    var titleEl = byId('cal-today');
    if (titleEl) titleEl.textContent = state.calYear + '년 ' + (state.calMonth + 1) + '월';
    var grid = byId('calendar-grid');
    if (!grid) return;

    // v1.5.0: multi-day events are expanded onto every day from start through end
    var activeEvents = state.data.events.filter(function (e) { return !e.deleted; });
    var byDate = expandEventsByDate(activeEvents);

    var today = todayStr();
    var first = new Date(state.calYear, state.calMonth, 1);
    var startOffset = first.getDay();
    var daysInMonth = new Date(state.calYear, state.calMonth + 1, 0).getDate();
    var totalCells = (startOffset + daysInMonth <= 35) ? 35 : 42;
    var cells = [];
    for (var i = 0; i < totalCells; i++) {
      var d = new Date(state.calYear, state.calMonth, 1 - startOffset + i);
      var ds = dateToStr(d);
      var dim = d.getMonth() !== state.calMonth || d.getFullYear() !== state.calYear;
      // 샘플 캘린더처럼 이전/다음 달 칸에도 일정 알약을 그대로 보여줘요
      var dayOccurrences = byDate[ds] || [];
      var cls = ['cal-cell'];
      var dow = d.getDay();
      if (dow === 0) cls.push('sun');
      if (dow === 6) cls.push('sat');
      if (dim) cls.push('dim');
      if (ds === today) cls.push('today');
      if (ds === state.selectedDate) cls.push('selected');
      var hol = holidayName(ds);
      if (hol) cls.push('holiday');
      var pills = '';
      if (dayOccurrences.length) {
        pills += renderCalPill(dayOccurrences[0], dim);
        if (dayOccurrences.length === 2) {
          pills += renderCalPill(dayOccurrences[1], dim);
        } else if (dayOccurrences.length > 2) {
          pills += '<span class="cal-pill more' + (dim ? ' muted' : '') + '">+' + (dayOccurrences.length - 1) + '</span>';
        }
      }
      cells.push('<button type="button" class="' + cls.join(' ') + '" data-date="' + ds + '">' +
        '<span class="cal-day-num">' + d.getDate() + '</span>' +
        (hol ? '<span class="cal-holiday">' + esc(hol) + '</span>' : '') +
        '<span class="cal-pills">' + pills + '</span></button>');
    }
    grid.innerHTML = cells.join('');

    var selTitle = byId('selected-date-title');
    var selSub = byId('selected-date-sub');
    var listEl = byId('event-list');
    var selDate = parseDateStr(state.selectedDate);
    if (selTitle && selDate) {
      selTitle.textContent = (selDate.getMonth() + 1) + '월 ' + selDate.getDate() + '일 ' + weekdayKo(state.selectedDate);
    }
    if (selSub) {
      var selHol = holidayName(state.selectedDate);
      selSub.textContent = (selHol ? selHol + ' · ' : '') + (state.selectedDate === today ? '오늘의 일정 ♥' : '이 날의 일정');
      selSub.style.color = selHol ? '#D9405C' : '';
      selSub.style.fontWeight = selHol ? '700' : '';
    }
    var selOccurrences = byDate[state.selectedDate] || [];
    if (listEl) {
      if (!selOccurrences.length) {
        listEl.innerHTML = '<div class="empty-card"><span class="emoji">♡</span>이 날은 아직 일정이 없어요.<br />소소한 약속도 좋아요 ♡</div>';
      } else {
        listEl.innerHTML = selOccurrences.map(function (occ) { return renderEventCard(occ.event); }).join('');
      }
    }
  }

  /* ---------------- UI: memos ---------------- */
  function renderMemos() {
    var list = byId('memo-list');
    if (!list) return;
    var memos = state.data.memos.filter(function (m) { return !m.deleted && !isDdayMemo(m); }).slice().sort(function (a, b) {
      if (!!a.pinned !== !!b.pinned) return a.pinned ? -1 : 1;
      return (b.updatedAt || 0) - (a.updatedAt || 0);
    });
    if (!memos.length) {
      list.innerHTML = '<div class="empty-card"><span class="emoji">♡</span>아직 메모가 없어요.<br />첫 메모를 남겨 보세요 ♡</div>';
      return;
    }
    list.innerHTML = memos.map(function (m) {
      var checklistHtml = '';
      if (m.checklistMode && m.items && m.items.length) {
        checklistHtml = '<div style="margin-top:6px;">' + m.items.map(function (it) {
          return '<label class="check-item' + (it.checked ? ' done' : '') + '">' +
            '<input type="checkbox" data-memo-id="' + esc(m.id) + '" data-item-id="' + esc(it.id) + '"' + (it.checked ? ' checked' : '') + ' />' +
            '<span class="check-text">' + esc(it.text) + '</span>' +
          '</label>';
        }).join('') + '</div>';
      }
      var stamp = fmtTimestamp(m.updatedAt);
      return '<div class="memo-card' + (m.pinned ? ' pinned' : '') + '">' +
        '<div class="memo-title-row">' + (m.pinned ? '<span>⭐</span>' : '') + '<span class="memo-title">' + esc(m.title || '제목 없는 메모') + '</span></div>' +
        '<div class="memo-badges">' +
          (m.checklistMode ? '<span class="checklist-badge">☑ 체크리스트</span>' : '') +
          (isSample(m.id) ? '<span class="sample-badge">샘플</span>' : '') +
          '<span class="author-badge">♥ ' + esc(m.author) + '</span>' +
          '<span class="spacer"></span>' +
          (stamp ? '<span class="memo-stamp">' + esc(stamp) + '</span>' : '') +
        '</div>' +
        (m.body ? '<p class="memo-body">' + esc(m.body) + '</p>' : '') +
        checklistHtml +
        '<div class="card-actions">' +
          '<button type="button" class="btn ghost" data-action="pin-memo" data-id="' + esc(m.id) + '">' + (m.pinned ? '고정 해제' : '고정') + '</button>' +
          '<button type="button" class="btn ghost" data-action="edit-memo" data-id="' + esc(m.id) + '">수정</button>' +
          '<button type="button" class="btn ghost danger" data-action="delete-memo" data-id="' + esc(m.id) + '">삭제</button>' +
        '</div>' +
      '</div>';
    }).join('');
  }

  /* ---------------- UI: photos ---------------- */
  function renderPhotos() {
    var feed = byId('photo-feed');
    if (!feed) return;
    var photos = state.data.photos.filter(function (p) { return !p.deleted; }).slice().sort(function (a, b) {
      if (a.date !== b.date) return a.date < b.date ? 1 : -1;
      return (b.updatedAt || 0) - (a.updatedAt || 0);
    });
    if (!photos.length) {
      feed.innerHTML = '<div class="empty-card"><span class="emoji">📷</span>아직 사진이 없어요.<br />첫 추억을 남겨 보세요 ♡</div>';
      return;
    }
    var groups = new Map();
    photos.forEach(function (p) {
      if (!groups.has(p.date)) groups.set(p.date, []);
      groups.get(p.date).push(p);
    });
    var html = '';
    groups.forEach(function (list, dateStr) {
      html += '<div class="photo-date-title">' + esc(fmtDateKo(dateStr)) + '</div><div class="photo-grid">';
      list.forEach(function (p) {
        var src = photoSrc(p);
        html += '<div class="polaroid" data-photo-id="' + esc(p.id) + '">' +
          '<div class="polaroid-img-wrap">' + (src ? '<img src="' + esc(src) + '" alt="' + esc(p.caption || '사진') + '" loading="lazy" />' : '') + '</div>' +
          (p.caption ? '<p class="polaroid-caption">' + esc(p.caption) + '</p>' : '') +
          '<div class="polaroid-footer">' +
            '<span class="author-badge">♥ ' + esc(p.author) + '</span>' +
            '<button type="button" class="icon-x" data-photo-delete="' + esc(p.id) + '" aria-label="사진 삭제">✕</button>' +
          '</div>' +
        '</div>';
      });
      html += '</div>';
    });
    feed.innerHTML = html;
  }

  /* ---------------- v1.4.0: settings menu → sub-pages ---------------- */
  function renderSettingsMenu() {
    var s = state.settings;
    function setSummary(id, text, cls) {
      var el = byId(id);
      if (!el) return;
      el.textContent = text;
      el.className = 'menu-summary' + (cls ? ' ' + cls : '');
    }
    setSummary('sum-nickname', s.myNickname || '초르', '');
    var supText;
    var supCls = '';
    if (!isConfigured()) {
      supText = '로컬 모드';
    } else if (state.realtimeStatus === 'connected') {
      supText = '실시간 연결됨 ●';
      supCls = 'status-connected';
    } else if (state.realtimeStatus === 'connecting') {
      supText = '연결 중... ●';
      supCls = 'status-connecting';
    } else {
      supText = '연결 끊김 ● · 다시 연결 중';
      supCls = 'status-disconnected';
    }
    setSummary('sum-supabase', supText, supCls);
    setSummary('sum-dday', listDdays().length + '개 등록됨', '');
    setSummary('sum-home', '아이폰 PWA · Scriptable', '');
    setSummary('sum-splash', loadSplashPhoto() ? '설정됨' : '기본 하트', '');
    setSummary('sum-background', loadBgPhoto() ? '설정됨' : '기본 크림', '');
    setSummary('sum-miniphoto', isMiniPhotosVisible() ? (countMiniPhotos() + '/3장') : ('숨김 · ' + countMiniPhotos() + '/3장'), '');
    setSummary('sum-about', 'v' + APP_VERSION, '');
    renderMiniChrome();
  }

  function renderSettingsDdayPage() {
    var list = byId('settings-dday-list');
    if (!list) return;
    var ddays = listDdays();
    if (!ddays.length) {
      list.innerHTML = '<div class="settings-dday-empty">아직 등록된 디데이가 없어요 ♡<br />‘＋ 디데이 추가’로 첫 디데이를 넣어 보세요</div>';
      return;
    }
    list.innerHTML = ddays.map(function (rec) {
      return '<div class="settings-dday-item">' +
        '<span class="dd-emoji">' + esc(rec.emoji || '♥') + '</span>' +
        '<span class="dd-text"><span class="dd-label">' + esc(rec.label) + '</span><span class="dd-date">' + esc(rec.date) + '</span></span>' +
        '<span class="dd-badge">' + esc(ddayBadge(rec)) + '</span>' +
        '<button type="button" class="dd-mini-btn" data-settings-dday-edit="' + esc(rec.id) + '">수정</button>' +
        '<button type="button" class="dd-mini-btn danger" data-settings-dday-delete="' + esc(rec.id) + '">삭제</button>' +
      '</div>';
    }).join('');
  }

  function switchSettingsPage(page, opts) {
    var target = SETTINGS_PAGES.indexOf(page) !== -1 ? page : 'main';
    state.settingsPage = target;
    var mainPage = byId('settings-main');
    if (mainPage) mainPage.classList.toggle('hidden', target !== 'main');
    var views = document.querySelectorAll('[data-settings-view]');
    Array.prototype.forEach.call(views, function (el) {
      el.classList.toggle('hidden', el.getAttribute('data-settings-view') !== target);
    });
    if (target === 'main') {
      renderSettingsMenu();
    } else if (target === 'dday') {
      renderSettingsDdayPage();
    } else if (target === 'miniphoto') {
      renderMiniPhotosSettings();
    } else if (target === 'supabase' || target === 'nickname') {
      renderSettingsMenu();
    }
    if (!(opts && opts.keepScroll)) {
      var main = byId('main');
      if (main) main.scrollTop = 0;
    }
  }

  function openSettingsPage(page) {
    state.settingsPage = SETTINGS_PAGES.indexOf(page) !== -1 ? page : 'main';
    switchTab('settings', { keepSettingsPage: true });
  }

  function renderSettings(fillInputs) {
    var s = state.settings;
    var inpUrl = byId('inp-url');
    var inpKey = byId('inp-key');
    var inpCouple = byId('inp-couple');
    if (fillInputs) {
      if (inpUrl && document.activeElement !== inpUrl) inpUrl.value = s.supabaseUrl || '';
      if (inpKey && document.activeElement !== inpKey) inpKey.value = s.supabaseAnonKey || '';
      if (inpCouple && document.activeElement !== inpCouple) inpCouple.value = s.coupleCode || DEFAULT_COUPLE;
    }
    var chips = byId('nickname-chips');
    if (chips) {
      chips.innerHTML = AUTHOR_NAMES.map(function (name) {
        var sel = s.myNickname === name;
        var style = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
        return '<button type="button" class="choice-chip' + (sel ? ' selected' : '') + '" data-nick="' + esc(name) + '" style="' + style + '">♥ ' + esc(name) + '</button>';
      }).join('');
    }
    renderSplashSettings();
    renderBgSettings();
    applySupabaseCollapseUI();
    renderSettingsMenu();
    if (state.settingsPage === 'dday') renderSettingsDdayPage();
    if (state.settingsPage === 'miniphoto') renderMiniPhotosSettings();
    updateRealtimeUI();
    updateSyncUI();
  }

  function applySupabaseCollapseUI() {
    // v1.4.0: Supabase 상세는 전용 하위 페이지에서 항상 펼쳐 보여줘요 (접기 기능 없음)
    var body = byId('supabase-body');
    var hint = byId('supabase-hint');
    var sub = byId('supabase-sub');
    if (body) body.classList.remove('hidden');
    if (hint) hint.textContent = '';
    if (sub) sub.style.display = '';
  }

  /* ---------------- Opening splash (device-private photo in localStorage) ---------------- */
  function loadSplashPhoto() {
    try { return localStorage.getItem(SPLASH_PHOTO_KEY) || ''; } catch (e) { return ''; }
  }

  function saveSplashPhoto(dataUrl) {
    try {
      localStorage.setItem(SPLASH_PHOTO_KEY, dataUrl);
      return true;
    } catch (e) {
      return false;
    }
  }

  function removeSplashPhoto() {
    try { localStorage.removeItem(SPLASH_PHOTO_KEY); } catch (e) {}
  }

  function renderSplashSettings() {
    var photo = loadSplashPhoto();
    var wrap = byId('splash-preview-wrap');
    if (wrap) {
      wrap.innerHTML = photo
        ? '<img class="splash-setting-thumb" src="' + photo + '" alt="오프닝 사진 미리보기" />'
        : '<div class="splash-setting-empty">아직 오프닝 사진이 없어요 ♡<br />사진을 고르면 앱을 열 때 잠깐 나타나요</div>';
    }
    var toggle = byId('splash-enabled-toggle');
    if (toggle) toggle.checked = state.settings.splashEnabled !== false;
    var delBtn = byId('splash-delete-btn');
    if (delBtn) delBtn.classList.toggle('hidden', !photo);
  }

  function hideSplashNow() {
    var el = byId('splash-overlay');
    clearTimeout(splashTimer);
    splashTimer = null;
    if (!el) return;
    el.classList.remove('splash-in', 'splash-out', 'has-photo', 'no-photo');
    el.classList.add('hidden');
  }

  function playSplash(force) {
    var el = byId('splash-overlay');
    if (!el) return;
    if (!force && state.settings.splashEnabled === false) return;
    var photo = loadSplashPhoto();
    var img = byId('splash-photo');
    var usePhoto = !!photo;
    if (img) {
      if (usePhoto) img.src = photo;
      else img.removeAttribute('src');
    }
    el.classList.remove('hidden', 'splash-in', 'splash-out');
    el.classList.toggle('has-photo', usePhoto);
    el.classList.toggle('no-photo', !usePhoto);
    // restart CSS animations (zoom / heart pulse)
    void el.offsetWidth;
    el.classList.add('splash-in');
    clearTimeout(splashTimer);
    // 0.35s fade-in + 1.5s hold, then 0.5s fade-out
    splashTimer = setTimeout(function () {
      el.classList.remove('splash-in');
      el.classList.add('splash-out');
      splashTimer = setTimeout(hideSplashNow, 520);
    }, 1850);
  }

  // v1.4.0: generic compressor (data URL) — splash photo uses 1080px, mini couple photos use 420px
  function compressDataUrl(file, maxDim, quality) {
    var q = quality || 0.82;
    var maxW = maxDim || 1080;
    return new Promise(function (resolve, reject) {
      var reader = new FileReader();
      reader.onerror = function () { reject(new Error('파일을 읽지 못했어요 ㅠㅠ')); };
      reader.onload = function () {
        var img = new Image();
        img.onerror = function () { reject(new Error('이미지를 불러오지 못했어요 ㅠㅠ')); };
        img.onload = function () {
          try {
            var w = img.naturalWidth || img.width;
            var h = img.naturalHeight || img.height;
            var scale = Math.min(1, maxW / Math.max(w, h));
            w = Math.max(1, Math.round(w * scale));
            h = Math.max(1, Math.round(h * scale));
            var canvas = document.createElement('canvas');
            canvas.width = w;
            canvas.height = h;
            var ctx = canvas.getContext('2d');
            ctx.fillStyle = '#FFFFFF';
            ctx.fillRect(0, 0, w, h);
            ctx.drawImage(img, 0, 0, w, h);
            resolve(canvas.toDataURL('image/jpeg', q));
          } catch (e) {
            reject(new Error('사진을 준비하지 못했어요 ㅠㅠ'));
          }
        };
        img.src = reader.result;
      };
      reader.readAsDataURL(file);
    });
  }

  function compressSplashPhoto(file, quality) {
    return compressDataUrl(file, 1080, quality);
  }

  function handleSplashFile(file) {
    if (!file) return;
    compressSplashPhoto(file).then(function (dataUrl) {
      var ok = saveSplashPhoto(dataUrl);
      if (!ok) {
        // Retry once with lighter quality when localStorage is tight
        compressSplashPhoto(file, 0.62).then(function (again) {
          if (saveSplashPhoto(again)) {
            renderSplashSettings();
            showToast('오프닝 사진을 저장했어요 ♥ (이 기기에만 보관)');
          } else {
            showToast('저장 공간이 부족해서 사진을 넣지 못했어요 ㅠㅠ');
          }
        }).catch(function () { showToast('사진을 불러오지 못했어요 ㅠㅠ'); });
        return;
      }
      renderSplashSettings();
      showToast('오프닝 사진을 저장했어요 ♥ (이 기기에만 보관)');
    }).catch(function (err) {
      showToast(err && err.message ? err.message : '사진을 불러오지 못했어요 ㅠㅠ');
    });
    var input = byId('splash-input');
    if (input) input.value = '';
  }

  function renderAll() {
    renderCalendar();
    renderMemos();
    renderPhotos();
    renderSettings(false);
  }

  /* ---------------- Modal helpers ---------------- */
  function closeModal() {
    var root = byId('modal-root');
    if (root) root.innerHTML = '';
  }

  function openModal(html, onDismiss) {
    var root = byId('modal-root');
    root.innerHTML = '<div class="modal-overlay" id="modal-overlay"><div class="modal-card" role="dialog" aria-modal="true">' + html + '</div></div>';
    var overlay = byId('modal-overlay');
    var dismiss = typeof onDismiss === 'function' ? onDismiss : closeModal;
    overlay.addEventListener('click', function (e) {
      if (e.target === overlay) dismiss();
    });
    return dismiss;
  }

  function openConfirm(opts) {
    openModal(
      '<h2 class="modal-title">' + esc(opts.title) + '</h2>' +
      '<p class="muted" style="font-size:13px;line-height:1.55;">' + esc(opts.message) + '</p>' +
      '<div class="modal-actions">' +
        '<button type="button" class="btn ghost" id="confirm-cancel">취소</button>' +
        '<button type="button" class="btn ghost danger" id="confirm-ok" style="font-weight:800;">' + esc(opts.confirmLabel || '삭제') + '</button>' +
      '</div>'
    );
    byId('confirm-cancel').addEventListener('click', closeModal);
    byId('confirm-ok').addEventListener('click', function () {
      closeModal();
      if (typeof opts.onConfirm === 'function') opts.onConfirm();
    });
  }

  /* ---------------- Event editor modal (v1.5.0: 시작일·종료일 날짜 피커 + 기간 일정) ---------------- */
  function openEventModal(existing) {
    var isEdit = !!existing;
    var defaultStart = (existing && existing.date) ? existing.date : (state.selectedDate || todayStr());
    var ev = existing
      ? Object.assign({}, existing)
      : {
          id: uid(), title: '', date: defaultStart, time: '',
          colorTag: '데이트', memo: '', author: state.settings.myNickname || '초르'
        };
    var initialParsed = parseColorTag(ev.colorTag);
    var initialEnd = (initialParsed.endDate && initialParsed.endDate > ev.date) ? initialParsed.endDate : ev.date;
    var draft = {
      id: ev.id, title: ev.title, date: ev.date, endDate: initialEnd, time: ev.time || '', memo: ev.memo, author: ev.author,
      tag: initialParsed.tag, hex: initialParsed.hex
    };
    var colorTouched = false;

    var tagButtons = COLOR_TAGS.map(function (tag) {
      var c = TAG_COLORS[tag];
      var sel = draft.tag === tag;
      var style = sel ? 'background:' + c[1] + ';color:' + c[0] + ';border-color:' + c[0] + ';' : '';
      return '<button type="button" class="choice-chip' + (sel ? ' selected' : '') + '" data-tag="' + esc(tag) + '" style="' + style + '">' + c[2] + ' ' + esc(tag) + '</button>';
    }).join('');
    var colorButtons = EVENT_COLORS.map(function (c) {
      var sel = draft.hex.toUpperCase() === c.hex.toUpperCase();
      return '<button type="button" class="color-swatch' + (sel ? ' selected' : '') + '" data-hex="' + c.hex + '" aria-label="' + esc(c.label) + '" title="' + esc(c.label) + '" style="background:' + c.hex + ';color:' + pillTextColor(c.hex) + ';">' + (sel ? '✓' : '') + '</button>';
    }).join('');
    var authorButtons = AUTHOR_NAMES.map(function (name) {
      var sel = draft.author === name;
      var style = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
      return '<button type="button" class="choice-chip' + (sel ? ' selected' : '') + '" data-author="' + esc(name) + '" style="' + style + '">♥ ' + esc(name) + '</button>';
    }).join('');
    var spanChipDefs = [['0', '당일'], ['1', '+1일'], ['2', '+2일'], ['3', '+3일']];
    var spanChips = spanChipDefs.map(function (p) {
      return '<button type="button" class="choice-chip span-chip" data-days="' + p[0] + '">' + p[1] + '</button>';
    }).join('');
    var previewTitle = (ev.title || '').trim() || '일정 제목 미리보기';

    openModal(
      '<h2 class="modal-title">' + (isEdit ? '일정 수정 ♥' : '일정 추가 ♥') + '</h2>' +
      '<div class="modal-form">' +
        '<input id="ev-title" class="text-input" placeholder="제목" value="' + esc(ev.title) + '" />' +
        '<div class="form-row">' +
          '<label class="picker-field"><span class="picker-label">시작일</span><input id="ev-date" class="text-input picker-input" type="date" value="' + esc(draft.date) + '" /></label>' +
          '<label class="picker-field"><span class="picker-label">종료일</span><input id="ev-end-date" class="text-input picker-input" type="date" value="' + esc(draft.endDate) + '" /></label>' +
        '</div>' +
        '<div class="chip-row span-chips" id="ev-span-chips">' + spanChips + '</div>' +
        '<div id="ev-span-summary" class="span-summary hidden"></div>' +
        '<div class="form-row time-row">' +
          '<label class="picker-field grow"><span class="picker-label">시간 (선택)</span><input id="ev-time" class="text-input picker-input" type="time" value="' + esc(ev.time || '') + '" /></label>' +
          '<button type="button" class="btn ghost small-btn" id="ev-time-clear">시간 지우기</button>' +
        '</div>' +
        '<div><p class="muted small">컬러 태그</p><div class="chip-row" id="ev-tags">' + tagButtons + '</div></div>' +
        '<div><p class="muted small">텍스트 배경색 (8가지)</p><div class="color-swatches" id="ev-colors">' + colorButtons + '</div></div>' +
        '<div class="ev-preview-box"><span id="ev-preview-pill" class="ev-preview-pill" style="background:' + draft.hex + ';color:' + pillTextColor(draft.hex) + ';">' + esc(previewTitle) + '</span></div>' +
        '<div><p class="muted small">작성자</p><div class="chip-row" id="ev-authors">' + authorButtons + '</div></div>' +
        '<textarea id="ev-memo" class="textarea-input" placeholder="메모 (선택)">' + esc(ev.memo) + '</textarea>' +
        '<p class="muted small">🔔 아이폰 홈 화면 앱(PWA)은 별도의 푸시 서버 없이 백그라운드 알림을 보낼 수 없어요. 대신 앱을 열면 달력 맨 위에 <b>오늘의 일정 알림 배너</b>가 떠요 ♥ (정해진 시간에 알림을 울리는 기능은 안드로이드 앱에 있어요)</p>' +
        '<p id="ev-error" class="small" style="color:#D9534F;"></p>' +
      '</div>' +
      '<div class="modal-actions">' +
        '<button type="button" class="btn ghost" id="ev-cancel">취소</button>' +
        '<button type="button" class="btn primary pill" id="ev-save">저장</button>' +
      '</div>'
    );

    var tagsEl = byId('ev-tags');
    var colorsEl = byId('ev-colors');
    var authorsEl = byId('ev-authors');
    var titleEl = byId('ev-title');
    var previewPill = byId('ev-preview-pill');
    var startEl = byId('ev-date');
    var endEl = byId('ev-end-date');
    var timeEl = byId('ev-time');
    var spanChipsEl = byId('ev-span-chips');
    var spanSummaryEl = byId('ev-span-summary');

    function refreshPreview() {
      if (!previewPill) return;
      previewPill.textContent = titleEl.value.trim() || '일정 제목 미리보기';
      previewPill.style.background = draft.hex;
      previewPill.style.color = pillTextColor(draft.hex);
    }

    function syncColorUI() {
      Array.prototype.forEach.call(colorsEl.children, function (b) {
        var sel = (b.getAttribute('data-hex') || '').toUpperCase() === draft.hex.toUpperCase();
        b.className = 'color-swatch' + (sel ? ' selected' : '');
        b.textContent = sel ? '✓' : '';
      });
      refreshPreview();
    }

    function syncSpanUI() {
      Array.prototype.forEach.call(spanChipsEl.children, function (b) {
        var days = parseInt(b.getAttribute('data-days'), 10) || 0;
        var target = addDaysStr(draft.date, days);
        var isSel = draft.endDate === target;
        b.className = 'choice-chip span-chip' + (isSel ? ' selected' : '');
        b.style.cssText = isSel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
      });
      var summary = eventSpanSummary(draft.date, draft.endDate);
      if (summary) {
        spanSummaryEl.textContent = '💕 ' + summary;
        spanSummaryEl.classList.remove('hidden');
      } else {
        spanSummaryEl.textContent = '';
        spanSummaryEl.classList.add('hidden');
      }
    }

    // v1.5.0: 종료일 >= 시작일 보장 (시작일을 종료일 뒤로 옮기면 종료일이 따라옵니다)
    function applyDateInputs(changed) {
      var s = parseDateStr(startEl.value) ? dateToStr(parseDateStr(startEl.value)) : draft.date;
      var e = parseDateStr(endEl.value) ? dateToStr(parseDateStr(endEl.value)) : draft.endDate;
      if (changed === 'start' && e < s) e = s;
      if (e < s) e = s;
      draft.date = s;
      draft.endDate = e;
      startEl.value = s;
      endEl.value = e;
      syncSpanUI();
    }

    startEl.addEventListener('change', function () { applyDateInputs('start'); });
    endEl.addEventListener('change', function () { applyDateInputs('end'); });

    spanChipsEl.addEventListener('click', function (e) {
      var btn = e.target.closest('[data-days]');
      if (!btn) return;
      var days = parseInt(btn.getAttribute('data-days'), 10) || 0;
      draft.date = parseDateStr(startEl.value) ? dateToStr(parseDateStr(startEl.value)) : draft.date;
      draft.endDate = addDaysStr(draft.date, days);
      startEl.value = draft.date;
      endEl.value = draft.endDate;
      syncSpanUI();
    });

    byId('ev-time-clear').addEventListener('click', function () { timeEl.value = ''; });

    tagsEl.addEventListener('click', function (e) {
      var btn = e.target.closest('[data-tag]');
      if (!btn) return;
      draft.tag = btn.getAttribute('data-tag');
      Array.prototype.forEach.call(tagsEl.children, function (b) {
        var t = b.getAttribute('data-tag');
        var c = TAG_COLORS[t];
        var sel = t === draft.tag;
        b.className = 'choice-chip' + (sel ? ' selected' : '');
        b.style.cssText = sel ? ('background:' + c[1] + ';color:' + c[0] + ';border-color:' + c[0] + ';') : '';
      });
      if (!colorTouched) {
        draft.hex = defaultHexForTag(draft.tag);
        syncColorUI();
      }
    });

    colorsEl.addEventListener('click', function (e) {
      var btn = e.target.closest('[data-hex]');
      if (!btn) return;
      draft.hex = btn.getAttribute('data-hex');
      colorTouched = true;
      syncColorUI();
    });

    titleEl.addEventListener('input', refreshPreview);

    authorsEl.addEventListener('click', function (e) {
      var btn = e.target.closest('[data-author]');
      if (!btn) return;
      draft.author = btn.getAttribute('data-author');
      Array.prototype.forEach.call(authorsEl.children, function (b) {
        var sel = b.getAttribute('data-author') === draft.author;
        b.className = 'choice-chip' + (sel ? ' selected' : '');
        b.style.cssText = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
      });
    });

    byId('ev-cancel').addEventListener('click', closeModal);
    byId('ev-save').addEventListener('click', function () {
      var title = titleEl.value.trim();
      var timeStr = timeEl.value.trim();
      var memo = byId('ev-memo').value.trim();
      var errEl = byId('ev-error');
      var parsedStart = parseDateStr(startEl.value.trim());
      var parsedEnd = parseDateStr(endEl.value.trim());
      var timeOk = !timeStr || /^([01]?\d|2[0-3]):[0-5]\d$/.test(timeStr);
      if (!title) { errEl.textContent = '제목을 입력해 주세요 ♡'; return; }
      if (!parsedStart) { errEl.textContent = '시작일을 선택해 주세요 ♡'; return; }
      var startStr = dateToStr(parsedStart);
      var endStr = parsedEnd ? dateToStr(parsedEnd) : startStr;
      if (endStr < startStr) endStr = startStr;
      if (!timeOk) { errEl.textContent = '시간은 HH:mm 형식으로 입력해 주세요 (예: 18:00)'; return; }
      var normalizedTime = '';
      if (timeStr) {
        var parts = timeStr.split(':');
        normalizedTime = pad2(parseInt(parts[0], 10)) + ':' + parts[1];
      }
      saveEvent(isEdit ? existing.id : null, {
        id: draft.id, title: title, date: startStr, time: normalizedTime,
        colorTag: encodeColorTag(draft.tag, draft.hex, endStr > startStr ? endStr : null),
        memo: memo, author: draft.author
      });
      closeModal();
    });

    syncSpanUI();
  }

  /* ---------------- D-Day editor modal (v1.3.0) ---------------- */
  function openDdayModal(existing) {
    var isEdit = !!existing;
    var draft = existing
      ? Object.assign({}, existing)
      : { id: '', label: '', date: todayStr(), mode: 'since', emoji: '♥' };

    var emojiButtons = DDAY_EMOJIS.map(function (em) {
      var sel = draft.emoji === em;
      var style = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
      return '<button type="button" class="choice-chip' + (sel ? ' selected' : '') + '" data-dday-emoji="' + esc(em) + '" style="' + style + '">' + esc(em) + '</button>';
    }).join('');
    var modeButtons = [['since', '기념일 (+N일)'], ['until', '다가오는 날 (D-N)']].map(function (m) {
      var sel = draft.mode === m[0];
      var style = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
      return '<button type="button" class="choice-chip' + (sel ? ' selected' : '') + '" data-dday-mode="' + m[0] + '" style="' + style + '">' + m[1] + '</button>';
    }).join('');

    openModal(
      '<h2 class="modal-title">' + (isEdit ? '디데이 수정 ♥' : '디데이 추가 ♥') + '</h2>' +
      '<div class="modal-form">' +
        '<div><p class="muted small">아이콘</p><div class="chip-row" id="dd-emojis">' + emojiButtons + '</div></div>' +
        '<input id="dd-label" class="text-input" placeholder="이름 (예: 사귄 날, 결혼기념일)" value="' + esc(draft.label) + '" />' +
        '<input id="dd-date" class="text-input" placeholder="YYYY-MM-DD" inputmode="numeric" value="' + esc(draft.date) + '" />' +
        '<div><p class="muted small">세는 방식</p><div class="chip-row" id="dd-modes">' + modeButtons + '</div></div>' +
        '<div class="ev-preview-box"><span id="dd-preview" class="ev-preview-pill" style="background:linear-gradient(90deg,#FFE4EC,#E9E0FF);color:#4A3B42;"></span></div>' +
        '<p class="muted small">디데이는 두 휴대폰이 실시간으로 함께 보여요 ♥ (메모장에는 보이지 않아요)</p>' +
        '<p id="dd-error" class="small" style="color:#D9534F;"></p>' +
      '</div>' +
      '<div class="modal-actions">' +
        (isEdit ? '<button type="button" class="btn ghost danger" id="dd-delete" style="font-weight:800;margin-right:auto;">삭제</button>' : '') +
        '<button type="button" class="btn ghost" id="dd-cancel">취소</button>' +
        '<button type="button" class="btn primary pill" id="dd-save">저장</button>' +
      '</div>'
    );

    var labelEl = byId('dd-label');
    var dateEl = byId('dd-date');
    var previewEl = byId('dd-preview');

    function refreshPreview() {
      if (!previewEl) return;
      var rec = { label: labelEl.value.trim(), date: dateEl.value.trim(), mode: draft.mode, emoji: draft.emoji };
      var badge = ddayBadge(rec);
      previewEl.textContent = rec.emoji + ' ' + (rec.label || '디데이 미리보기') + ' ' + (badge || '—');
    }

    var emojisEl = byId('dd-emojis');
    if (emojisEl) {
      emojisEl.addEventListener('click', function (e) {
        var btn = e.target.closest('[data-dday-emoji]');
        if (!btn) return;
        draft.emoji = btn.getAttribute('data-dday-emoji');
        Array.prototype.forEach.call(emojisEl.children, function (b) {
          var sel = b.getAttribute('data-dday-emoji') === draft.emoji;
          b.className = 'choice-chip' + (sel ? ' selected' : '');
          b.style.cssText = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
        });
        refreshPreview();
      });
    }
    var modesEl = byId('dd-modes');
    if (modesEl) {
      modesEl.addEventListener('click', function (e) {
        var btn = e.target.closest('[data-dday-mode]');
        if (!btn) return;
        draft.mode = btn.getAttribute('data-dday-mode');
        Array.prototype.forEach.call(modesEl.children, function (b) {
          var sel = b.getAttribute('data-dday-mode') === draft.mode;
          b.className = 'choice-chip' + (sel ? ' selected' : '');
          b.style.cssText = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
        });
        refreshPreview();
      });
    }
    labelEl.addEventListener('input', refreshPreview);
    dateEl.addEventListener('input', refreshPreview);
    refreshPreview();

    byId('dd-cancel').addEventListener('click', closeModal);
    byId('dd-save').addEventListener('click', function () {
      var errEl = byId('dd-error');
      var label = labelEl.value.trim();
      var parsed = parseDateStr(dateEl.value.trim());
      if (!label) { errEl.textContent = '이름을 입력해 주세요 ♡'; return; }
      if (!parsed) { errEl.textContent = '날짜를 YYYY-MM-DD 형식으로 입력해 주세요 (예: 2022-10-01)'; return; }
      saveDday(isEdit ? existing.id : null, {
        label: label, date: dateToStr(parsed), mode: draft.mode, emoji: draft.emoji || '♥'
      });
      closeModal();
      showToast(isEdit ? '디데이를 수정했어요 ♥' : '디데이를 추가했어요 ♥');
    });
    var delBtn = byId('dd-delete');
    if (delBtn) {
      delBtn.addEventListener('click', function () {
        var id = existing.id;
        openConfirm({
          title: '디데이를 지울까요?',
          message: '‘' + (existing.label || '디데이') + '’ 디데이가 삭제되고, 두 분의 휴대폰에서도 곧 사라져요.',
          confirmLabel: '삭제',
          onConfirm: function () {
            deleteMemo(id);
            showToast('디데이를 삭제했어요');
          }
        });
      });
    }
  }

  /* ---------------- Memo editor modal ---------------- */
  function openMemoModal(existing) {
    var isEdit = !!existing;
    var memo = existing
      ? Object.assign({}, existing, { items: (existing.items || []).map(function (it) { return Object.assign({}, it); }) })
      : { id: uid(), title: '', body: '', items: [], checklistMode: false, pinned: false, author: state.settings.myNickname || '초르' };
    var draftItems = memo.items.slice();
    var authorButtons = AUTHOR_NAMES.map(function (name) {
      var sel = memo.author === name;
      var style = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
      return '<button type="button" class="choice-chip' + (sel ? ' selected' : '') + '" data-author="' + esc(name) + '" style="' + style + '">♥ ' + esc(name) + '</button>';
    }).join('');

    openModal(
      '<h2 class="modal-title">' + (isEdit ? '메모 수정 ♥' : '새 메모 ♥') + '</h2>' +
      '<div class="modal-form">' +
        '<input id="memo-title" class="text-input" placeholder="제목" value="' + esc(memo.title) + '" />' +
        '<textarea id="memo-body" class="textarea-input" placeholder="내용 (선택)">' + esc(memo.body) + '</textarea>' +
        '<label class="switch-row"><span>☑ 체크리스트 모드</span><input type="checkbox" id="memo-checklist"' + (memo.checklistMode ? ' checked' : '') + ' /></label>' +
        '<div id="memo-items-wrap" class="' + (memo.checklistMode ? '' : 'hidden') + '">' +
          '<div id="memo-items"></div>' +
          '<button type="button" class="btn ghost" id="memo-add-item" style="margin-top:4px;">＋ 항목 추가</button>' +
        '</div>' +
        '<label class="switch-row"><span>📌 상단에 고정</span><input type="checkbox" id="memo-pinned"' + (memo.pinned ? ' checked' : '') + ' /></label>' +
        '<div><p class="muted small">작성자</p><div class="chip-row" id="memo-authors">' + authorButtons + '</div></div>' +
        '<p id="memo-error" class="small" style="color:#D9534F;"></p>' +
      '</div>' +
      '<div class="modal-actions">' +
        '<button type="button" class="btn ghost" id="memo-cancel">취소</button>' +
        '<button type="button" class="btn primary pill" id="memo-save">저장</button>' +
      '</div>'
    );

    var authorDraft = memo.author;
    var authorsEl = byId('memo-authors');
    authorsEl.addEventListener('click', function (e) {
      var btn = e.target.closest('[data-author]');
      if (!btn) return;
      authorDraft = btn.getAttribute('data-author');
      Array.prototype.forEach.call(authorsEl.children, function (b) {
        var sel = b.getAttribute('data-author') === authorDraft;
        b.className = 'choice-chip' + (sel ? ' selected' : '');
        b.style.cssText = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
      });
    });

    function renderItemsEditor() {
      var wrap = byId('memo-items');
      if (!wrap) return;
      if (!draftItems.length) {
        wrap.innerHTML = '<p class="muted small">항목을 추가해 보세요 ♡</p>';
        return;
      }
      wrap.innerHTML = draftItems.map(function (it, idx) {
        return '<div class="checklist-editor-row">' +
          '<input type="checkbox" data-idx="' + idx + '" data-role="check"' + (it.checked ? ' checked' : '') + ' style="width:20px;height:20px;accent-color:#F06292;flex:0 0 auto;" />' +
          '<input type="text" class="text-input" data-idx="' + idx + '" data-role="text" placeholder="항목" value="' + esc(it.text) + '" />' +
          '<button type="button" class="icon-x" data-idx="' + idx + '" data-role="remove">✕</button>' +
        '</div>';
      }).join('');
    }

    renderItemsEditor();

    byId('memo-checklist').addEventListener('change', function (e) {
      var wrap = byId('memo-items-wrap');
      if (e.target.checked) {
        wrap.classList.remove('hidden');
        if (!draftItems.length) {
          draftItems.push({ id: uid(), text: '', checked: false });
          renderItemsEditor();
        }
      } else {
        wrap.classList.add('hidden');
      }
    });

    byId('memo-add-item').addEventListener('click', function () {
      draftItems.push({ id: uid(), text: '', checked: false });
      renderItemsEditor();
    });

    var itemsWrap = byId('memo-items');
    itemsWrap.addEventListener('input', function (e) {
      var role = e.target.getAttribute('data-role');
      var idx = parseInt(e.target.getAttribute('data-idx'), 10);
      if (role === 'text' && !isNaN(idx) && draftItems[idx]) {
        draftItems[idx].text = e.target.value;
      }
    });
    itemsWrap.addEventListener('change', function (e) {
      var role = e.target.getAttribute('data-role');
      var idx = parseInt(e.target.getAttribute('data-idx'), 10);
      if (role === 'check' && !isNaN(idx) && draftItems[idx]) {
        draftItems[idx].checked = e.target.checked;
      }
    });
    itemsWrap.addEventListener('click', function (e) {
      var btn = e.target.closest('[data-role="remove"]');
      if (!btn) return;
      var idx = parseInt(btn.getAttribute('data-idx'), 10);
      if (!isNaN(idx)) {
        draftItems.splice(idx, 1);
        renderItemsEditor();
      }
    });

    byId('memo-cancel').addEventListener('click', closeModal);
    byId('memo-save').addEventListener('click', function () {
      var title = byId('memo-title').value.trim();
      var body = byId('memo-body').value.trim();
      var checklistMode = byId('memo-checklist').checked;
      var pinned = byId('memo-pinned').checked;
      var errEl = byId('memo-error');
      if (!title) {
        errEl.textContent = '제목을 입력해 주세요 ♡';
        return;
      }
      var cleanedItems = [];
      if (checklistMode) {
        cleanedItems = draftItems
          .map(function (it) { return { id: it.id || uid(), text: String(it.text || '').trim(), checked: !!it.checked }; })
          .filter(function (it) { return it.text.length > 0; });
      }
      saveMemo(isEdit ? existing.id : null, {
        id: memo.id, title: title, body: body, items: cleanedItems,
        checklistMode: checklistMode, pinned: pinned, author: authorDraft
      });
      closeModal();
    });
  }

  /* ---------------- Photo modals + compression ---------------- */
  function openPhotoMetaModal(opts) {
    var authorButtons = AUTHOR_NAMES.map(function (name) {
      var sel = opts.initialAuthor === name;
      var style = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
      return '<button type="button" class="choice-chip' + (sel ? ' selected' : '') + '" data-author="' + esc(name) + '" style="' + style + '">♥ ' + esc(name) + '</button>';
    }).join('');
    var dismiss = function () {
      closeModal();
      if (typeof opts.onCancel === 'function') opts.onCancel();
    };
    openModal(
      '<h2 class="modal-title">' + esc(opts.title) + '</h2>' +
      '<div class="modal-form">' +
        (opts.previewUrl ? '<img class="modal-preview-img" src="' + esc(opts.previewUrl) + '" alt="미리보기" />' : '') +
        '<input id="ph-date" class="text-input" placeholder="YYYY-MM-DD" inputmode="numeric" value="' + esc(opts.initialDate) + '" />' +
        '<textarea id="ph-caption" class="textarea-input" style="min-height:64px;" placeholder="사진 설명 (선택)">' + esc(opts.initialCaption) + '</textarea>' +
        '<div><p class="muted small">작성자</p><div class="chip-row" id="ph-authors">' + authorButtons + '</div></div>' +
        '<p id="ph-error" class="small" style="color:#D9534F;"></p>' +
      '</div>' +
      '<div class="modal-actions">' +
        '<button type="button" class="btn ghost" id="ph-cancel">취소</button>' +
        '<button type="button" class="btn primary pill" id="ph-save">' + esc(opts.confirmLabel || '저장') + '</button>' +
      '</div>',
      dismiss
    );
    var authorDraft = opts.initialAuthor;
    var authorsEl = byId('ph-authors');
    authorsEl.addEventListener('click', function (e) {
      var btn = e.target.closest('[data-author]');
      if (!btn) return;
      authorDraft = btn.getAttribute('data-author');
      Array.prototype.forEach.call(authorsEl.children, function (b) {
        var sel = b.getAttribute('data-author') === authorDraft;
        b.className = 'choice-chip' + (sel ? ' selected' : '');
        b.style.cssText = sel ? 'background:#FFE4EC;color:#F06292;border-color:#F06292;' : '';
      });
    });
    byId('ph-cancel').addEventListener('click', dismiss);
    byId('ph-save').addEventListener('click', function () {
      var parsed = parseDateStr(byId('ph-date').value);
      if (!parsed) {
        byId('ph-error').textContent = '날짜를 YYYY-MM-DD 형식으로 입력해 주세요 (예: 2026-12-25)';
        return;
      }
      var caption = byId('ph-caption').value.trim();
      var dateStr = dateToStr(parsed);
      closeModal();
      if (typeof opts.onConfirm === 'function') opts.onConfirm(dateStr, caption, authorDraft);
    });
  }

  function openPhotoEditModal(photo) {
    openPhotoMetaModal({
      title: '사진 정보 수정 ♥',
      previewUrl: '',
      initialDate: photo.date,
      initialCaption: photo.caption || '',
      initialAuthor: photo.author || state.settings.myNickname || '초르',
      confirmLabel: '저장',
      onCancel: function () {},
      onConfirm: function (date, caption, author) {
        updatePhotoMeta(photo.id, date, caption, author);
      }
    });
  }

  function openPhotoViewer(photo) {
    var root = byId('modal-root');
    var src = photoSrc(photo);
    root.innerHTML = '<div class="viewer-overlay" id="viewer-overlay">' +
      '<div class="viewer-close-row"><button type="button" class="icon-btn" id="viewer-close" aria-label="닫기">✕</button></div>' +
      (src ? '<img class="viewer-img" src="' + esc(src) + '" alt="' + esc(photo.caption || '사진') + '" />' : '<div class="viewer-img"></div>') +
      '<div class="viewer-meta">' +
        '<p class="muted small">' + esc(fmtDateKo(photo.date)) + '</p>' +
        (photo.caption ? '<p class="viewer-caption">' + esc(photo.caption) + '</p>' : '') +
        '<div class="viewer-actions">' +
          '<span class="author-badge">♥ ' + esc(photo.author) + '</span>' +
          '<button type="button" class="btn ghost" id="viewer-edit">수정</button>' +
          '<button type="button" class="btn ghost danger" id="viewer-delete">삭제</button>' +
        '</div>' +
      '</div>' +
    '</div>';
    var overlay = byId('viewer-overlay');
    overlay.addEventListener('click', function (e) {
      if (e.target === overlay) closeModal();
    });
    byId('viewer-close').addEventListener('click', closeModal);
    byId('viewer-edit').addEventListener('click', function () {
      closeModal();
      openPhotoEditModal(photo);
    });
    byId('viewer-delete').addEventListener('click', function () {
      closeModal();
      openConfirm({
        title: '사진을 지울까요?',
        message: '이 사진 기록이 삭제되고, 연결된 두 분의 휴대폰에서도 곧 사라져요.',
        confirmLabel: '삭제',
        onConfirm: function () { deletePhoto(photo.id); }
      });
    });
  }

  function compressImageFile(file) {
    return new Promise(function (resolve, reject) {
      var reader = new FileReader();
      reader.onerror = function () { reject(new Error('파일을 읽지 못했어요 ㅠㅠ')); };
      reader.onload = function () {
        var img = new Image();
        img.onerror = function () { reject(new Error('이미지를 불러오지 못했어요 ㅠㅠ')); };
        img.onload = function () {
          var w = img.naturalWidth || img.width;
          var h = img.naturalHeight || img.height;
          var scale = Math.min(1, MAX_DIMENSION / Math.max(w, h));
          w = Math.max(1, Math.round(w * scale));
          h = Math.max(1, Math.round(h * scale));
          try {
            var canvas = document.createElement('canvas');
            canvas.width = w;
            canvas.height = h;
            var ctx = canvas.getContext('2d');
            ctx.fillStyle = '#FFFFFF';
            ctx.fillRect(0, 0, w, h);
            ctx.drawImage(img, 0, 0, w, h);
            canvas.toBlob(function (blob) {
              if (!blob) {
                reject(new Error('사진 압축에 실패했어요 ㅠㅠ'));
                return;
              }
              resolve({ blob: blob, width: w, height: h });
            }, 'image/jpeg', JPEG_QUALITY);
          } catch (e) {
            reject(new Error('사진 압축에 실패했어요 ㅠㅠ'));
          }
        };
        img.src = reader.result;
      };
      reader.readAsDataURL(file);
    });
  }

  function handlePhotoFile(file) {
    if (!file) return;
    var banner = byId('processing-banner');
    if (banner) banner.classList.remove('hidden');
    compressImageFile(file).then(function (compressed) {
      if (banner) banner.classList.add('hidden');
      var previewUrl = URL.createObjectURL(compressed.blob);
      var saved = false;
      openPhotoMetaModal({
        title: '사진 추가 ♥',
        previewUrl: previewUrl,
        initialDate: todayStr(),
        initialCaption: '',
        initialAuthor: state.settings.myNickname || '초르',
        confirmLabel: '저장',
        onCancel: function () {
          if (!saved) {
            try { URL.revokeObjectURL(previewUrl); } catch (e) {}
          }
        },
        onConfirm: function (date, caption, author) {
          saved = true;
          var photoId = uid();
          var photo = {
            id: photoId, date: date, caption: caption, author: author,
            localPath: '', storagePath: photoId + '.jpg', uploaded: false,
            width: compressed.width, height: compressed.height,
            updatedAt: Date.now(), deleted: false
          };
          state.pendingPhotoBlobs[photoId] = compressed.blob;
          state.localPhotoUrls[photoId] = previewUrl;
          state.data.photos.push(photo);
          persistData();
          renderAll();
          scheduleSyncSoon(100);
          if (!isConfigured()) showToast('사진을 저장했어요 ♥ (Supabase 연결 시 자동 업로드)');
        }
      });
    }).catch(function (err) {
      if (banner) banner.classList.add('hidden');
      showToast(err && err.message ? err.message : '사진을 불러오지 못했어요 ㅠㅠ');
    });
    var input = byId('photo-input');
    if (input) input.value = '';
  }

  /* ---------------- Settings actions ---------------- */
  function readSettingsInputs() {
    var urlVal = (byId('inp-url').value || '').trim().replace(/\/+$/, '');
    var keyVal = (byId('inp-key').value || '').trim();
    var coupleVal = (byId('inp-couple').value || '').trim() || DEFAULT_COUPLE;
    return Object.assign({}, state.settings, {
      supabaseUrl: urlVal,
      supabaseAnonKey: keyVal,
      coupleCode: coupleVal
    });
  }

  function saveSettingsFromInputs(showToastFlag) {
    var updated = readSettingsInputs();
    var prev = state.settings;
    var connectionChanged = prev.supabaseUrl !== updated.supabaseUrl ||
      prev.supabaseAnonKey !== updated.supabaseAnonKey ||
      prev.coupleCode !== updated.coupleCode ||
      isConfigured() !== (!!(updated.supabaseUrl && updated.supabaseAnonKey && updated.coupleCode && /^https?:\/\//.test(updated.supabaseUrl)));
    state.settings = updated;
    persistSettings();
    if (isConfigured()) {
      if (showToastFlag) showToast('저장했어요 ♥ 실시간 연결을 시작할게요!');
      if (connectionChanged) {
        stopRealtime();
        startRealtime();
      } else {
        startRealtime();
      }
      syncNow(false);
    } else {
      stopRealtime();
      if (showToastFlag) showToast('저장했어요 ♥ (로컬 모드로 동작해요)');
    }
    renderSettings(true);
    updateRealtimeUI();
    updateSyncUI();
  }

  function switchTab(tab, opts) {
    state.tab = tab;
    var screens = document.querySelectorAll('.screen');
    Array.prototype.forEach.call(screens, function (s) {
      s.classList.toggle('active', s.id === 'screen-' + tab);
    });
    var navItems = document.querySelectorAll('.nav-item');
    Array.prototype.forEach.call(navItems, function (b) {
      b.classList.toggle('active', b.getAttribute('data-tab') === tab);
    });
    if (tab === 'settings') {
      // v1.4.0: 설정 탭을 누르면 메인 메뉴부터 (미니 사진 탭으로 들어올 때는 keepSettingsPage)
      if (!(opts && opts.keepSettingsPage)) state.settingsPage = 'main';
      renderSettings(true);
      switchSettingsPage(state.settingsPage || 'main', { keepScroll: true });
    }
    var main = byId('main');
    if (main) main.scrollTop = 0;
  }

  /* ---------------- Global event wiring ---------------- */
  function wireEvents() {
    var navItems = document.querySelectorAll('.nav-item');
    Array.prototype.forEach.call(navItems, function (btn) {
      btn.addEventListener('click', function () {
        switchTab(btn.getAttribute('data-tab'));
      });
    });

    byId('cal-prev').addEventListener('click', function () {
      state.calMonth -= 1;
      if (state.calMonth < 0) { state.calMonth = 11; state.calYear -= 1; }
      renderCalendar();
    });
    byId('cal-next').addEventListener('click', function () {
      state.calMonth += 1;
      if (state.calMonth > 11) { state.calMonth = 0; state.calYear += 1; }
      renderCalendar();
    });
    byId('cal-today').addEventListener('click', function () {
      var now = new Date();
      state.calYear = now.getFullYear();
      state.calMonth = now.getMonth();
      state.selectedDate = todayStr();
      renderCalendar();
    });

    byId('dday-strip').addEventListener('click', function (e) {
      // v1.4.0: 디데이 줄의 미니 커플 사진 배지 → 설정 → 미니 커플 사진
      if (e.target.closest('#dday-mini-photo')) {
        openSettingsPage('miniphoto');
        return;
      }
      var addChip = e.target.closest('#dday-add-chip');
      if (addChip) {
        openDdayModal(null);
        return;
      }
      var item = e.target.closest('.dday-item');
      if (item) {
        var ddayId = item.getAttribute('data-dday-id');
        var rec = listDdays().filter(function (r) { return r.id === ddayId; })[0];
        if (rec) openDdayModal(rec);
        return;
      }
      var chip = e.target.closest('.dday-chip');
      if (!chip) return;
      var ds = chip.getAttribute('data-date');
      var d = parseDateStr(ds);
      if (!d) return;
      state.selectedDate = ds;
      state.calYear = d.getFullYear();
      state.calMonth = d.getMonth();
      renderCalendar();
    });

    var todayBannerEl = byId('today-banner');
    if (todayBannerEl) {
      todayBannerEl.addEventListener('click', function (e) {
        if (e.target.closest('#today-banner-close')) {
          state.todayBannerDismissed = true;
          renderTodayBanner();
        }
      });
    }

    var bgPickBtn = byId('bg-pick-btn');
    if (bgPickBtn) {
      bgPickBtn.addEventListener('click', function () {
        var inp = byId('bg-input');
        if (inp) inp.click();
      });
    }
    var bgInput = byId('bg-input');
    if (bgInput) {
      bgInput.addEventListener('change', function (e) {
        var file = e.target.files && e.target.files[0];
        if (file) handleBgFile(file);
      });
    }
    var bgDeleteBtn = byId('bg-delete-btn');
    if (bgDeleteBtn) {
      bgDeleteBtn.addEventListener('click', function () {
        removeBgPhoto();
        applyBgPhotoToBody();
        renderBgSettings();
        showToast('앱 배경사진을 삭제했어요');
      });
    }
    var bgModeChips = byId('bg-mode-chips');
    if (bgModeChips) {
      bgModeChips.addEventListener('click', function (e) {
        var btn = e.target.closest('[data-bg-mode]');
        if (!btn) return;
        var mode = btn.getAttribute('data-bg-mode');
        state.settings.bgMode = (mode === 'soft' || mode === 'clear') ? mode : 'normal';
        persistSettings();
        applyBgPhotoToBody();
        renderBgSettings();
        showToast('배경 밝기를 바꿨어요 ♥');
      });
    }

    byId('calendar-grid').addEventListener('click', function (e) {
      var cell = e.target.closest('.cal-cell');
      if (!cell) return;
      var ds = cell.getAttribute('data-date');
      var d = parseDateStr(ds);
      if (!d) return;
      state.selectedDate = ds;
      if (d.getMonth() !== state.calMonth || d.getFullYear() !== state.calYear) {
        state.calYear = d.getFullYear();
        state.calMonth = d.getMonth();
      }
      renderCalendar();
    });

    byId('add-event-btn').addEventListener('click', function () {
      openEventModal(null);
    });

    var splashOverlay = byId('splash-overlay');
    if (splashOverlay) {
      splashOverlay.addEventListener('click', function () { hideSplashNow(); });
    }
    var splashInput = byId('splash-input');
    if (splashInput) {
      splashInput.addEventListener('change', function (e) {
        var file = e.target.files && e.target.files[0];
        if (file) handleSplashFile(file);
      });
    }
    byId('splash-preview-btn').addEventListener('click', function () {
      playSplash(true);
    });
    byId('splash-delete-btn').addEventListener('click', function () {
      removeSplashPhoto();
      renderSplashSettings();
      showToast('오프닝 사진을 삭제했어요');
    });
    byId('splash-enabled-toggle').addEventListener('change', function (e) {
      state.settings.splashEnabled = !!e.target.checked;
      persistSettings();
      showToast(state.settings.splashEnabled ? '오프닝 화면을 켰어요 ♥' : '오프닝 화면을 껐어요');
    });

    byId('event-list').addEventListener('click', function (e) {
      var btn = e.target.closest('[data-action]');
      if (!btn) return;
      var action = btn.getAttribute('data-action');
      var id = btn.getAttribute('data-id');
      var ev = state.data.events.find(function (x) { return x.id === id; });
      if (!ev) return;
      if (action === 'edit-event') {
        openEventModal(ev);
      } else if (action === 'delete-event') {
        openConfirm({
          title: '일정을 지울까요?',
          message: '‘' + ev.title + '’ 일정이 삭제되고, 연결된 두 분의 휴대폰에서도 곧 사라져요.',
          confirmLabel: '삭제',
          onConfirm: function () { deleteEvent(id); }
        });
      }
    });

    byId('add-memo-btn').addEventListener('click', function () {
      openMemoModal(null);
    });

    byId('memo-list').addEventListener('click', function (e) {
      var btn = e.target.closest('[data-action]');
      if (!btn) return;
      var action = btn.getAttribute('data-action');
      var id = btn.getAttribute('data-id');
      var memo = state.data.memos.find(function (m) { return m.id === id; });
      if (!memo) return;
      if (action === 'pin-memo') {
        toggleMemoPin(id);
      } else if (action === 'edit-memo') {
        openMemoModal(memo);
      } else if (action === 'delete-memo') {
        openConfirm({
          title: '메모를 지울까요?',
          message: '‘' + (memo.title || '제목 없는 메모') + '’ 메모가 삭제되고, 연결된 두 분의 휴대폰에서도 곧 사라져요.',
          confirmLabel: '삭제',
          onConfirm: function () { deleteMemo(id); }
        });
      }
    });

    byId('memo-list').addEventListener('change', function (e) {
      var cb = e.target;
      if (cb && cb.type === 'checkbox' && cb.getAttribute('data-memo-id')) {
        toggleCheckItem(cb.getAttribute('data-memo-id'), cb.getAttribute('data-item-id'));
      }
    });

    byId('photo-input').addEventListener('change', function (e) {
      var file = e.target.files && e.target.files[0];
      if (file) handlePhotoFile(file);
    });

    byId('photo-feed').addEventListener('click', function (e) {
      var del = e.target.closest('[data-photo-delete]');
      if (del) {
        var delId = del.getAttribute('data-photo-delete');
        openConfirm({
          title: '사진을 지울까요?',
          message: '이 사진 기록이 삭제되고, 연결된 두 분의 휴대폰에서도 곧 사라져요.',
          confirmLabel: '삭제',
          onConfirm: function () { deletePhoto(delId); }
        });
        return;
      }
      var card = e.target.closest('.polaroid');
      if (card) {
        var pid = card.getAttribute('data-photo-id');
        var photo = state.data.photos.find(function (p) { return p.id === pid; });
        if (photo) openPhotoViewer(photo);
      }
    });

    byId('nickname-chips').addEventListener('click', function (e) {
      var btn = e.target.closest('[data-nick]');
      if (!btn) return;
      var name = btn.getAttribute('data-nick');
      if (AUTHOR_NAMES.indexOf(name) === -1) return;
      state.settings.myNickname = name;
      persistSettings();
      renderSettings(false);
      showToast('닉네임을 ♥ ' + name + '(으)로 바꿨어요');
    });

    // ---- v1.4.0: 설정 메뉴 목록 ↔ 하위 페이지 ----
    var settingsMenu = byId('settings-menu');
    if (settingsMenu) {
      settingsMenu.addEventListener('click', function (e) {
        var row = e.target.closest('[data-settings-page]');
        if (!row) return;
        switchSettingsPage(row.getAttribute('data-settings-page'));
      });
    }
    var settingsBackBtns = document.querySelectorAll('[data-settings-back]');
    Array.prototype.forEach.call(settingsBackBtns, function (btn) {
      btn.addEventListener('click', function () { switchSettingsPage('main'); });
    });
    var profileCard = byId('settings-profile-card');
    if (profileCard) {
      profileCard.addEventListener('click', function () { switchSettingsPage('miniphoto'); });
    }
    var headerMiniCouple = byId('header-mini-couple');
    if (headerMiniCouple) {
      headerMiniCouple.addEventListener('click', function () { openSettingsPage('miniphoto'); });
    }
    var memoMiniSticker = byId('memo-mini-sticker');
    if (memoMiniSticker) {
      memoMiniSticker.addEventListener('click', function () { openSettingsPage('miniphoto'); });
    }

    var settingsDdayAdd = byId('settings-dday-add');
    if (settingsDdayAdd) {
      settingsDdayAdd.addEventListener('click', function () { openDdayModal(null); });
    }
    var settingsDdayList = byId('settings-dday-list');
    if (settingsDdayList) {
      settingsDdayList.addEventListener('click', function (e) {
        var del = e.target.closest('[data-settings-dday-delete]');
        if (del) {
          var delId = del.getAttribute('data-settings-dday-delete');
          var delRec = listDdays().filter(function (r) { return r.id === delId; })[0];
          if (!delRec) return;
          openConfirm({
            title: '디데이를 지울까요?',
            message: '‘' + delRec.label + '’ 디데이가 삭제되고, 두 분의 휴대폰에서도 곧 사라져요.',
            confirmLabel: '삭제',
            onConfirm: function () {
              deleteMemo(delId);
              showToast('디데이를 삭제했어요');
            }
          });
          return;
        }
        var editBtn = e.target.closest('[data-settings-dday-edit]');
        if (editBtn) {
          var editId = editBtn.getAttribute('data-settings-dday-edit');
          var editRec = listDdays().filter(function (r) { return r.id === editId; })[0];
          if (editRec) openDdayModal(editRec);
        }
      });
    }

    var miniSlots = byId('mini-photo-slots');
    if (miniSlots) {
      miniSlots.addEventListener('click', function (e) {
        var pick = e.target.closest('[data-mini-pick]');
        if (pick) {
          state.miniPhotoTargetSlot = parseInt(pick.getAttribute('data-mini-pick'), 10) || 1;
          var inp = byId('mini-photo-input');
          if (inp) { inp.value = ''; inp.click(); }
          return;
        }
        var del = e.target.closest('[data-mini-delete]');
        if (del) {
          var slot = parseInt(del.getAttribute('data-mini-delete'), 10) || 1;
          removeMiniPhoto(slot);
          renderMiniPhotosSettings();
          renderMiniChrome();
          renderSettingsMenu();
          renderDdayStrip();
          showToast(slot + '번 미니 커플 사진을 삭제했어요');
        }
      });
    }
    var miniPhotoInput = byId('mini-photo-input');
    if (miniPhotoInput) {
      miniPhotoInput.addEventListener('change', function (e) {
        var file = e.target.files && e.target.files[0];
        var slot = state.miniPhotoTargetSlot || 1;
        if (file) handleMiniPhotoFile(slot, file);
        e.target.value = '';
      });
    }

    // v1.4.0 steering: master visibility & gallery-fallback switches
    var miniVisibleToggle = byId('mini-visible-toggle');
    if (miniVisibleToggle) {
      miniVisibleToggle.addEventListener('change', function (e) {
        var on = !!e.target.checked;
        setMiniPhotosVisible(on);
        renderMiniPhotosSettings();
        renderMiniChrome();
        renderSettingsMenu();
        renderDdayStrip();
        showToast(on ? '앱 안에 미니 사진을 표시할게요 ♥' : '앱 안의 미니 사진을 모두 숨겼어요');
      });
    }
    var miniGalleryToggle = byId('mini-gallery-toggle');
    if (miniGalleryToggle) {
      miniGalleryToggle.addEventListener('change', function (e) {
        var on = !!e.target.checked;
        setUseMiniPhotoGalleryFallback(on);
        renderMiniPhotosSettings();
        renderMiniChrome();
        renderSettingsMenu();
        renderDdayStrip();
        showToast(on ? '빈 자리를 최근 사진기록으로 채울게요 ♥' : '빈 자리는 앱에 표시하지 않을게요');
      });
    }

    byId('save-settings-btn').addEventListener('click', function () {
      saveSettingsFromInputs(true);
    });

    byId('sync-now-btn').addEventListener('click', function () {
      saveSettingsFromInputs(false);
      if (!isConfigured()) {
        showToast('Project URL · Anon Key · 방 코드를 먼저 입력해 주세요!');
        return;
      }
      syncNow(true);
    });

    byId('clear-samples-btn').addEventListener('click', function () {
      openConfirm({
        title: '샘플 데이터를 지울까요?',
        message: '처음에 넣어 둔 샘플 일정 4개와 샘플 메모 2개만 지워져요. 직접 만든 데이터는 그대로 남아요 ♥',
        confirmLabel: '지우기',
        onConfirm: function () {
          clearSamples();
          showToast('샘플 데이터를 지웠어요 ♥');
        }
      });
    });

    byId('clear-all-btn').addEventListener('click', function () {
      openConfirm({
        title: '모든 데이터를 삭제할까요?',
        message: '이 기기의 일정·메모·사진이 모두 삭제되고, Supabase에 연결되어 있으면 두 분의 휴대폰에서도 삭제돼요. 되돌릴 수 없어요!',
        confirmLabel: '모두 삭제',
        onConfirm: function () {
          clearAllData();
          showToast('모든 데이터를 삭제했어요');
        }
      });
    });

    document.addEventListener('visibilitychange', function () {
      if (document.visibilityState === 'visible' && isConfigured()) {
        syncNow(false);
        startRealtime();
      }
    });
    window.addEventListener('online', function () {
      if (isConfigured()) {
        syncNow(false);
        startRealtime();
      }
    });
    window.addEventListener('pageshow', function () {
      if (isConfigured()) syncNow(false);
    });
    window.addEventListener('focus', function () {
      if (isConfigured() && document.visibilityState === 'visible') syncNow(false);
    });
  }

  /* ---------------- Init ---------------- */
  function registerServiceWorker() {
    if (!('serviceWorker' in navigator)) return;
    try {
      navigator.serviceWorker.register('./sw.js').catch(function () {});
    } catch (e) {}
  }

  function init() {
    // v1.5.0: apply a private #url=&key=&code= setup hash once, then wipe it from the URL bar
    try { importSettingsFromHash(); } catch (e) {}
    // v1.4.0: Supabase 상세는 전용 하위 페이지에서 항상 펼쳐서 보여줘요
    state.supabaseExpanded = true;
    wireEvents();
    applyBgPhotoToBody();
    renderSettings(true);
    renderAll();
    switchSettingsPage('main', { keepScroll: true });
    playSplash(false);
    registerServiceWorker();
    if (isConfigured()) {
      startRealtime();
      syncNow(false);
    }
    // Light safety-net poll while the page is visible (Realtime is the primary path)
    setInterval(function () {
      if (document.visibilityState === 'visible' && isConfigured() && !state.syncing) {
        syncNow(false);
      }
    }, 60000);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
