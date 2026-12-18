(function () {
  'use strict';
  const { api, esc, fmt } = Frog;
  Frog.topbar('Brand DNA');
  Frog.footer();

  const form = document.getElementById('dnaForm');
  const steps = [...form.querySelectorAll('fieldset[data-step]')];
  const err = document.getElementById('formError');
  const nextBtn = document.getElementById('nextBtn'), backBtn = document.getElementById('backBtn'), submitBtn = document.getElementById('submitBtn');
  let step = 1, current = null;

  const fallback = {
    industries: ['Technology & SaaS', 'Healthcare & Wellness', 'Finance & Fintech', 'Education & EdTech', 'Food & Beverage', 'Fashion & Beauty', 'Real Estate & Infrastructure', 'Hospitality & Travel', 'Retail & E-commerce', 'Media & Entertainment', 'Non-profit & Social Impact', 'Professional Services', 'Manufacturing & Industrial', 'Fitness & Sports', 'Automotive & Mobility', 'Other'],
    values: ['Innovation', 'Trust', 'Craftsmanship', 'Community', 'Sustainability', 'Performance', 'Luxury', 'Joy', 'Simplicity', 'Courage', 'Care', 'Expertise', 'Freedom', 'Excellence'],
    goals: ['Launch a new brand', 'Rebrand or refresh', 'Grow awareness', 'Generate more leads', 'Enter a new market', 'Raise funding', 'Build a community'],
    stages: ['Idea stage', 'Startup (under 2 years)', 'Growing', 'Established', 'Enterprise'],
    portfolio: ['One product or service', '2 to 3 offerings', '4 to 10 offerings', 'More than 10 offerings'],
    axes: [{ key: 'tradition', left: 'Classic', right: 'Modern' }, { key: 'tone', left: 'Playful', right: 'Serious' }, { key: 'reach', left: 'Accessible', right: 'Exclusive' }, { key: 'energy', left: 'Calm', right: 'Bold' }, { key: 'stance', left: 'Friendly', right: 'Authoritative' }, { key: 'appeal', left: 'Rational', right: 'Emotional' }]
  };

  function fillOptions(o) {
    const opt = (sel, list) => { const s = form.elements[sel]; list.forEach(v => s.add(new Option(v, v))); };
    opt('industry', o.industries); opt('stage', o.stages); opt('goal', o.goals); opt('portfolio', o.portfolio);
    document.getElementById('valueChips').innerHTML = o.values.map(v => '<label><input type="checkbox" name="values" value="' + esc(v) + '"><span>' + esc(v) + '</span></label>').join('');
    document.getElementById('sliders').innerHTML = o.axes.map(a => '<div class="slider"><span>' + esc(a.left) + '</span><input type="range" min="0" max="100" value="50" name="' + a.key + '" aria-label="' + esc(a.left) + ' to ' + esc(a.right) + '"><span>' + esc(a.right) + '</span></div>').join('');
    document.getElementById('valueChips').addEventListener('change', () => {
      const boxes = [...form.querySelectorAll('input[name=values]')], n = boxes.filter(b => b.checked).length;
      boxes.forEach(b => b.disabled = !b.checked && n >= 3);
    });
  }

  function show(n) {
    step = n;
    steps.forEach(f => f.hidden = Number(f.dataset.step) !== n);
    document.querySelectorAll('[data-step-ind]').forEach(li => li.classList.toggle('on', Number(li.dataset.stepInd) <= n));
    backBtn.hidden = n === 1; nextBtn.hidden = n === 3; submitBtn.hidden = n !== 3;
    document.getElementById('stepLabel').textContent = 'Step ' + n + ' of 3';
    err.hidden = true;
  }

  function validStep(n) {
    const fs = steps[n - 1];
    for (const el of fs.querySelectorAll('[required]')) {
      if (el.type === 'checkbox' ? !el.checked : !el.value.trim()) { fail(el.type === 'checkbox' ? 'Please accept the Terms and Privacy Policy.' : 'Please fill in "' + el.closest('.field').querySelector('span').textContent.replace(' *', '') + '".'); el.focus(); return false; }
      if (el.type === 'email' && !/^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(el.value.trim())) { fail('Please enter a valid email address.'); el.focus(); return false; }
    }
    return true;
  }
  function fail(m) { err.textContent = m; err.hidden = false; }

  nextBtn.addEventListener('click', () => { if (validStep(step)) { show(step + 1); form.scrollIntoView({ behavior: 'smooth', block: 'start' }); } });
  backBtn.addEventListener('click', () => show(step - 1));

  // logo drop
  const drop = document.getElementById('drop'), input = document.getElementById('logoInput'), preview = document.getElementById('logoPreview'), dropText = document.getElementById('dropText');
  function previewFile(f) {
    if (!f) return;
    if (f.size > 4 * 1024 * 1024) { fail('That file is over 4 MB. Please use a smaller logo.'); input.value = ''; return; }
    preview.src = URL.createObjectURL(f); preview.hidden = false;
    dropText.innerHTML = '<b>' + esc(f.name) + '</b><br><span class="muted">Click to change</span>';
  }
  input.addEventListener('change', () => previewFile(input.files[0]));
  ['dragenter', 'dragover'].forEach(e => drop.addEventListener(e, ev => { ev.preventDefault(); drop.classList.add('over'); }));
  ['dragleave', 'drop'].forEach(e => drop.addEventListener(e, ev => { ev.preventDefault(); drop.classList.remove('over'); }));
  drop.addEventListener('drop', ev => { const f = ev.dataTransfer.files[0]; if (f) { const dt = new DataTransfer(); dt.items.add(f); input.files = dt.files; previewFile(f); } });

  form.addEventListener('submit', async e => {
    e.preventDefault();
    if (!validStep(3)) return;
    submitBtn.disabled = true;
    const fd = new FormData(form);
    if (!input.files[0]) fd.delete('logo');
    document.getElementById('start').hidden = true;
    const loading = document.getElementById('loading'); loading.hidden = false;
    loading.scrollIntoView({ behavior: 'smooth' });
    const msgs = ['Reading your logo…', 'Extracting your palette…', 'Mapping your archetype…', 'Scoring your DNA strands…'];
    let i = 0; const tick = setInterval(() => { document.getElementById('loadingText').textContent = msgs[++i % msgs.length]; }, 650);
    try {
      const [data] = await Promise.all([api('/api/brand-dna', { body: fd, auth: false }), new Promise(r => setTimeout(r, 1800))]);
      history.replaceState(null, '', '?r=' + data.id);
      render(data);
    } catch (ex) {
      document.getElementById('start').hidden = false;
      fail(ex.message);
    } finally {
      clearInterval(tick); loading.hidden = true; submitBtn.disabled = false;
    }
  });

  // ---------------------------------------------------------------- report
  function render(d) {
    current = d;
    const r = d.report, sec = document.getElementById('report');
    document.getElementById('intro').hidden = true;
    document.getElementById('start').hidden = true;
    const p = r.archetype.primary, s = r.archetype.secondary, o = r.overall;
    const C = 2 * Math.PI * 82;
    const card = (cls, html) => '<div class="card reveal ' + cls + '">' + html + '</div>';

    let logoHtml;
    if (r.logo && r.logo.provided) {
      const L = r.logo;
      logoHtml = card('span-5', '<span class="eyebrow">Logo &amp; colour</span><h3 style="margin-top:10px">What your logo is saying</h3>'
        + (d.logoUrl ? '<div class="logo-box"><img src="' + esc(Frog.API + d.logoUrl) + '" alt="Your logo"></div>' : '')
        + '<div class="swatches" role="list">' + L.palette.map(c => '<div role="listitem" style="flex:' + Math.max(c.share, 8) + ';background:' + esc(c.hex) + ';color:' + (lum(c.hex) > .45 ? '#111' : '#fff') + '" title="' + esc(c.hex) + ' · ' + c.share + '%">' + esc(c.hex) + '<br>' + c.share + '%</div>').join('') + '</div>'
        + '<div class="kv"><div><small>Temperature</small><b>' + esc(L.temperature) + '</b></div><div><small>Vibrancy</small><b>' + esc(L.vibrancy) + '</b></div><div><small>Contrast</small><b>' + L.contrast + ':1</b></div><div><small>Form</small><b>' + esc(fmt.title(L.complexity)) + '</b></div></div>'
        + '<ul class="bullets">' + L.palette.filter(c => c.meaning).slice(0, 3).map(c => '<li><b>' + esc(fmt.title(c.family)) + '</b>: ' + esc(c.meaning) + '</li>').join('') + '</ul>'
        + '<ul class="bullets" style="margin-top:14px">' + L.readouts.map(t => '<li>' + esc(t) + '</li>').join('') + '</ul>');
    } else {
      logoHtml = card('span-5', '<span class="eyebrow">Logo &amp; colour</span><h3 style="margin-top:10px">No logo analysed</h3><p class="muted" style="font-size:14px">Add your logo next time to unlock colour psychology, legibility and visual–verbal coherence.</p>');
    }

    sec.innerHTML = '<div class="wrap">'
      + '<div class="rep-head reveal"><div><span class="eyebrow">Brand DNA report · ' + esc(fmt.date(d.createdAt)) + '</span><h2 class="display" style="margin-top:14px">' + esc(r.company) + '</h2><p class="muted" style="margin-top:10px">' + esc(r.industry) + '</p></div>'
      + '<div class="rep-actions"><button class="btn ghost sm" id="copyLink">Copy link</button><button class="btn ghost sm" onclick="window.print()">Save as PDF</button><button class="btn orange sm" data-unlock>Get the full proposal</button></div></div>'

      + '<div class="card reveal score-card"><div class="dial"><svg viewBox="0 0 190 190"><circle class="track" cx="95" cy="95" r="82"/><circle class="val" cx="95" cy="95" r="82" stroke-dasharray="' + C + '" stroke-dashoffset="' + C + '" data-to="' + (C * (1 - o.score / 100)) + '"/></svg><div class="n"><div><b>' + o.score + '</b><small>DNA score</small></div></div></div>'
      + '<div><span class="eyebrow">Overall</span><div class="tier" style="margin:8px 0">' + esc(o.tier) + '</div><p style="font-size:16px;max-width:640px">' + esc(o.summary) + '</p><p class="muted" style="font-size:12px;margin-top:10px">' + esc(o.note) + '</p></div></div>'

      + '<div class="rep-grid">'
      + card('span-7', '<span class="eyebrow">Brand archetype</span><div class="arch-name" style="margin-top:14px">' + esc(p.name) + '</div><div class="arch-motto">“' + esc(p.motto) + '”</div><p style="font-size:15px">' + esc(r.archetype.summary) + '</p>'
          + '<div class="blend" role="img" aria-label="' + p.share + '% ' + esc(p.name) + ', ' + s.share + '% ' + esc(s.name) + '"><i style="flex:' + p.share + '"></i><i style="flex:' + s.share + '"></i></div>'
          + '<div class="row mono muted"><span>' + p.share + '% ' + esc(p.name) + '</span><span class="spacer"></span><span>' + s.share + '% ' + esc(s.name) + '</span></div>'
          + '<div class="traits">' + p.traits.concat(s.traits.slice(0, 1)).map(t => '<span class="pill">' + esc(t) + '</span>').join('') + '</div>'
          + '<p class="muted" style="font-size:13px;margin-top:14px">Often seen in ' + esc(p.seenIn) + '.</p>')
      + card('span-5', '<span class="eyebrow">DNA strands</span><h3 style="margin-top:10px">Six strands, scored</h3>' + r.strands.map(x => '<div class="strand"><b>' + esc(x.name) + '</b><span class="sc">' + x.score + '</span><div class="meter" role="meter" aria-valuenow="' + x.score + '" aria-valuemin="0" aria-valuemax="100" aria-label="' + esc(x.name) + '"><i data-w="' + x.score + '"></i></div><p>' + esc(x.insight) + '</p></div>').join(''))
      + logoHtml
      + card('span-7', '<span class="eyebrow">Personality map</span><h3 style="margin-top:10px">How your brand behaves</h3><div class="pmap" style="margin-top:16px">' + r.personality.map(a => '<div class="ax"><span>' + esc(a.left) + '</span><div class="rail" title="' + esc(a.reading) + '"><i style="left:' + a.value + '%"></i></div><span>' + esc(a.right) + '</span></div>').join('') + '</div>'
          + '<div style="margin-top:26px"><span class="eyebrow">Brand voice</span><div class="voice-line">' + esc(r.voice.sampleLine) + '</div>'
          + '<div class="traits" style="margin-bottom:14px">' + r.voice.traits.map(t => '<span class="pill">' + esc(t) + '</span>').join('') + '</div>'
          + '<p style="font-size:14px"><b>' + esc(r.voice.register) + '.</b> ' + esc(r.voice.rhythm) + '</p>'
          + '<div class="words" style="margin-top:14px"><div><b>Words that fit</b>' + r.voice.weSay.map(esc).join(' · ') + '</div><div><b>Avoid</b>' + r.voice.weAvoid.map(esc).join(' · ') + '</div></div></div>')
      + card('span-6', '<span class="eyebrow">Alignment check</span><h3 style="margin-top:10px">Is everything pulling the same way?</h3><ul class="checks" style="margin-top:14px">' + r.alignment.map(c => '<li><span class="ic ' + (c.ok ? 'y' : 'n') + '" aria-hidden="true">' + (c.ok ? '✓' : '!') + '</span><div><b>' + esc(c.label) + '</b> <span class="sr">' + (c.ok ? 'passed' : 'needs attention') + '</span><small>' + esc(c.detail) + '</small></div></li>').join('') + '</ul>')
      + card('span-6', '<span class="eyebrow">Quick wins</span><h3 style="margin-top:10px">Do these this month</h3><ul class="bullets" style="margin-top:14px">' + r.quickWins.map(w => '<li>' + esc(w) + '</li>').join('') + '</ul>')
      + '</div>'

      + '<div class="locked-zone reveal"><div class="locked-head"><div><span class="eyebrow">' + (d.full ? 'Unlocked by Frog Studios' : 'Complete Brand DNA proposal') + '</span><h3 style="margin-top:12px">' + (d.full ? 'Your full<br><em class="ink" style="font-style:normal">strategy draft.</em>' : 'The deeper<br><em class="ink" style="font-style:normal">half of your DNA.</em>') + '</h3></div>'
      + (d.full ? '' : '<p class="muted" style="max-width:380px;font-size:14px">These sections need a strategist, research and your input. Contact Frog Studios to get your Brand Architecture and the complete Brand DNA proposal.</p>') + '</div>'
      + (d.full ? fullDraft(d.full) : '<div class="locked-grid">' + r.locked.map(l => '<div class="lock"><span class="badge" aria-hidden="true">🔒</span><h4>' + esc(l.title) + '</h4><p>' + esc(l.teaser) + '</p><div class="fake" aria-hidden="true"><i style="width:92%"></i><i style="width:78%"></i><i style="width:85%"></i><i style="width:60%"></i></div></div>').join('') + '</div>'
        + '<div class="unlock-band"><div><b>Ready for the full picture?</b><p>' + (d.status === 'UNLOCK_REQUESTED' ? 'Your request is in. A strategist will be in touch within one working day.' : 'Brand architecture, positioning, competitor map, identity system and a 90-day roadmap.') + '</p></div><span class="spacer"></span><button class="btn orange" data-unlock' + (d.status === 'UNLOCK_REQUESTED' ? ' disabled' : '') + '>' + (d.status === 'UNLOCK_REQUESTED' ? 'Request received ✓' : 'Contact Frog Studios →') + '</button></div>')
      + '</div></div>';

    sec.hidden = false;
    window.scrollTo({ top: 0, behavior: 'smooth' });
    Frog.reveal();
    requestAnimationFrame(() => setTimeout(() => {
      const v = sec.querySelector('.dial .val'); if (v) v.style.strokeDashoffset = v.dataset.to;
      sec.querySelectorAll('.meter i').forEach(i => i.style.width = i.dataset.w + '%');
    }, 200));
    sec.querySelectorAll('[data-unlock]').forEach(b => b.addEventListener('click', openUnlock));
    sec.querySelector('#copyLink').addEventListener('click', e => {
      navigator.clipboard.writeText(location.origin + location.pathname + '?r=' + d.id).then(() => { e.target.textContent = 'Link copied ✓'; });
    });
  }

  function fullDraft(f) {
    const box = (t, h) => '<div class="card"><h3>' + esc(t) + '</h3>' + h + '</div>';
    const list = a => '<ul class="bullets" style="margin-top:10px">' + (a || []).map(x => '<li>' + esc(x) + '</li>').join('') + '</ul>';
    return '<div class="full-draft">'
      + box('Brand architecture: ' + (f.architecture && f.architecture.model), '<p style="font-size:14px">' + esc(f.architecture && f.architecture.rationale) + '</p>')
      + box('Positioning draft', '<p class="voice-line" style="font-size:18px">' + esc(f.positioningDraft) + '</p>')
      + '<div class="grid2">' + box('Messaging pillars', list(f.messagingPillars)) + box('Content pillars', list(f.contentPillars)) + '</div>'
      + '<div class="grid2">' + box('Channel mix', list(f.channels)) + box('Recommended services', list(f.recommendedServices)) + '</div>'
      + box('90-day roadmap', list(f.roadmap)) + '</div>';
  }

  function lum(hex) { const n = parseInt(hex.slice(1), 16); return (0.299 * (n >> 16 & 255) + 0.587 * (n >> 8 & 255) + 0.114 * (n & 255)) / 255; }

  // ---------------------------------------------------------------- unlock
  const dlg = document.getElementById('unlockDialog'), uf = document.getElementById('unlockForm'), umsg = document.getElementById('unlockMsg');
  function openUnlock() {
    if (!current) return;
    umsg.hidden = true;
    if (typeof dlg.showModal === 'function') dlg.showModal(); else dlg.setAttribute('open', '');
  }
  uf.addEventListener('submit', async e => {
    if (e.submitter && e.submitter.value === 'cancel') return;
    e.preventDefault();
    const btn = document.getElementById('unlockSubmit'); btn.disabled = true;
    const body = Object.fromEntries(new FormData(uf).entries());
    try {
      const res = await api('/api/brand-dna/' + current.id + '/unlock', { body, auth: false });
      umsg.className = 'alert ok'; umsg.textContent = res.message; umsg.hidden = false;
      current.status = res.status;
      setTimeout(() => { dlg.close(); render(current); }, 1600);
    } catch (ex) { umsg.className = 'alert'; umsg.textContent = ex.message; umsg.hidden = false; }
    finally { btn.disabled = false; }
  });

  // ---------------------------------------------------------------- init
  (async function init() {
    let o = fallback;
    try { o = await api('/api/brand-dna/options', { auth: false }); } catch { /* use fallback lists */ }
    fillOptions(o);
    show(1);
    const id = new URLSearchParams(location.search).get('r');
    if (id) {
      try { render(await api('/api/brand-dna/' + encodeURIComponent(id), { auth: false })); }
      catch { history.replaceState(null, '', location.pathname); }
    }
    Frog.reveal();
  })();
})();
