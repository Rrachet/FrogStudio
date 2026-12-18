/* Renders a client performance dashboard. Used by the client dashboard and by analysts in the console. */
(function () {
  'use strict';
  const { fmt, esc } = Frog;
  const VERDICT = { WORKING: ['ok', '▲ Working'], TESTING: ['info', '● Testing'], NEEDS_WORK: ['warn', '◆ Needs work'], NOT_WORKING: ['bad', '▼ Not working'] };
  const KIND = { INSIGHT: ['info', 'Insight'], RECOMMENDATION: ['ok', 'Recommendation'], REPORT: ['', 'Report'], ALERT: ['bad', 'Alert'] };
  const METRICS = [['reach', 'Reach'], ['views', 'Video views'], ['engagements', 'Engagements'], ['leads', 'Leads']];

  function verdictPill(v) { const [c, t] = VERDICT[v] || ['', v]; return '<span class="pill ' + c + '">' + t + '</span>'; }

  function kpiValue(k) { return k.unit === 'percent' ? fmt.pct(k.value) : k.unit === 'currency' ? fmt.money(k.value) : fmt.num(k.value); }

  function delta(k) {
    if (k.change == null) return '<span class="delta flat">No previous data</span>';
    const good = k.lowerIsBetter ? k.change < 0 : k.change > 0;
    const cls = k.change === 0 ? 'flat' : good ? 'up' : 'down';
    return '<span class="delta ' + cls + '">' + (k.change > 0 ? '↑ ' : k.change < 0 ? '↓ ' : '') + Math.abs(k.change) + '% <span class="muted" style="font-weight:400">vs previous period</span></span>';
  }

  function render(host, d, opts = {}) {
    const noData = !d.content.length;
    host.innerHTML =
      '<div class="kpis">' + d.kpis.map(k => '<div class="card kpi"><small>' + esc(k.label) + '</small><b>' + kpiValue(k) + '</b>' + delta(k) + '</div>').join('') + '</div>'
      + '<div class="dgrid">'
      + '<div class="card c8"><div class="row"><div><h3>Performance over time</h3><div class="sub">' + (d.series.granularity === 'week' ? 'Weekly' : 'Daily') + ' totals across all tracked content</div></div><span class="spacer"></span>'
      + '<div class="tabs" role="tablist" data-metric-tabs>' + METRICS.map(([k, l], i) => '<button role="tab" aria-selected="' + (i === 0) + '" data-m="' + k + '">' + l + '</button>').join('') + '</div></div>'
      + '<div class="chart" data-trend></div><div class="row" style="margin-top:8px"><span class="spacer"></span><button class="btn ghost sm" data-table-toggle>View as table</button></div><div data-trend-table hidden></div></div>'
      + '<div class="card c4"><h3>Is it working?</h3><div class="sub">Your analyst\'s verdict on each piece of content</div><div class="verdicts">'
      + ['WORKING', 'TESTING', 'NEEDS_WORK', 'NOT_WORKING'].map(v => '<div><b>' + (d.verdicts[v] || 0) + '</b>' + verdictPill(v) + '</div>').join('') + '</div>'
      + '<h3 style="margin-top:22px">Reach by platform</h3><div class="sub">This period</div><div data-platforms></div></div>'
      + '<div class="card c12"><h3>Content performance</h3><div class="sub">Every post, video, ad and campaign we track for you, ranked by engagements this period</div>'
      + (noData ? '<div class="empty">Your analyst hasn\'t logged any content yet. It will appear here as soon as they do.</div>' : '<div class="table-wrap"><table class="t"><thead><tr><th>Content</th><th>Platform</th><th>Verdict</th><th class="num">Reach</th><th class="num">Views</th><th class="num">Engagements</th><th class="num">Eng. rate</th><th class="num">Clicks</th><th class="num">Leads</th>' + (opts.analyst ? '<th></th>' : '') + '</tr></thead><tbody>'
        + d.content.map(c => '<tr><td class="ctitle">' + (c.url ? '<a href="' + esc(c.url) + '" target="_blank" rel="noopener noreferrer">' + esc(c.title) + ' ↗</a>' : esc(c.title)) + '<small>' + esc(fmt.title(c.format)) + ' · ' + (c.publishedOn ? 'published ' + fmt.date(c.publishedOn) : 'not published') + (c.lastCaptured ? ' · updated ' + fmt.date(c.lastCaptured) : '') + '</small></td>'
          + '<td>' + esc(fmt.platform(c.platform)) + '</td><td>' + verdictPill(c.verdict) + '</td>'
          + '<td class="num">' + fmt.num(c.period.reach) + '</td><td class="num">' + fmt.num(c.period.views) + '</td><td class="num">' + fmt.num(c.period.engagements) + '</td><td class="num">' + fmt.pct(c.period.engagementRate) + '</td><td class="num">' + fmt.num(c.period.clicks) + '</td><td class="num">' + fmt.num(c.period.leads) + '</td>'
          + (opts.analyst ? '<td><button class="btn ghost sm" data-edit="' + c.id + '">Manage</button></td>' : '') + '</tr>').join('') + '</tbody></table></div>')
      + '</div>'
      + '<div class="card c8"><h3>Marketing ideas &amp; experiments</h3><div class="sub">What we\'re testing and what we\'ve learned</div>'
      + (d.ideas.length ? '<div class="ideas">' + d.ideas.map(i => '<div class="idea"><div class="row">' + verdictPill(i.verdict) + '<span class="spacer"></span><span class="mono muted">' + esc(fmt.platform(i.platform)) + '</span></div><h4>' + esc(i.title) + '</h4>' + (i.hypothesis ? '<p>' + esc(i.hypothesis) + '</p>' : '')
          + '<div class="nums"><span><b>' + fmt.compact(i.lifetime.reach) + '</b>reach</span><span><b>' + fmt.pct(i.lifetime.engagementRate) + '</b>eng. rate</span><span><b>' + fmt.num(i.lifetime.leads) + '</b>leads</span></div></div>').join('') + '</div>'
        : '<div class="empty">No experiments logged yet.</div>') + '</div>'
      + '<div class="card c4"><h3>From your analyst</h3><div class="sub">Insights, recommendations and reports</div>'
      + (d.analyst ? '<div class="analyst"><div class="avatar" aria-hidden="true">' + esc(initials(d.analyst.name)) + '</div><div><b>' + esc(d.analyst.name) + '</b><div class="muted" style="font-size:12px">Your dedicated analyst</div><a href="mailto:' + esc(d.analyst.email) + '" style="font-size:12px">' + esc(d.analyst.email) + '</a></div></div>' : '<div class="analyst"><div class="avatar">FS</div><div><b>Analyst being assigned</b><div class="muted" style="font-size:12px">We\'ll introduce them shortly.</div></div></div>')
      + '<div class="notes">' + (d.notes.length ? d.notes.map(n => { const [c, t] = KIND[n.kind] || ['', n.kind]; return '<div class="note"><div class="meta"><span class="pill ' + c + '">' + t + '</span><span>' + esc(n.author) + ' · ' + fmt.date(n.createdAt) + '</span>' + (opts.analyst ? '<span class="spacer"></span><button class="btn ghost sm" data-del-note="' + n.id + '" aria-label="Delete note">✕</button>' : '') + '</div><h4>' + esc(n.title) + '</h4><p>' + esc(n.body) + '</p></div>'; }).join('') : '<div class="empty">No notes yet.</div>') + '</div></div>'
      + '</div>';

    let metric = 'reach';
    const trend = host.querySelector('[data-trend]'), tableBox = host.querySelector('[data-trend-table]');
    const draw = () => {
      const label = METRICS.find(m => m[0] === metric)[1];
      Frog.lineChart(trend, d.series.labels, d.series[metric], { label: label + ' over time', granularity: d.series.granularity });
      tableBox.innerHTML = '<div class="table-wrap" style="max-height:280px;margin-top:10px"><table class="t"><thead><tr><th>' + (d.series.granularity === 'week' ? 'Week of' : 'Date') + '</th>' + METRICS.map(m => '<th class="num">' + m[1] + '</th>').join('') + '</tr></thead><tbody>'
        + d.series.labels.map((l, i) => '<tr><td>' + fmt.date(l) + '</td>' + METRICS.map(m => '<td class="num">' + fmt.num(d.series[m[0]][i]) + '</td>').join('') + '</tr>').join('') + '</tbody></table></div>';
    };
    host.querySelectorAll('[data-metric-tabs] button').forEach(b => b.addEventListener('click', () => {
      metric = b.dataset.m;
      host.querySelectorAll('[data-metric-tabs] button').forEach(x => x.setAttribute('aria-selected', x === b));
      draw();
    }));
    host.querySelector('[data-table-toggle]').addEventListener('click', e => { tableBox.hidden = !tableBox.hidden; e.target.textContent = tableBox.hidden ? 'View as table' : 'Hide table'; });
    draw();
    Frog.hbars(host.querySelector('[data-platforms]'), d.platforms.map(p => ({ label: fmt.platform(p.platform), value: p.reach })).sort((a, b) => b.value - a.value));
  }

  function initials(n) { return String(n || '?').split(/\s+/).map(p => p[0]).slice(0, 2).join('').toUpperCase(); }

  window.FrogDash = { render, verdictPill };
})();
