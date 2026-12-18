// Frog Studios home page. Plain DOM, no dependencies.
(() => {
  const doc = document.documentElement;
  doc.classList.add('js');
  const reduceMotion = matchMedia('(prefers-reduced-motion: reduce)').matches;

  // ---- theme (same localStorage key as the platform pages) ----
  const themeBtn = document.getElementById('themeToggle');
  const syncThemeLabel = () => {
    const dark = doc.getAttribute('data-theme') === 'dark';
    themeBtn?.setAttribute('aria-label', dark ? 'Switch to light theme' : 'Switch to dark theme');
    document.querySelector('meta[name="theme-color"]')?.setAttribute('content', dark ? '#121211' : '#f5f3ee');
  };
  themeBtn?.addEventListener('click', () => {
    const next = doc.getAttribute('data-theme') === 'dark' ? 'light' : 'dark';
    doc.setAttribute('data-theme', next);
    try { localStorage.setItem('theme', next); } catch (e) { /* private mode */ }
    syncThemeLabel();
  });
  syncThemeLabel();

  // ---- header: hairline once the page scrolls ----
  const header = document.querySelector('.site-header');
  const onScroll = () => header?.classList.toggle('scrolled', scrollY > 8);
  addEventListener('scroll', onScroll, { passive: true });
  onScroll();

  // ---- mobile menu ----
  const menuBtn = document.getElementById('menuBtn');
  const panel = document.getElementById('menuPanel');
  const setMenu = open => {
    if (!menuBtn || !panel) return;
    menuBtn.setAttribute('aria-expanded', String(open));
    menuBtn.setAttribute('aria-label', open ? 'Close menu' : 'Open menu');
    panel.hidden = !open;
  };
  menuBtn?.addEventListener('click', () => setMenu(menuBtn.getAttribute('aria-expanded') !== 'true'));
  panel?.addEventListener('click', e => { if (e.target.closest('a')) setMenu(false); });
  addEventListener('keydown', e => { if (e.key === 'Escape' && panel && !panel.hidden) { setMenu(false); menuBtn.focus(); } });

  // ---- current section in the nav ----
  const navLinks = [...document.querySelectorAll('.nav a[href^="#"]')];
  const sections = navLinks.map(a => document.querySelector(a.getAttribute('href'))).filter(Boolean);
  const markNav = () => {
    const y = scrollY + innerHeight * 0.35;
    let current = null;
    for (const s of sections) if (s.offsetTop <= y) current = s;
    navLinks.forEach(a => a.setAttribute('aria-current', String(!!current && a.getAttribute('href') === '#' + current.id)));
  };
  addEventListener('scroll', markNav, { passive: true });
  markNav();

  // ---- reveal on enter: checked on scroll so a fast flick never leaves a block hidden ----
  const pending = [...document.querySelectorAll('.reveal')];
  const sweep = () => {
    const limit = innerHeight * 0.92;
    for (let i = pending.length - 1; i >= 0; i--) {
      if (pending[i].getBoundingClientRect().top < limit) { pending[i].classList.add('in'); pending.splice(i, 1); }
    }
    if (!pending.length) removeEventListener('scroll', sweep);
  };
  if (reduceMotion) pending.forEach(el => el.classList.add('in'));
  else { addEventListener('scroll', sweep, { passive: true }); addEventListener('resize', sweep); requestAnimationFrame(sweep); }

  // ---- videos: load a clip only near the viewport ----
  const loadVideo = v => {
    if (v.dataset.loaded) return;
    v.dataset.loaded = '1';
    v.src = v.dataset.src;
    v.preload = 'metadata';
  };
  const tryPlay = v => { loadVideo(v); const p = v.play(); if (p && p.catch) p.catch(() => {}); };

  // Autoplaying tiles (hero, case studies): play muted while on screen, pause when off.
  const autoplay = [...document.querySelectorAll('video[data-autoplay]')];
  if ('IntersectionObserver' in window && !reduceMotion) {
    const io = new IntersectionObserver(entries => {
      entries.forEach(({ target, isIntersecting }) => isIntersecting ? tryPlay(target) : target.pause());
    }, { rootMargin: '120px 0px', threshold: 0.2 });
    autoplay.forEach(v => io.observe(v));
  }

  // Archive films: preview on hover (pointer devices only).
  document.querySelectorAll('.grid-films .item').forEach(item => {
    const v = item.querySelector('video');
    if (!v) return;
    item.addEventListener('pointerenter', e => { if (e.pointerType === 'mouse' && !reduceMotion) tryPlay(v); });
    item.addEventListener('pointerleave', () => { v.pause(); });
  });

  // ---- lightbox ----
  const lb = document.getElementById('lightbox');
  const lbVideo = document.getElementById('lightboxVideo');
  const lbImage = document.getElementById('lightboxImage');
  const lbClose = document.getElementById('lightboxClose');
  let lastFocus = null;
  const openLightbox = ({ video, image, alt }) => {
    lastFocus = document.activeElement;
    if (video) { lbImage.hidden = true; lbVideo.hidden = false; lbVideo.src = video; const p = lbVideo.play(); if (p && p.catch) p.catch(() => {}); }
    else { lbVideo.hidden = true; lbImage.hidden = false; lbImage.src = image; lbImage.alt = alt || ''; }
    lb.hidden = false;
    document.body.style.overflow = 'hidden';
    lbClose.focus();
  };
  const closeLightbox = () => {
    if (lb.hidden) return;
    lb.hidden = true;
    document.body.style.overflow = '';
    lbVideo.pause(); lbVideo.removeAttribute('src'); lbVideo.load(); lbVideo.hidden = true;
    lbImage.removeAttribute('src'); lbImage.hidden = true;
    lastFocus?.focus();
  };
  document.querySelectorAll('[data-video],[data-image]').forEach(el => {
    el.addEventListener('click', () => {
      document.querySelectorAll('.grid-films video').forEach(v => v.pause());
      openLightbox({ video: el.dataset.video, image: el.dataset.image, alt: el.querySelector('img')?.alt });
    });
  });
  lbClose?.addEventListener('click', closeLightbox);
  lb?.addEventListener('click', e => { if (e.target === lb) closeLightbox(); });
  addEventListener('keydown', e => {
    if (lb.hidden) return;
    if (e.key === 'Escape') { e.preventDefault(); closeLightbox(); }
    if (e.key === 'Tab') { e.preventDefault(); lbClose.focus(); }
  });

  // ---- website previews: load the live site at desktop width, scaled to fit ----
  const frames = [...document.querySelectorAll('.site-frame')];
  const scaleFrames = () => frames.forEach(f => f.style.setProperty('--s', (f.clientWidth / 1440).toFixed(4)));
  const loadFrames = () => frames.forEach(f => { const i = f.querySelector('iframe'); if (i && !i.src) i.src = i.dataset.src; });
  addEventListener('resize', scaleFrames);

  // ---- archive tabs ----
  const tabs = [...document.querySelectorAll('.tabs [role="tab"]')];
  const selectTab = tab => {
    tabs.forEach(t => {
      const on = t === tab;
      t.setAttribute('aria-selected', String(on));
      t.tabIndex = on ? 0 : -1;
      document.getElementById(t.getAttribute('aria-controls')).hidden = !on;
    });
    if (tab.id === 'tab-web') { loadFrames(); scaleFrames(); }
    if (tab.id !== 'tab-films') document.querySelectorAll('.grid-films video').forEach(v => v.pause());
  };
  tabs.forEach((t, i) => {
    t.addEventListener('click', () => selectTab(t));
    t.addEventListener('keydown', e => {
      const d = e.key === 'ArrowRight' ? 1 : e.key === 'ArrowLeft' ? -1 : 0;
      if (!d) return;
      e.preventDefault();
      const next = tabs[(i + d + tabs.length) % tabs.length];
      next.focus(); selectTab(next);
    });
  });

  // ---- contact form ----
  const form = document.getElementById('contactForm');
  const status = document.getElementById('status');
  const say = (msg, error) => { status.textContent = msg; status.classList.toggle('error', !!error); };
  form?.addEventListener('submit', async e => {
    e.preventDefault();
    const fd = new FormData(form);
    const data = Object.fromEntries(fd);
    data.services = fd.getAll('services');
    const missing = ['name', 'email', 'brand'].find(k => !String(data[k] || '').trim());
    if (missing) { say('Please fill in your name, email and brand.', true); form.elements[missing].focus(); return; }
    if (!form.elements.email.checkValidity()) { say('Please enter a valid email address.', true); form.elements.email.focus(); return; }
    if (!data.services.length) { say('Please choose at least one service.', true); return; }

    const button = form.querySelector('button[type="submit"]');
    button.disabled = true;
    say('Sending your brief…');
    try {
      const res = await fetch('/api/submit-form', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(data)
      });
      const result = await res.json().catch(() => ({}));
      if (!res.ok || !result.success) throw new Error(result.error || 'Submission failed');
      form.reset();
      say('Thank you. Your brief is with us and we will reply within one working day.');
    } catch (err) {
      // No form backend available (e.g. static hosting): hand the brief to the visitor's email app.
      const lines = [['Name', data.name], ['Email', data.email], ['Phone', data.phone], ['Brand / Business', data.brand],
        ['Industry', data.industry], ['City', data.city], ['Services', data.services.join(', ')], ['Monthly budget', data.budget]]
        .filter(([, v]) => v).map(([k, v]) => k + ': ' + v);
      const body = lines.join('\n') + (data.objectives ? '\n\nWhat we want to achieve:\n' + data.objectives : '');
      const subject = 'New enquiry from ' + (data.brand || data.name || 'the website');
      location.href = 'mailto:frogstudiozz@gmail.com?subject=' + encodeURIComponent(subject) + '&body=' + encodeURIComponent(body);
      say('Opening your email app to send the brief. If nothing opens, write to frogstudiozz@gmail.com.');
    } finally {
      button.disabled = false;
    }
  });
})();
