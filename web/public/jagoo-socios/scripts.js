/**
 * ================================================================
 * JAGOO — Portal de Negocios | scripts.js
 * ================================================================
 *
 * DATOS EDITABLES
 * Cambia estos valores para actualizar todas las cifras del sitio
 * sin tocar el HTML.
 * ================================================================
 */
const JS_DATA = {
  users:       '350.000',    // usuarios activos en Ecuador/Oriente
  commission:  '10%',        // comisión Jagoo
  promoMonths: '2',          // meses de publicidad gratuita
  plusDays:    '30',         // días de Jagoo Plus gratis
};


/* ----------------------------------------------------------------
   1. INYECTAR DATOS EDITABLES
   ---------------------------------------------------------------- */
document.addEventListener('DOMContentLoaded', () => {

  const set = (id, val) => {
    const el = document.getElementById(id);
    if (el) el.textContent = val;
  };

  set('stat-users',        JS_DATA.users);
  set('stat-commission',   JS_DATA.commission);
  set('stat-promo-months', JS_DATA.promoMonths);
  set('stat-plus-days',    JS_DATA.plusDays);

  // Año en footer
  set('copy-year', new Date().getFullYear());

  // ----------------------------------------------------------------
  // 2. HEADER FIJO — scroll shadow
  // ----------------------------------------------------------------
  const header = document.getElementById('header');

  window.addEventListener('scroll', () => {
    header.style.boxShadow = window.scrollY > 10
      ? '0 2px 16px rgba(0,0,0,0.14)'
      : '0 1px 8px rgba(0,0,0,0.08)';
  }, { passive: true });


  // ----------------------------------------------------------------
  // 3. MENÚ HAMBURGUESA
  // ----------------------------------------------------------------
  const burgerBtn = document.getElementById('burger-btn');
  const navDrawer = document.getElementById('nav-drawer');

  burgerBtn.addEventListener('click', () => {
    const isOpen = navDrawer.classList.toggle('is-open');
    burgerBtn.setAttribute('aria-expanded', String(isOpen));
    navDrawer.setAttribute('aria-hidden', String(!isOpen));
  });

  // Cierra el drawer al hacer clic en un enlace
  navDrawer.querySelectorAll('a').forEach(link => {
    link.addEventListener('click', () => {
      navDrawer.classList.remove('is-open');
      burgerBtn.setAttribute('aria-expanded', 'false');
      navDrawer.setAttribute('aria-hidden', 'true');
    });
  });

  // Cierra el drawer si se hace clic fuera
  document.addEventListener('click', e => {
    if (!header.contains(e.target)) {
      navDrawer.classList.remove('is-open');
      burgerBtn.setAttribute('aria-expanded', 'false');
      navDrawer.setAttribute('aria-hidden', 'true');
    }
  });


  // ----------------------------------------------------------------
  // 4. ACORDEÓN GENÉRICO
  //    Funciona para #docs-accordion y #faq-list
  // ----------------------------------------------------------------
  function initAccordion(container, triggerSelector, panelSelector, { exclusive = false } = {}) {
    const triggers = container.querySelectorAll(triggerSelector);

    triggers.forEach(trigger => {
      const panelId = trigger.getAttribute('aria-controls') || trigger.nextElementSibling?.id;
      const panel   = panelId
        ? document.getElementById(panelId)
        : trigger.nextElementSibling;

      if (!panel) return;

      trigger.addEventListener('click', () => {
        const isOpen = trigger.getAttribute('aria-expanded') === 'true';

        // Cierra todos si es exclusivo
        if (exclusive) {
          triggers.forEach(t => {
            t.setAttribute('aria-expanded', 'false');
            const p = document.getElementById(t.getAttribute('aria-controls')) || t.nextElementSibling;
            if (p) p.hidden = true;
          });
        }

        trigger.setAttribute('aria-expanded', String(!isOpen));
        panel.hidden = isOpen;

        // Scroll suave al panel si se acaba de abrir
        if (!isOpen) {
          setTimeout(() => {
            panel.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
          }, 50);
        }
      });
    });
  }

  // Docs accordion (sección pasos)
  const docsAccordion = document.getElementById('docs-accordion');
  if (docsAccordion) {
    initAccordion(docsAccordion, '.accordion__trigger', '.accordion__panel');
  }

  // FAQ
  const faqList = document.getElementById('faq-list');
  if (faqList) {
    initAccordion(faqList, '.faq__trigger', '.faq__panel', { exclusive: true });
  }


  // ----------------------------------------------------------------
  // 5. CARRUSEL INFINITO — duplicar ítems para bucle sin salto
  // ----------------------------------------------------------------
  const brandsTrack = document.getElementById('brands-track');
  if (brandsTrack) {
    // Duplicamos el contenido para que el bucle de CSS sea perfecto
    const original = brandsTrack.innerHTML;
    brandsTrack.innerHTML = original + original;
  }


  // ----------------------------------------------------------------
  // 6. SCROLL REVEAL
  // ----------------------------------------------------------------
  const revealEls = document.querySelectorAll(
    '.steps__item, .article-card, .testimonial-card, .solution-card, ' +
    '.fleet__text, .fleet__images, .hero__card, .join__video-wrap, ' +
    '.accordion, .faq__item'
  );

  revealEls.forEach(el => el.classList.add('reveal'));

  const observer = new IntersectionObserver(
    entries => {
      entries.forEach(entry => {
        if (entry.isIntersecting) {
          entry.target.classList.add('is-visible');
          observer.unobserve(entry.target);
        }
      });
    },
    { threshold: 0.12 }
  );

  revealEls.forEach(el => observer.observe(el));


  // ----------------------------------------------------------------
  // 7. SMOOTH SCROLL para anclas (fallback para navegadores viejos)
  // ----------------------------------------------------------------
  document.querySelectorAll('a[href^="#"]').forEach(anchor => {
    anchor.addEventListener('click', e => {
      const target = document.querySelector(anchor.getAttribute('href'));
      if (target) {
        e.preventDefault();
        const top = target.getBoundingClientRect().top + window.scrollY;
        const headerH = parseInt(getComputedStyle(document.documentElement).getPropertyValue('--header-h')) || 68;
        window.scrollTo({ top: top - headerH - 16, behavior: 'smooth' });
      }
    });
  });

});
