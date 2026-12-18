/* Frog Studios platform: API client, session, theme, shared UI helpers. */
const THEME_ICON = '<svg class="ti-moon" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true"><path d="M20 14.5A8 8 0 0 1 9.5 4a8 8 0 1 0 10.5 10.5Z"/></svg><svg class="ti-sun" viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.6" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v2M12 20v2M4.9 4.9l1.4 1.4M17.7 17.7l1.4 1.4M2 12h2M20 12h2M4.9 19.1l1.4-1.4M17.7 6.3l1.4-1.4"/></svg>';
(function () {
  'use strict';
  const API = (window.FROG_API_BASE || '').replace(/\/$/, '');
  const TOKEN_KEY = 'frog.token', USER_KEY = 'frog.user';

  // ---- theme (shared with the main site, which uses the same 'theme' key)
  const root = document.documentElement;
  root.setAttribute('data-theme', localStorage.getItem('theme') || 'light');
  function toggleTheme() {
    const next = root.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
    root.setAttribute('data-theme', next);
    localStorage.setItem('theme', next);
    document.querySelectorAll('[data-theme-toggle]').forEach(b => b.setAttribute('aria-label', next === 'dark' ? 'Switch to light theme' : 'Switch to dark theme'));
    document.dispatchEvent(new CustomEvent('frog:theme'));
  }

  // ---- session
  const session = {
    get token() { return localStorage.getItem(TOKEN_KEY); },
    get user() { try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null'); } catch { return null; } },
    set(token, user) { localStorage.setItem(TOKEN_KEY, token); localStorage.setItem(USER_KEY, JSON.stringify(user)); },
    clear() { localStorage.removeItem(TOKEN_KEY); localStorage.removeItem(USER_KEY); },
    home(user) { return !user ? '/login.html' : user.role === 'CLIENT' ? '/dashboard.html' : '/console.html'; }
  };

  // ---- API
  async function api(path, opts = {}) {
    const headers = Object.assign({}, opts.headers || {});
    if (session.token) headers['Authorization'] = 'Bearer ' + session.token;
    let body = opts.body;
    if (body && !(body instanceof FormData) && typeof body !== 'string') { headers['Content-Type'] = 'application/json'; body = JSON.stringify(body); }
    let res;
    try { res = await fetch(API + path, { method: opts.method || (body ? 'POST' : 'GET'), headers, body }); }
    catch { throw new Error('Could not reach Frog Studios. Check your connection and try again.'); }
    let data = null;
    try { data = await res.json(); } catch { /* empty body */ }
    if (res.status === 401 && opts.auth !== false) {
      session.clear();
      if (!location.pathname.endsWith('login.html')) location.href = '/login.html?next=' + encodeURIComponent(location.pathname + location.search);
    }
    if (!res.ok) throw new Error((data && data.error) || ('Request failed (' + res.status + ')'));
    return data;
  }

  /** Redirects to login unless the stored user has one of the roles. Returns the user. */
  function requireRole(...roles) {
    const u = session.user;
    if (!session.token || !u) { location.href = '/login.html?next=' + encodeURIComponent(location.pathname); return null; }
    if (roles.length && !roles.includes(u.role)) { location.href = session.home(u); return null; }
    return u;
  }

  // ---- formatting
  const nf = new Intl.NumberFormat('en-IN');
  const fmt = {
    num: v => nf.format(Math.round(v || 0)),
    compact: v => { v = Number(v || 0); const a = Math.abs(v); return a >= 1e7 ? (v / 1e7).toFixed(1).replace(/\.0$/, '') + 'Cr' : a >= 1e5 ? (v / 1e5).toFixed(1).replace(/\.0$/, '') + 'L' : a >= 1e3 ? (v / 1e3).toFixed(1).replace(/\.0$/, '') + 'K' : String(Math.round(v)); },
    money: v => '₹' + nf.format(Math.round(v || 0)),
    pct: v => (Number(v || 0)).toFixed(2).replace(/\.?0+$/, '') + '%',
    date: s => s ? new Date(s.length === 10 ? s + 'T00:00:00' : s).toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' }) : '—',
    short: s => new Date(s + 'T00:00:00').toLocaleDateString('en-IN', { day: 'numeric', month: 'short' }),
    platform: s => ({ INSTAGRAM: 'Instagram', YOUTUBE: 'YouTube', LINKEDIN: 'LinkedIn', FACEBOOK: 'Facebook', X: 'X', WEBSITE: 'Website', GOOGLE_ADS: 'Google Ads', OTHER: 'Other' }[s] || s),
    title: s => String(s || '').toLowerCase().replace(/_/g, ' ').replace(/\b\w/g, c => c.toUpperCase())
  };
  const esc = s => String(s == null ? '' : s).replace(/[&<>"']/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

  // ---- shared top bar
  function topbar(active) {
    const u = session.user;
    const links = [['/index.html', 'Studio'], ['/brand-dna.html', 'Brand DNA']];
    if (u && u.role === 'CLIENT') links.push(['/dashboard.html', 'Dashboard']);
    if (u && u.role !== 'CLIENT') links.push(['/console.html', 'Console']);
    const dark = root.getAttribute('data-theme') === 'dark';
    const el = document.createElement('header');
    el.className = 'pbar';
    el.innerHTML = '<div class="wrap"><a class="brand" href="/index.html" aria-label="Frog Studios home">'
      + '<img class="light" src="/images/logo-header-light.png" alt="Frog Studios"><img class="dark" src="/images/logo-header-dark.png" alt="" aria-hidden="true"></a>'
      + '<nav aria-label="Platform">' + links.map(([h, t]) => '<a href="' + h + '"' + (t === active ? ' aria-current="page"' : '') + '>' + t + '</a>').join('')
      + (u ? '' : '<a href="/login.html"' + (active === 'Login' ? ' aria-current="page"' : '') + '>Client login</a>') + '</nav>'
      + (u ? '<div class="who"><span class="muted">' + esc(u.name) + '</span><button class="btn ghost sm" data-logout>Sign out</button></div>' : '')
      + '<button class="icon-btn" data-theme-toggle aria-label="' + (dark ? 'Switch to light theme' : 'Switch to dark theme') + '">' + THEME_ICON + '</button></div>';
    document.body.prepend(el);
    el.querySelector('[data-theme-toggle]').addEventListener('click', toggleTheme);
    const lo = el.querySelector('[data-logout]');
    if (lo) lo.addEventListener('click', () => { session.clear(); location.href = '/login.html'; });
  }

  function footer() {
    const f = document.createElement('footer');
    f.className = 'pfoot';
    f.innerHTML = '<div class="wrap"><span>© ' + new Date().getFullYear() + ' Frog Studios. Made in Hyderabad.</span>'
      + '<a href="/terms.html">Terms</a><a href="/privacy.html">Privacy</a><a href="/index.html#contact">Contact</a>'
      + '<a class="sp" href="mailto:frogstudiozz@gmail.com">frogstudiozz@gmail.com</a></div>';
    document.body.append(f);
  }

  function reveal() {
    const io = 'IntersectionObserver' in window ? new IntersectionObserver(es => es.forEach(e => { if (e.isIntersecting) { e.target.classList.add('in'); io.unobserve(e.target); } }), { threshold: .12 }) : null;
    document.querySelectorAll('.reveal:not(.in)').forEach(el => io ? io.observe(el) : el.classList.add('in'));
  }

  // ---- charts (single-series line with crosshair tooltip)
  function lineChart(host, labels, values, opts = {}) {
    const W = 760, H = opts.height || 260, P = { l: 48, r: 14, t: 14, b: 28 };
    const max = Math.max(1, ...values), nice = niceMax(max);
    const x = i => P.l + (labels.length <= 1 ? 0 : i * (W - P.l - P.r) / (labels.length - 1));
    const y = v => P.t + (H - P.t - P.b) * (1 - v / nice);
    const ticks = [0, .25, .5, .75, 1].map(f => f * nice);
    const pts = values.map((v, i) => x(i).toFixed(1) + ',' + y(v).toFixed(1));
    const every = Math.max(1, Math.ceil(labels.length / 6));
    const fmtY = opts.format || fmt.compact;
    host.innerHTML = '<svg viewBox="0 0 ' + W + ' ' + H + '" role="img" aria-label="' + esc(opts.label || 'Trend') + '">'
      + '<g class="axis">' + ticks.map(t => '<line class="gridline" x1="' + P.l + '" x2="' + (W - P.r) + '" y1="' + y(t) + '" y2="' + y(t) + '"/><text x="' + (P.l - 8) + '" y="' + (y(t) + 4) + '" text-anchor="end">' + fmtY(t) + '</text>').join('')
      + labels.map((l, i) => i % every === 0 ? '<text x="' + x(i) + '" y="' + (H - 8) + '" text-anchor="middle">' + fmt.short(l) + '</text>' : '').join('') + '</g>'
      + '<line class="baseline" x1="' + P.l + '" x2="' + (W - P.r) + '" y1="' + y(0) + '" y2="' + y(0) + '"/>'
      + '<path class="area" d="M' + x(0) + ',' + y(0) + ' L' + pts.join(' L') + ' L' + x(values.length - 1) + ',' + y(0) + 'Z"/>'
      + '<polyline class="line" points="' + pts.join(' ') + '"/>'
      + '<line class="cross" y1="' + P.t + '" y2="' + y(0) + '" visibility="hidden"/><circle class="dot" r="5" visibility="hidden"/>'
      + '<rect x="' + P.l + '" y="0" width="' + (W - P.l - P.r) + '" height="' + H + '" fill="transparent" data-hit/></svg><div class="tip" role="status"></div>';
    const svg = host.querySelector('svg'), tip = host.querySelector('.tip'), cross = svg.querySelector('.cross'), dot = svg.querySelector('.dot');
    function show(clientX) {
      const r = svg.getBoundingClientRect(), sx = (clientX - r.left) * W / r.width;
      const i = Math.max(0, Math.min(labels.length - 1, Math.round((sx - P.l) / ((W - P.l - P.r) / Math.max(1, labels.length - 1)))));
      cross.setAttribute('x1', x(i)); cross.setAttribute('x2', x(i)); cross.setAttribute('visibility', 'visible');
      dot.setAttribute('cx', x(i)); dot.setAttribute('cy', y(values[i])); dot.setAttribute('visibility', 'visible');
      tip.innerHTML = '<b>' + (opts.tipFormat || fmt.num)(values[i]) + '</b>' + (opts.granularity === 'week' ? 'Week of ' : '') + fmt.date(labels[i]);
      tip.style.left = (x(i) / W * r.width) + 'px'; tip.style.top = (y(values[i]) / H * r.height) + 'px'; tip.classList.add('on');
    }
    const hit = svg.querySelector('[data-hit]');
    hit.addEventListener('pointermove', e => show(e.clientX));
    hit.addEventListener('pointerleave', () => { tip.classList.remove('on'); cross.setAttribute('visibility', 'hidden'); dot.setAttribute('visibility', 'hidden'); });
  }
  function niceMax(v) { const p = Math.pow(10, Math.floor(Math.log10(v))); const n = v / p; return (n <= 1 ? 1 : n <= 2 ? 2 : n <= 2.5 ? 2.5 : n <= 5 ? 5 : 10) * p; }

  function hbars(host, rows, format) {
    const max = Math.max(1, ...rows.map(r => r.value));
    host.innerHTML = rows.length ? rows.map(r => '<div class="hbar" title="' + esc(r.label) + ': ' + esc((format || fmt.num)(r.value)) + '"><span>' + esc(r.label) + '</span><div class="track"><div class="fill" style="width:' + (r.value / max * 100).toFixed(1) + '%"></div></div><span class="v">' + (format || fmt.compact)(r.value) + '</span></div>').join('')
      : '<div class="empty">No data in this period yet.</div>';
  }

  window.Frog = { api, session, requireRole, fmt, esc, topbar, footer, reveal, lineChart, hbars, toggleTheme, API };
})();
