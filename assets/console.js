(function () {
  'use strict';
  const me = Frog.requireRole('ANALYST', 'ADMIN');
  if (!me) return;
  const { api, esc, fmt } = Frog;
  Frog.topbar('Console');
  Frog.footer();
  const isAdmin = me.role === 'ADMIN';
  document.getElementById('roleLabel').textContent = (isAdmin ? 'Admin' : 'Analyst') + ' console · ' + me.name;
  const $ = s => document.querySelector(s);
  const errBox = $('#err');
  const showErr = m => { errBox.textContent = m; errBox.hidden = false; setTimeout(() => errBox.hidden = true, 6000); };

  const ENUMS = {
    platform: ['INSTAGRAM', 'YOUTUBE', 'LINKEDIN', 'FACEBOOK', 'X', 'WEBSITE', 'GOOGLE_ADS', 'OTHER'],
    format: ['POST', 'REEL', 'VIDEO', 'STORY', 'CAROUSEL', 'ARTICLE', 'AD', 'CAMPAIGN', 'IDEA'],
    status: ['LIVE', 'PLANNED', 'IDEA', 'COMPLETED', 'PAUSED'],
    verdict: ['TESTING', 'WORKING', 'NEEDS_WORK', 'NOT_WORKING']
  };
  const cf = $('#contentForm');
  Object.entries(ENUMS).forEach(([k, list]) => list.forEach(v => cf.elements[k].add(new Option(k === 'platform' ? fmt.platform(v) : fmt.title(v), v))));

  // dialogs: close buttons
  document.querySelectorAll('dialog [data-close]').forEach(b => b.addEventListener('click', () => b.closest('dialog').close()));
  const open = d => d.showModal ? d.showModal() : d.setAttribute('open', '');
  const msg = (el, text, ok) => { el.className = 'alert' + (ok ? ' ok' : ''); el.textContent = text; el.hidden = !text; };

  // ---------------------------------------------------------------- tabs
  document.querySelectorAll('[data-admin]').forEach(b => b.hidden = !isAdmin);
  document.querySelectorAll('#tabs button').forEach(b => b.addEventListener('click', () => {
    document.querySelectorAll('#tabs button').forEach(x => x.setAttribute('aria-selected', x === b));
    document.querySelectorAll('[data-panel]').forEach(p => p.hidden = p.dataset.panel !== b.dataset.tab);
    ({ overview: loadOverview, leads: loadLeads, reports: loadReports, team: loadTeam })[b.dataset.tab]?.();
  }));

  // ---------------------------------------------------------------- clients
  let clients = [], selected = null, days = 30, dash = null, editing = null;

  async function loadClients() {
    try { clients = await api('/api/analyst/clients'); } catch (e) { return showErr(e.message); }
    const list = $('#clientList');
    list.innerHTML = clients.length ? clients.map(c => '<button data-id="' + c.id + '" aria-current="' + (selected && selected.id === c.id) + '"><b>' + esc(c.company || c.name) + '</b><small>' + esc(c.industry || '') + (isAdmin && c.analyst ? ' · ' + esc(c.analyst.name) : isAdmin ? ' · unassigned' : '') + '</small></button>').join('')
      : '<div class="empty">' + (isAdmin ? 'No clients yet. Create one under Team &amp; accounts.' : 'No clients are assigned to you yet.') + '</div>';
    list.querySelectorAll('button').forEach(b => b.addEventListener('click', () => selectClient(Number(b.dataset.id))));
    if (!selected && clients[0]) selectClient(clients[0].id);
  }

  async function selectClient(id) {
    selected = clients.find(c => c.id === id);
    document.querySelectorAll('#clientList button').forEach(b => b.setAttribute('aria-current', Number(b.dataset.id) === id));
    $('#clientName').textContent = selected.company || selected.name;
    $('#clientMeta').textContent = selected.name + ' · ' + selected.email + (selected.industry ? ' · ' + selected.industry : '');
    $('#clientActions').hidden = false;
    await loadDash();
  }

  async function loadDash() {
    if (!selected) return;
    try { dash = await api('/api/analyst/clients/' + selected.id + '/dashboard?days=' + days); }
    catch (e) { return showErr(e.message); }
    const host = $('#clientDash');
    FrogDash.render(host, dash, { analyst: true });
    host.querySelectorAll('[data-edit]').forEach(b => b.addEventListener('click', () => openMetrics(Number(b.dataset.edit))));
    host.querySelectorAll('[data-del-note]').forEach(b => b.addEventListener('click', async () => {
      if (!confirm('Delete this note? The client will no longer see it.')) return;
      try { await api('/api/analyst/notes/' + b.dataset.delNote, { method: 'DELETE' }); loadDash(); } catch (e) { showErr(e.message); }
    }));
  }

  document.querySelectorAll('#range button').forEach(b => b.addEventListener('click', () => {
    document.querySelectorAll('#range button').forEach(x => x.setAttribute('aria-selected', x === b));
    days = Number(b.dataset.days); loadDash();
  }));

  // content create / edit
  function openContent(item) {
    editing = item || null;
    cf.reset();
    msg($('#contentMsg'), '');
    $('#contentDlgTitle').textContent = item ? 'Edit content' : 'Log content or idea';
    $('#deleteContent').hidden = !item;
    if (item) {
      ['title', 'platform', 'format', 'status', 'url', 'publishedOn', 'hypothesis', 'verdict'].forEach(k => cf.elements[k].value = item[k] || '');
    } else cf.elements.publishedOn.value = new Date().toISOString().slice(0, 10);
    open($('#contentDlg'));
  }
  $('#addContent').addEventListener('click', () => openContent(null));
  cf.addEventListener('submit', async e => {
    e.preventDefault();
    const body = Object.fromEntries(new FormData(cf).entries());
    Object.keys(body).forEach(k => { if (body[k] === '') body[k] = null; });
    try {
      if (editing) await api('/api/analyst/content/' + editing.id, { method: 'PUT', body });
      else await api('/api/analyst/clients/' + selected.id + '/content', { body });
      $('#contentDlg').close(); loadDash();
    } catch (ex) { msg($('#contentMsg'), ex.message); }
  });
  $('#deleteContent').addEventListener('click', async () => {
    if (!editing || !confirm('Delete "' + editing.title + '" and all its numbers? This cannot be undone.')) return;
    try { await api('/api/analyst/content/' + editing.id, { method: 'DELETE' }); $('#contentDlg').close(); loadDash(); } catch (ex) { msg($('#contentMsg'), ex.message); }
  });

  // metrics
  const mf = $('#metricsForm');
  let metricsItem = null;
  async function openMetrics(id) {
    metricsItem = dash.content.find(c => c.id === id);
    $('#metricsTitle').textContent = metricsItem.title;
    mf.reset(); msg($('#metricsMsg'), '');
    mf.elements.capturedOn.value = new Date().toISOString().slice(0, 10);
    await loadHistory();
    open($('#metricsDlg'));
  }
  async function loadHistory() {
    const rows = await api('/api/analyst/content/' + metricsItem.id + '/metrics');
    const last = rows[rows.length - 1];
    if (last) ['impressions', 'reach', 'views', 'likes', 'comments', 'shares', 'saves', 'clicks', 'leads', 'spend'].forEach(k => mf.elements[k].placeholder = 'last: ' + last[k]);
    $('#historyRows').innerHTML = rows.length ? rows.slice().reverse().map(r => '<tr><td>' + fmt.date(r.capturedOn) + '</td><td class="num">' + fmt.num(r.impressions) + '</td><td class="num">' + fmt.num(r.reach) + '</td><td class="num">' + fmt.num(r.views) + '</td><td class="num">' + fmt.num(r.likes + r.comments + r.shares + r.saves) + '</td><td class="num">' + fmt.num(r.clicks) + '</td><td class="num">' + fmt.num(r.leads) + '</td><td class="num">' + fmt.money(r.spend) + '</td><td><button type="button" class="btn ghost sm" data-del-snap="' + r.id + '" aria-label="Delete entry">✕</button></td></tr>').join('')
      : '<tr><td colspan="9" class="muted">No numbers recorded yet.</td></tr>';
    $('#historyRows').querySelectorAll('[data-del-snap]').forEach(b => b.addEventListener('click', async () => {
      if (!confirm('Delete this entry?')) return;
      await api('/api/analyst/metrics/' + b.dataset.delSnap, { method: 'DELETE' }); loadHistory(); loadDash();
    }));
  }
  mf.addEventListener('submit', async e => {
    e.preventDefault();
    const body = {};
    new FormData(mf).forEach((v, k) => { if (v !== '') body[k] = k === 'capturedOn' ? v : Number(v); });
    try { await api('/api/analyst/content/' + metricsItem.id + '/metrics', { body }); msg($('#metricsMsg'), 'Saved ✓', true); await loadHistory(); loadDash(); }
    catch (ex) { msg($('#metricsMsg'), ex.message); }
  });
  $('#editContentBtn').addEventListener('click', () => { $('#metricsDlg').close(); openContent(metricsItem); });

  // notes
  const nf = $('#noteForm');
  $('#addNote').addEventListener('click', () => { nf.reset(); msg($('#noteMsg'), ''); open($('#noteDlg')); });
  nf.addEventListener('submit', async e => {
    e.preventDefault();
    try { await api('/api/analyst/clients/' + selected.id + '/notes', { body: Object.fromEntries(new FormData(nf).entries()) }); $('#noteDlg').close(); loadDash(); }
    catch (ex) { msg($('#noteMsg'), ex.message); }
  });

  // ---------------------------------------------------------------- admin
  async function loadOverview() {
    try {
      const o = await api('/api/admin/overview');
      const tile = (l, v) => '<div class="card kpi"><small>' + l + '</small><b>' + fmt.num(v) + '</b></div>';
      $('#stats').innerHTML = tile('Clients', o.clients) + tile('Analysts', o.analysts) + tile('New leads', o.newLeads) + tile('Leads this week', o.leadsThisWeek) + tile('DNA reports this week', o.reportsThisWeek) + tile('Proposal requests', o.unlockRequests);
    } catch (e) { showErr(e.message); }
  }

  const LEAD_STATUS = ['NEW', 'CONTACTED', 'PROPOSAL_SENT', 'WON', 'LOST'];
  const SOURCE = { CONTACT_FORM: ['', 'Contact form'], BRAND_DNA: ['info', 'DNA report'], BRAND_DNA_UNLOCK: ['ok', 'Proposal request'] };
  async function loadLeads() {
    try {
      const rows = await api('/api/admin/leads');
      $('#leadRows').innerHTML = rows.length ? rows.map(l => '<tr><td>' + fmt.date(l.createdAt) + '</td><td><span class="pill ' + (SOURCE[l.source] || [''])[0] + '">' + (SOURCE[l.source] || ['', l.source])[1] + '</span></td><td><b>' + esc(l.name) + '</b></td><td>' + esc(l.company || '—')
        + (l.reportId ? '<br><a href="/brand-dna.html?r=' + esc(l.reportId) + '" target="_blank" style="font-size:12px">View report ↗</a>' : '') + '</td><td><a href="mailto:' + esc(l.email) + '">' + esc(l.email) + '</a><br><span class="muted">' + esc(l.phone || '') + '</span></td>'
        + '<td style="max-width:320px">' + esc(l.message || '') + (l.details ? '<br><span class="muted" style="font-size:12px">' + esc(Object.entries(l.details).filter(([, v]) => v && (!Array.isArray(v) || v.length)).map(([k, v]) => fmt.title(k) + ': ' + (Array.isArray(v) ? v.join(', ') : v)).join(' · ')) + '</span>' : '') + '</td>'
        + '<td><select class="input" style="padding:6px 8px;font-size:12px" data-lead="' + l.id + '">' + LEAD_STATUS.map(s => '<option value="' + s + '"' + (s === l.status ? ' selected' : '') + '>' + fmt.title(s) + '</option>').join('') + '</select></td></tr>').join('')
        : '<tr><td colspan="7" class="muted">No leads yet.</td></tr>';
      $('#leadRows').querySelectorAll('[data-lead]').forEach(s => s.addEventListener('change', async () => {
        try { await api('/api/admin/leads/' + s.dataset.lead, { method: 'PATCH', body: { status: s.value } }); } catch (e) { showErr(e.message); }
      }));
    } catch (e) { showErr(e.message); }
  }

  const RSTATUS = { FREE: ['', 'Free'], UNLOCK_REQUESTED: ['warn', 'Requested'], UNLOCKED: ['ok', 'Unlocked'] };
  async function loadReports() {
    try {
      const rows = await api('/api/admin/brand-dna');
      $('#reportRows').innerHTML = rows.length ? rows.map(r => '<tr><td>' + fmt.date(r.createdAt) + '</td><td><b>' + esc(r.company) + '</b></td><td>' + esc(r.contact) + '<br><span class="muted">' + esc(r.email) + '</span></td><td>' + esc(r.industry) + '</td><td class="num"><b>' + r.score + '</b></td><td>' + esc(r.archetype) + '</td><td><span class="pill ' + RSTATUS[r.status][0] + '">' + RSTATUS[r.status][1] + '</span></td><td><button class="btn ghost sm" data-report="' + esc(r.id) + '">Open</button></td></tr>').join('')
        : '<tr><td colspan="8" class="muted">No reports yet.</td></tr>';
      $('#reportRows').querySelectorAll('[data-report]').forEach(b => b.addEventListener('click', () => openReport(b.dataset.report)));
    } catch (e) { showErr(e.message); }
  }

  async function openReport(id) {
    let r;
    try { r = await api('/api/admin/brand-dna/' + encodeURIComponent(id)); } catch (e) { return showErr(e.message); }
    const s = r.studio, list = a => '<ul class="bullets" style="margin:6px 0 0;font-size:13px">' + (a || []).map(x => '<li>' + esc(x) + '</li>').join('') + '</ul>';
    const box = $('#reportBody');
    box.innerHTML = '<div class="row"><div><span class="eyebrow">Studio draft · ' + esc(r.report.archetype.primary.name) + ' · score ' + r.report.overall.score + '</span><h3 style="margin-top:8px">' + esc(r.company) + '</h3><div class="muted" style="font-size:13px">' + esc(r.contact.name) + ' · ' + esc(r.contact.email) + (r.contact.phone ? ' · ' + esc(r.contact.phone) : '') + '</div></div><span class="spacer"></span>'
      + (r.logoUrl ? '<img src="' + esc(Frog.API + r.logoUrl) + '" alt="" style="max-height:56px;max-width:160px;object-fit:contain">' : '') + '</div>'
      + '<div class="grid2"><div class="card"><h3>Architecture: ' + esc(s.architecture.model) + '</h3><p style="font-size:13px">' + esc(s.architecture.rationale) + '</p></div><div class="card"><h3>Positioning draft</h3><p style="font-size:13px">' + esc(s.positioningDraft) + '</p></div></div>'
      + '<div class="grid3"><div class="card"><h3>Messaging pillars</h3>' + list(s.messagingPillars) + '</div><div class="card"><h3>Content pillars</h3>' + list(s.contentPillars) + '</div><div class="card"><h3>Recommended services</h3>' + list(s.recommendedServices) + '</div></div>'
      + '<div class="grid2"><div class="card"><h3>Weakest strands</h3>' + list(s.weakestStrands) + '<h3 style="margin-top:12px">Competitors named</h3><p style="font-size:13px">' + esc(s.competitorsNamed) + '</p></div><div class="card"><h3>What they told us</h3><pre class="json">' + esc(JSON.stringify(r.inputs, null, 2)) + '</pre></div></div>'
      + '<div class="row"><a class="btn ghost sm" href="/brand-dna.html?r=' + esc(r.id) + '" target="_blank">Open public report ↗</a><span class="spacer"></span><label class="row" style="font-size:13px">Status <select class="input" id="repStatus" style="width:auto">' + Object.keys(RSTATUS).map(k => '<option value="' + k + '"' + (k === r.status ? ' selected' : '') + '>' + RSTATUS[k][1] + '</option>').join('') + '</select></label><button class="btn" value="close">Done</button></div>'
      + '<p class="muted" style="font-size:12px">Setting the status to <b>Unlocked</b> shows this strategy draft to the visitor at their report link. Review and refine it with them first.</p>';
    box.querySelector('#repStatus').addEventListener('change', async e => {
      try { await api('/api/admin/brand-dna/' + encodeURIComponent(r.id), { method: 'PATCH', body: { status: e.target.value } }); loadReports(); } catch (ex) { showErr(ex.message); }
    });
    open($('#reportDlg'));
  }

  let users = [];
  async function loadTeam() {
    try { users = await api('/api/admin/users'); } catch (e) { return showErr(e.message); }
    const analysts = users.filter(u => u.role !== 'CLIENT' && u.active);
    const opts = sel => '<option value="">Unassigned</option>' + analysts.map(a => '<option value="' + a.id + '"' + (sel === a.id ? ' selected' : '') + '>' + esc(a.name) + '</option>').join('');
    $('#userForm').elements.analystId.innerHTML = opts(null);
    $('#userRows').innerHTML = users.map(u => '<tr><td><b>' + esc(u.name) + '</b><br><span class="muted">' + esc(u.email) + '</span></td><td><span class="pill' + (u.role === 'ADMIN' ? ' warn' : u.role === 'ANALYST' ? ' info' : '') + '">' + fmt.title(u.role) + '</span></td><td>' + esc(u.company || '—') + '</td>'
      + '<td>' + (u.role === 'CLIENT' ? '<select class="input" style="padding:6px 8px;font-size:12px" data-assign="' + u.id + '">' + opts(u.analyst && u.analyst.id) + '</select>' : '—') + '</td>'
      + '<td>' + (u.lastLoginAt ? fmt.date(u.lastLoginAt) : '<span class="muted">Never</span>') + '</td>'
      + '<td>' + (u.active ? '<span class="pill ok">Active</span>' : '<span class="pill bad">Disabled</span>') + '</td>'
      + '<td class="row" style="flex-wrap:nowrap"><button class="btn ghost sm" data-toggle="' + u.id + '">' + (u.active ? 'Disable' : 'Enable') + '</button><button class="btn ghost sm" data-reset="' + u.id + '">Reset password</button></td></tr>').join('');
    $('#userRows').querySelectorAll('[data-assign]').forEach(s => s.addEventListener('change', async () => {
      const body = s.value ? { analystId: Number(s.value) } : { clearAnalyst: true };
      try { await api('/api/admin/users/' + s.dataset.assign, { method: 'PATCH', body }); loadClients(); } catch (e) { showErr(e.message); }
    }));
    $('#userRows').querySelectorAll('[data-toggle]').forEach(b => b.addEventListener('click', async () => {
      const u = users.find(x => x.id === Number(b.dataset.toggle));
      try { await api('/api/admin/users/' + u.id, { method: 'PATCH', body: { active: !u.active } }); loadTeam(); } catch (e) { showErr(e.message); }
    }));
    $('#userRows').querySelectorAll('[data-reset]').forEach(b => b.addEventListener('click', async () => {
      const pw = prompt('New password for this account (at least 10 characters):');
      if (!pw) return;
      try { await api('/api/admin/users/' + b.dataset.reset, { method: 'PATCH', body: { password: pw } }); alert('Password updated. Share it with them securely.'); } catch (e) { showErr(e.message); }
    }));
  }

  const uf = $('#userForm');
  const syncRole = () => { uf.querySelector('[data-client-only]').style.display = uf.elements.role.value === 'CLIENT' ? 'grid' : 'none'; };
  uf.elements.role.addEventListener('change', syncRole); syncRole();
  uf.addEventListener('submit', async e => {
    e.preventDefault();
    const body = Object.fromEntries(new FormData(uf).entries());
    Object.keys(body).forEach(k => { if (body[k] === '') delete body[k]; });
    if (body.analystId) body.analystId = Number(body.analystId);
    try { await api('/api/admin/users', { body }); msg($('#userMsg'), 'Account created ✓', true); uf.reset(); syncRole(); loadTeam(); loadClients(); }
    catch (ex) { msg($('#userMsg'), ex.message); }
  });

  loadClients();
})();
