// Fieldnote landing page interactions
(function () {
  document.documentElement.classList.add("js");
  const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;

  // Current year in the footer
  const year = document.getElementById("year");
  if (year) year.textContent = new Date().getFullYear();

  // Header shadow after scrolling
  const header = document.querySelector(".site-header");
  const onScroll = () => header.classList.toggle("is-scrolled", window.scrollY > 8);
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
  const countUp = (el) => {
    const target = Number(el.dataset.count);
    if (reduceMotion) { el.textContent = target.toLocaleString(); return; }
    const start = performance.now();
    const duration = 1400;
    const tick = (now) => {
      const p = Math.min((now - start) / duration, 1);
      const eased = 1 - Math.pow(1 - p, 3);
      el.textContent = Math.round(target * eased).toLocaleString();
      if (p < 1) requestAnimationFrame(tick);
    };
    requestAnimationFrame(tick);
  };
  document.querySelectorAll("[data-count]").forEach(countUp);

  // Reveal on scroll
  const revealEls = document.querySelectorAll(".reveal");
  if ("IntersectionObserver" in window && !reduceMotion) {
    const io = new IntersectionObserver((entries) => {
      entries.forEach((entry) => {
        if (entry.isIntersecting) {
          entry.target.classList.add("is-visible");
          io.unobserve(entry.target);
        }
      });
    }, { threshold: 0.12, rootMargin: "0px 0px -40px 0px" });
    revealEls.forEach((el, i) => {
      el.style.transitionDelay = `${(i % 3) * 80}ms`;
      io.observe(el);
    });
  } else {
    revealEls.forEach((el) => el.classList.add("is-visible"));
  }

  // Pricing: monthly / yearly toggle
  const toggleBtns = document.querySelectorAll(".toggle-btn");
  toggleBtns.forEach((btn) => {
    btn.addEventListener("click", () => {
      const period = btn.dataset.billing;
      toggleBtns.forEach((b) => {
        const active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-pressed", String(active));
      });
      document.querySelectorAll(".amount[data-monthly]").forEach((el) => {
        el.textContent = `$${el.dataset[period]}`;
      });
    });
  });

  // Signup form validation
  const form = document.querySelector(".signup-form");
  const input = form.querySelector("#email");
  const msg = form.querySelector("#email-msg");
  const showMsg = (text, type) => {
    msg.textContent = text;
    msg.className = `field-msg ${type ? "is-" + type : ""}`;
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
    if (!value) {
      input.setAttribute("aria-invalid", "true");
      showMsg("Enter your work email to get started.", "error");
      input.focus();
      return;
    }
    if (!emailOk(value)) {
      input.setAttribute("aria-invalid", "true");
      showMsg("Please enter a valid email, like name@organization.org.", "error");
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
      showMsg("Thanks! Check your inbox for a link to set up your workspace.", "success");
    }, 900);
  });
})();
