// Fieldnote landing page interactions
(function () {
  document.documentElement.classList.add("js");
  const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  const finePointer = window.matchMedia("(hover: hover) and (pointer: fine)").matches;

  // Current year in the footer
  const year = document.getElementById("year");
  if (year) year.textContent = new Date().getFullYear();

  // Header shadow + gradient scroll-progress bar
  const header = document.querySelector(".site-header");
  const progress = document.querySelector(".scroll-progress");
  let ticking = false;
  const onScroll = () => {
    if (ticking) return;
    ticking = true;
    requestAnimationFrame(() => {
      header.classList.toggle("is-scrolled", window.scrollY > 8);
      const max = document.documentElement.scrollHeight - window.innerHeight;
      if (progress) progress.style.setProperty("--progress", max > 0 ? (window.scrollY / max).toFixed(4) : 0);
      ticking = false;
    });
  };
  onScroll();
  window.addEventListener("scroll", onScroll, { passive: true });

  // Mobile menu
  const toggle = document.querySelector(".nav-toggle");
  const menu = document.getElementById("nav-menu");
  const setMenu = (open) => {
    menu.classList.toggle("is-open", open);
    toggle.setAttribute("aria-expanded", String(open));
    toggle.setAttribute("aria-label", open ? "Close menu" : "Open menu");
    toggle.querySelector("use").setAttribute("href", open ? "#i-x" : "#i-menu");
  };
  toggle.addEventListener("click", () => setMenu(!menu.classList.contains("is-open")));
  menu.querySelectorAll("a").forEach((a) => a.addEventListener("click", () => setMenu(false)));
  document.addEventListener("keydown", (e) => {
    if (e.key === "Escape" && menu.classList.contains("is-open")) {
      setMenu(false);
      toggle.focus();
    }
  });

  // Count-up numbers in the hero mockup
  document.querySelectorAll("[data-count]").forEach((el) => {
    const target = Number(el.dataset.count);
    if (reduceMotion) { el.textContent = target.toLocaleString(); return; }
    const start = performance.now();
    const duration = 1400;
    const tick = (now) => {
      const p = Math.min((now - start) / duration, 1);
      el.textContent = Math.round(target * (1 - Math.pow(1 - p, 3))).toLocaleString();
      if (p < 1) requestAnimationFrame(tick);
    };
    requestAnimationFrame(tick);
  });

  // Reveal on scroll: only elements below the first screen get a pending
  // (offset, slightly faded) state, so the page is complete at rest.
  const revealEls = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window && !reduceMotion) {
    const io = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.remove("is-pending");
          io.unobserve(entry.target);
        }
      });
    }, { threshold: 0.1, rootMargin: "0px 0px -40px 0px" });
    revealEls.forEach((el, i) => {
      if (el.getBoundingClientRect().top > window.innerHeight) {
        el.classList.add("is-pending");
        el.style.transitionDelay = `${(i % 3) * 90}ms`;
        io.observe(el);
      }
    });
  }

  // Cursor spotlight on glass cards
  if (finePointer) {
    document.querySelectorAll(".spotlight").forEach((card) => {
      card.addEventListener("pointermove", (e) => {
        const r = card.getBoundingClientRect();
        card.style.setProperty("--mx", `${e.clientX - r.left}px`);
        card.style.setProperty("--my", `${e.clientY - r.top}px`);
      });
    });
  }

  // 3D tilt on the hero mockup
  const visual = document.querySelector(".hero-visual");
  const tilt = document.querySelector(".tilt");
  if (visual && tilt && finePointer && !reduceMotion) {
    visual.addEventListener("pointermove", (e) => {
      const r = visual.getBoundingClientRect();
      const x = (e.clientX - r.left) / r.width - 0.5;
      const y = (e.clientY - r.top) / r.height - 0.5;
      tilt.style.setProperty("--ry", `${(x * 10).toFixed(2)}deg`);
      tilt.style.setProperty("--rx", `${(-y * 8).toFixed(2)}deg`);
    });
    visual.addEventListener("pointerleave", () => {
      tilt.style.setProperty("--ry", "0deg");
      tilt.style.setProperty("--rx", "0deg");
    });
  }

  // Pricing: monthly / yearly toggle with sliding pill and flipping prices
  const toggleBtns = document.querySelectorAll(".toggle-btn");
  const pill = document.querySelector(".toggle-pill");
  const movePill = (btn) => {
    if (!pill) return;
    pill.style.width = `${btn.offsetWidth}px`;
    pill.style.transform = `translateX(${btn.offsetLeft - 4}px)`;
  };
  const active = document.querySelector(".toggle-btn.is-active");
  if (active) movePill(active);
  window.addEventListener("resize", () => {
    const a = document.querySelector(".toggle-btn.is-active");
    if (a) movePill(a);
  });
  if (document.fonts && document.fonts.ready) {
    document.fonts.ready.then(() => {
      const a = document.querySelector(".toggle-btn.is-active");
      if (a) movePill(a);
    });
  }
  toggleBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      if (btn.classList.contains("is-active")) return;
      const period = btn.dataset.billing;
      toggleBtns.forEach((b) => {
        const on = b === btn;
        b.classList.toggle("is-active", on);
        b.setAttribute("aria-pressed", String(on));
      });
      movePill(btn);
      document.querySelectorAll(".amount[data-monthly]").forEach((el) => {
        const next = `$${el.dataset[period]}`;
        if (el.textContent === next) return;
        if (reduceMotion) { el.textContent = next; return; }
        el.classList.remove("is-changing");
        void el.offsetWidth; // restart the animation
        el.classList.add("is-changing");
        setTimeout(() => { el.textContent = next; }, 160);
      });
    });
  });

  // Signup form validation (demo only: nothing is sent)
  const form = document.querySelector(".signup-form");
  const input = form.querySelector("#email");
  const msg = form.querySelector("#email-msg");
  const showMsg = (text, type) => {
    msg.textContent = text;
    msg.className = `field-msg${type ? " is-" + type : ""}`;
  };
  const emailOk = (v) => /^[^\s@]+@[^\s@]+\.[^\s@]{2,}$/.test(v);

  input.addEventListener("blur", () => {
    if (input.value && !emailOk(input.value.trim())) {
      input.setAttribute("aria-invalid", "true");
      showMsg("Please enter a valid email, like name@organization.org.", "error");
    }
  });
  input.addEventListener("input", () => {
    if (input.getAttribute("aria-invalid") === "true" && emailOk(input.value.trim())) {
      input.removeAttribute("aria-invalid");
      showMsg("", "");
    }
  });

  form.addEventListener("submit", (e) => {
    e.preventDefault();
    const value = input.value.trim();
    if (!value || !emailOk(value)) {
      input.setAttribute("aria-invalid", "true");
      showMsg(value ? "Please enter a valid email, like name@organization.org." : "Enter your work email to get started.", "error");
      input.focus();
      return;
    }
    input.removeAttribute("aria-invalid");
    const btn = form.querySelector("button");
    btn.disabled = true;
    btn.textContent = "Sending…";
    setTimeout(() => {
      btn.disabled = false;
      btn.textContent = "Get started";
      form.reset();
      showMsg("Thanks! This is a demo, so no email was sent.", "success");
    }, 900);
  });
})();
