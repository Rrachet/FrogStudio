// Frog Studios home page.
// Base layer (always): menu, clock, marquees, videos, lightbox, services accordion, contact form.
// Motion layer (GSAP + ScrollTrigger + Lenis, skipped for reduced motion): preloader, smooth scroll,
// section colour changes, line reveals, cursor, image trail, horizontal work gallery, parallax.
(() => {
  const root = document.documentElement;
  const body = document.body;
  const $ = (s, c = document) => c.querySelector(s);
  const $$ = (s, c = document) => Array.from(c.querySelectorAll(s));
  const reduce = matchMedia('(prefers-reduced-motion: reduce)').matches;
  const fine = matchMedia('(hover: hover) and (pointer: fine)').matches;
  const touch = matchMedia('(hover: none), (pointer: coarse)').matches;
  const gsap = window.gsap;
  const ST = window.ScrollTrigger;
  const motion = !!(gsap && ST && !reduce);
  let lenis = null;

  const loader = $('#loader');
  const firstVisit = !root.classList.contains('no-loader');
  try { sessionStorage.setItem('frog-loaded', '1'); } catch (e) { /* private mode */ }
  if (!motion && loader) loader.remove();

  // ---------- Clock (Hyderabad time) ----------
  const clock = $('#clock');
  if (clock) {
    const fmt = new Intl.DateTimeFormat('en-GB', { hour: '2-digit', minute: '2-digit', timeZone: 'Asia/Kolkata' });
    const tick = () => { clock.textContent = fmt.format(new Date()); };
    tick(); setInterval(tick, 20000);
  }

  // ---------- Marquees: duplicate content for a seamless loop ----------
  const track = $('.marquee-track');
  if (track) {
    Array.from(track.children).forEach(li => {
      const c = li.cloneNode(true);
      c.setAttribute('aria-hidden', 'true'); c.dataset.clone = '';
      c.querySelectorAll('img').forEach(i => { i.alt = ''; });
      track.appendChild(c);
    });
  }
  const strip = $('#heroStrip');
  if (strip && touch) {
    const imgs = [];
    for (let r = 0; r < 2; r++) for (let i = 1; i <= 16; i++) imgs.push(`<img src="images/trail/${String(i).padStart(2, '0')}.webp" alt="" loading="lazy" width="400" height="500">`);
    strip.innerHTML = imgs.join('');
  }

  // ---------- Header: scrolled state, hide on scroll down ----------
  const header = $('.site-header');
  let lastY = window.scrollY;
  const onScroll = () => {
    const y = window.scrollY;
    header.classList.toggle('is-scrolled', y > 40);
    if (y > 400 && y > lastY + 2 && !body.classList.contains('menu-open')) header.classList.add('is-hidden');
    else if (y < lastY - 2 || y < 400) header.classList.remove('is-hidden');
    lastY = y;
  };
  window.addEventListener('scroll', onScroll, { passive: true });
  onScroll();

  // ---------- Menu ----------
  const menuBtn = $('#menuBtn');
  const menu = $('#menu');
  let menuTimer;
  const setMenu = open => {
    clearTimeout(menuTimer);
    menuBtn.setAttribute('aria-expanded', String(open));
    menuBtn.querySelector('.menu-btn-label').textContent = open ? 'Close' : 'Menu';
    body.classList.toggle('menu-open', open);
    if (open) {
      menu.hidden = false;
      requestAnimationFrame(() => requestAnimationFrame(() => menu.classList.add('is-open')));
      lenis?.stop();
    } else {
      menu.classList.remove('is-open');
      menuTimer = setTimeout(() => { menu.hidden = true; }, reduce ? 0 : 700);
      lenis?.start();
    }
  };
  menuBtn?.addEventListener('click', () => setMenu(menuBtn.getAttribute('aria-expanded') !== 'true'));
  menu?.addEventListener('click', e => { if (e.target.closest('a')) setMenu(false); });

  // ---------- In-page links (smooth with Lenis) ----------
  document.addEventListener('click', e => {
    const a = e.target.closest('a[href^="#"]');
    if (!a) return;
    const id = a.getAttribute('href');
    const target = id === '#top' ? 0 : (id.length > 1 ? document.getElementById(id.slice(1)) : null);
    if (target === null) return;
    e.preventDefault();
    if (body.classList.contains('menu-open')) setMenu(false);
    if (lenis) {
      // Lazy images can grow the page during the scroll: re-aim once it ends.
      lenis.resize();
      lenis.scrollTo(target, {
        duration: 1.4, force: true,
        onComplete: () => {
          lenis.resize();
          if (target !== 0 && Math.abs(target.getBoundingClientRect().top) > 2) lenis.scrollTo(target, { duration: 0.6, force: true });
        }
      });
    }
    else if (target === 0) window.scrollTo({ top: 0, behavior: reduce ? 'auto' : 'smooth' });
    else target.scrollIntoView({ behavior: reduce ? 'auto' : 'smooth' });
    if (id !== '#top') history.replaceState(null, '', id);
  });

  // ---------- Videos: load on demand, play while visible ----------
  const load = v => { if (!v.src && v.dataset.src) v.src = v.dataset.src; };
  const reelVideo = $('#reelVideo');
  const autoVideos = $$('video[data-autoplay]').concat(reelVideo ? [reelVideo] : []);
  if ('IntersectionObserver' in window && !reduce) {
    const io = new IntersectionObserver(entries => entries.forEach(({ target: v, isIntersecting }) => {
      if (isIntersecting) { load(v); v.play().catch(() => {}); } else v.pause();
    }), { threshold: 0.2 });
    autoVideos.forEach(v => io.observe(v));
  }
  $$('.film').forEach(f => {
    const v = $('video', f);
    if (!fine || reduce) return;
    f.addEventListener('mouseenter', () => { load(v); v.play().catch(() => {}); });
    f.addEventListener('mouseleave', () => v.pause());
  });

  // ---------- Lightbox ----------
  const lb = $('#lightbox'), lbVideo = $('#lightboxVideo'), lbImage = $('#lightboxImage'), lbClose = $('#lightboxClose');
  let lbReturn = null;
  const openLightbox = (kind, src, alt) => {
    lbReturn = document.activeElement;
    lbVideo.hidden = kind !== 'video'; lbImage.hidden = kind !== 'image';
    if (kind === 'video') { lbVideo.src = src; lbVideo.play().catch(() => {}); }
    else { lbImage.src = src; lbImage.alt = alt || ''; }
    lb.hidden = false; lenis?.stop(); lbClose.focus();
  };
  const closeLightbox = () => {
    if (lb.hidden) return;
    lbVideo.pause(); lbVideo.removeAttribute('src'); lbVideo.load();
    lb.hidden = true; lenis?.start(); lbReturn?.focus();
  };
  $$('.film').forEach(f => f.addEventListener('click', () => openLightbox('video', f.dataset.video)));
  $$('.piece').forEach(p => p.addEventListener('click', () => openLightbox('image', p.dataset.image, $('img', p)?.alt)));
  const reelFrame = $('#reelFrame');
  const openReel = () => openLightbox('video', 'images/reel.mp4');
  reelFrame?.addEventListener('click', openReel);
  reelFrame?.addEventListener('keydown', e => { if (e.key === 'Enter' || e.key === ' ') { e.preventDefault(); openReel(); } });
  lbClose?.addEventListener('click', closeLightbox);
  lb?.addEventListener('click', e => { if (e.target === lb) closeLightbox(); });
  document.addEventListener('keydown', e => {
    if (e.key !== 'Escape') return;
    if (!lb.hidden) closeLightbox();
    else if (body.classList.contains('menu-open')) { setMenu(false); menuBtn.focus(); }
  });
  lb?.addEventListener('keydown', e => { if (e.key === 'Tab') { e.preventDefault(); lbClose.focus(); } });

  // ---------- Services accordion ----------
  let refreshTimer;
  const refreshSoon = () => { clearTimeout(refreshTimer); refreshTimer = setTimeout(() => ST?.refresh(), 650); };
  $$('.svc').forEach((item, i) => {
    const btn = $('.svc-head', item);
    const panel = $('.svc-body', item);
    panel.id = 'svc-panel-' + (i + 1);
    btn.setAttribute('aria-controls', panel.id);
    btn.addEventListener('click', () => {
      const open = !item.classList.contains('is-open');
      item.classList.toggle('is-open', open);
      btn.setAttribute('aria-expanded', String(open));
      if (motion) refreshSoon();
    });
  });

  // ---------- Contact form ----------
  const form = $('#contactForm');
  const status = $('#status');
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
      const bodyText = lines.join('\n') + (data.objectives ? '\n\nWhat we want to achieve:\n' + data.objectives : '');
      const subject = 'New enquiry from ' + (data.brand || data.name || 'the website');
      location.href = 'mailto:frogstudiozz@gmail.com?subject=' + encodeURIComponent(subject) + '&body=' + encodeURIComponent(bodyText);
      say('Opening your email app to send the brief. If nothing opens, write to frogstudiozz@gmail.com.');
    } finally {
      button.disabled = false;
    }
  });

  if (!motion) return;

  // =====================================================================
  // Motion layer
  // =====================================================================
  gsap.registerPlugin(ST);
  root.classList.add('fx');
  body.dataset.surface = 'dark';

  // Smooth scroll
  if (window.Lenis) {
    lenis = new window.Lenis({ lerp: 0.09, wheelMultiplier: 1, smoothWheel: true });
    lenis.on('scroll', ST.update);
    gsap.ticker.add(t => lenis.raf(t * 1000));
    gsap.ticker.lagSmoothing(0);
  }

  // Split helpers
  const splitWords = el => {
    const words = el.textContent.trim().split(/\s+/);
    el.setAttribute('aria-label', el.textContent.trim());
    el.innerHTML = words.map(w => `<span class="w" aria-hidden="true">${w.replace(/&/g, '&amp;').replace(/</g, '&lt;')}</span>`).join(' ');
    return $$('.w', el);
  };
  const footWord = $('.footer-word');
  let footChars = [];
  if (footWord) {
    footWord.innerHTML = Array.from(footWord.textContent).map(c => c === ' ' ? ' ' : `<span class="ch">${c}</span>`).join('');
    footChars = $$('.ch', footWord);
  }

  // Hero intro (after the loader on a first visit)
  const heroLines = $$('.hero-title .line > span');
  const heroFades = $$('[data-fade]');
  gsap.set(heroLines, { yPercent: 115 });
  gsap.set(heroFades, { autoAlpha: 0, y: 20 });
  const heroIn = () => {
    const tl = gsap.timeline();
    tl.to(heroLines, { yPercent: 0, duration: 1.3, stagger: 0.09, ease: 'expo.out' })
      .to(heroFades, { autoAlpha: 1, y: 0, duration: 1, stagger: 0.08, ease: 'power3.out' }, '-=0.9');
    return tl;
  };

  if (loader && firstVisit) {
    loader.style.animation = 'none';
    lenis?.stop();
    const count = $('#loaderCount'), bar = $('#loaderBar');
    const state = { v: 0 };
    gsap.timeline()
      .from('.loader-word span', { yPercent: 110, duration: 0.9, ease: 'expo.out' })
      .to(state, { v: 100, duration: 1.6, ease: 'power2.inOut', onUpdate: () => { count.textContent = Math.round(state.v); } }, 0)
      .to(bar, { scaleX: 1, duration: 1.6, ease: 'power2.inOut' }, 0)
      .to(loader, { yPercent: -100, duration: 1, ease: 'expo.inOut' }, '+=0.1')
      .add(() => { heroIn(); lenis?.start(); }, '-=0.45')
      .add(() => loader.remove());
  } else {
    loader?.remove();
    heroIn();
  }

  // Line reveals for section headings
  $$('.display').forEach(h => {
    gsap.from($$('.line > span', h), {
      yPercent: 115, duration: 1.2, stagger: 0.08, ease: 'expo.out',
      scrollTrigger: { trigger: h, start: 'top 88%' }
    });
  });

  // Showreel grows to full width
  if (reelFrame) {
    gsap.fromTo(reelFrame, { scale: 0.58 }, {
      scale: 1, ease: 'none',
      scrollTrigger: { trigger: '.reel', start: 'top 95%', end: 'top 10%', scrub: true }
    });
  }

  // Statement words light up
  const statement = $('#statement');
  if (statement) {
    gsap.to(splitWords(statement), {
      opacity: 1, stagger: 0.1, ease: 'none',
      scrollTrigger: { trigger: statement, start: 'top 80%', end: 'bottom 45%', scrub: true }
    });
  }

  const mm = gsap.matchMedia();

  // Horizontal work gallery (desktop)
  mm.add('(min-width: 1024px)', () => {
    const pin = $('#workPin'), trackEl = $('#workTrack'), bar = $('#workProgress');
    const dist = () => Math.max(0, trackEl.scrollWidth - window.innerWidth + parseFloat(getComputedStyle(pin).paddingLeft) * 2);
    gsap.to(trackEl, {
      x: () => -dist(), ease: 'none',
      scrollTrigger: {
        trigger: pin, start: 'top top', end: () => '+=' + dist(), pin: true, scrub: 0.8,
        invalidateOnRefresh: true, anticipatePin: 1,
        onUpdate: self => gsap.set(bar, { scaleX: self.progress })
      }
    });
  });
  mm.add('(max-width: 1023px)', () => {
    $$('.wcard').forEach(c => gsap.from(c, { y: 60, autoAlpha: 0, duration: 1, ease: 'power3.out', scrollTrigger: { trigger: c, start: 'top 90%' } }));
  });

  // Counters
  $$('[data-count]').forEach(el => {
    const end = parseFloat(el.dataset.count), dec = parseInt(el.dataset.decimals || '0', 10);
    const s = { v: 0 };
    el.textContent = (0).toFixed(dec);
    gsap.to(s, {
      v: end, duration: 2, ease: 'power3.out',
      scrollTrigger: { trigger: el, start: 'top 85%', once: true },
      onUpdate: () => { el.textContent = s.v.toFixed(dec); }
    });
  });

  // Archive parallax columns and reveals
  mm.add('(min-width: 901px)', () => {
    $$('#masonry .col').forEach(col => {
      const sp = parseFloat(col.dataset.speed || '0');
      gsap.fromTo(col, { y: -sp * 10 }, { y: sp * 10, ease: 'none', scrollTrigger: { trigger: '#masonry', start: 'top bottom', end: 'bottom top', scrub: true } });
    });
  });
  $$('.film, .sites li, .tool, .studio-media, .facts div').forEach(el => {
    gsap.from(el, { y: 50, autoAlpha: 0, duration: 1.1, ease: 'power3.out', scrollTrigger: { trigger: el, start: 'top 92%' } });
  });
  $$('.svc').forEach((el, i) => {
    gsap.from(el, { y: 40, autoAlpha: 0, duration: 1, delay: i * 0.05, ease: 'power3.out', scrollTrigger: { trigger: el, start: 'top 94%' } });
  });

  // Process cards stack: earlier cards recede
  const cards = $$('.stack-card');
  cards.forEach((card, i) => {
    const next = cards[i + 1];
    if (!next) return;
    gsap.to(card, {
      scale: 0.93, filter: 'brightness(.9)', ease: 'none',
      scrollTrigger: { trigger: next, start: 'top bottom', end: 'top 30%', scrub: true }
    });
  });

  // Studio image parallax
  const studioImg = $('.studio-media img');
  if (studioImg) gsap.fromTo(studioImg, { yPercent: 8, rotate: -4 }, { yPercent: -8, rotate: 4, ease: 'none', scrollTrigger: { trigger: '.studio', start: 'top bottom', end: 'bottom top', scrub: true } });

  // Footer wordmark
  if (footChars.length) {
    footWord.style.overflow = 'hidden';
    gsap.from(footChars, { yPercent: 105, duration: 1.1, stagger: 0.035, ease: 'expo.out', scrollTrigger: { trigger: footWord, start: 'top 95%' } });
  }

  // Cursor, magnetic buttons, image trail, services preview (fine pointers only)
  if (fine) {
    const cursor = $('#cursor'), label = $('#cursorLabel');
    const cx = gsap.quickTo(cursor, 'x', { duration: 0.35, ease: 'power3.out' });
    const cy = gsap.quickTo(cursor, 'y', { duration: 0.35, ease: 'power3.out' });
    window.addEventListener('pointermove', e => { cx(e.clientX); cy(e.clientY); cursor.classList.remove('is-hidden'); }, { passive: true });
    document.addEventListener('pointerleave', () => cursor.classList.add('is-hidden'));
    document.addEventListener('pointerover', e => {
      const lab = e.target.closest('[data-cursor]');
      if (lab) { label.textContent = lab.dataset.cursor; cursor.classList.add('is-label'); cursor.classList.remove('is-hover'); return; }
      cursor.classList.remove('is-label');
      cursor.classList.toggle('is-hover', !!e.target.closest('a, button, [data-hover], input, select, textarea, label'));
    });

    $$('[data-magnetic]').forEach(el => {
      const xTo = gsap.quickTo(el, 'x', { duration: 0.6, ease: 'elastic.out(1, .4)' });
      const yTo = gsap.quickTo(el, 'y', { duration: 0.6, ease: 'elastic.out(1, .4)' });
      el.addEventListener('pointermove', e => {
        const r = el.getBoundingClientRect();
        xTo((e.clientX - r.left - r.width / 2) * 0.3);
        yTo((e.clientY - r.top - r.height / 2) * 0.4);
      });
      el.addEventListener('pointerleave', () => { xTo(0); yTo(0); });
    });

    // Image trail in the hero
    const hero = $('#hero'), trail = $('#trail');
    let pool = null, idx = 0, last = null;
    hero?.addEventListener('pointermove', e => {
      if (!pool) {
        pool = [];
        for (let i = 1; i <= 16; i++) {
          const img = new Image();
          img.src = `images/trail/${String(i).padStart(2, '0')}.webp`;
          img.alt = ''; img.decoding = 'async';
          trail.appendChild(img); pool.push(img);
        }
      }
      const r = hero.getBoundingClientRect();
      const x = e.clientX - r.left, y = e.clientY - r.top;
      if (last && Math.hypot(x - last.x, y - last.y) < 110) return;
      last = { x, y };
      const img = pool[idx++ % pool.length];
      if (!img.complete) return;
      const w = img.offsetWidth, h = img.offsetHeight;
      gsap.killTweensOf(img);
      gsap.set(img, { x: x - w / 2, y: y - h / 2, zIndex: idx });
      gsap.timeline()
        .fromTo(img, { autoAlpha: 1, scale: 0.4, rotate: gsap.utils.random(-12, 12) }, { scale: 1, rotate: gsap.utils.random(-6, 6), duration: 0.6, ease: 'expo.out' })
        .to(img, { autoAlpha: 0, scale: 0.85, y: '+=40', duration: 0.7, ease: 'power2.in' }, 0.75);
    });

    // Floating preview on the services list
    const float = $('#svcFloat'), floatImg = $('#svcFloatImg'), list = $('.svc-list');
    if (float && list) {
      const fx = gsap.quickTo(float, 'x', { duration: 0.6, ease: 'power3.out' });
      const fy = gsap.quickTo(float, 'y', { duration: 0.6, ease: 'power3.out' });
      let shown = false;
      $$('.svc', list).forEach(item => item.addEventListener('pointerenter', e => {
        if (!shown) { gsap.set(float, { x: e.clientX + 40, y: e.clientY }); shown = true; }
        if (floatImg.getAttribute('src') !== item.dataset.img) floatImg.src = item.dataset.img;
        gsap.to(float, { autoAlpha: 1, scale: 1, rotate: gsap.utils.random(-6, 6), duration: 0.5, ease: 'power3.out' });
      }));
      list.addEventListener('pointermove', e => { fx(e.clientX + 40); fy(e.clientY); });
      list.addEventListener('pointerleave', () => (shown = false, gsap.to(float, { autoAlpha: 0, scale: 0.6, duration: 0.4, ease: 'power3.in' })));
      gsap.set(float, { scale: 0.6 });
    }
  }

  // Section colour: the body takes the theme of the section crossing the middle of the screen.
  // Created last so that it measures after the work section is pinned.
  $$('main > section[data-theme], footer[data-theme]').forEach(sec => {
    ST.create({
      trigger: sec, start: 'top 50%', end: 'bottom 50%',
      onToggle: self => { if (self.isActive) body.dataset.surface = sec.dataset.theme; }
    });
  });

  window.addEventListener('load', () => ST.refresh());
  document.fonts?.ready.then(() => ST.refresh());
})();
