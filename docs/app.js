(() => {
  "use strict";

  const SUPPORTED = ["zh-CN", "zh-TW", "zh-MO", "en"];
  const DEFAULT_LANG = "zh-CN";
  const STORAGE_LANG = "lspguard-lang";
  const STORAGE_THEME = "lspguard-theme";
  const dictCache = new Map();
  let currentLang = DEFAULT_LANG;
  let currentDict = null;
  let menuOpen = false;

  const $ = (selector, root = document) => root.querySelector(selector);
  const $$ = (selector, root = document) => Array.from(root.querySelectorAll(selector));

  function normalizeLang(value) {
    if (!value) return null;
    const lang = String(value).toLowerCase();
    if (lang.startsWith("zh")) {
      if (lang.includes("mo")) return "zh-MO";
      if (lang.includes("tw") || lang.includes("hk") || lang.includes("hant")) return "zh-TW";
      return "zh-CN";
    }
    if (lang.startsWith("en")) return "en";
    return null;
  }

  function initialLang() {
    const fromQuery = normalizeLang(new URLSearchParams(window.location.search).get("lang"));
    if (fromQuery) return fromQuery;
    const fromStore = normalizeLang(localStorage.getItem(STORAGE_LANG));
    if (fromStore) return fromStore;
    return normalizeLang(navigator.language) || DEFAULT_LANG;
  }

  async function loadDict(lang) {
    if (dictCache.has(lang)) return dictCache.get(lang);
    const response = await fetch(`i18n/${lang}.json`, { cache: "no-cache" });
    if (!response.ok) throw new Error(`Failed to load ${lang}: ${response.status}`);
    const data = await response.json();
    dictCache.set(lang, data);
    return data;
  }

  function applyDict(data) {
    currentDict = data;

    $$("[data-i18n]").forEach((el) => {
      const key = el.getAttribute("data-i18n");
      if (data[key] != null) el.textContent = data[key];
    });

    $$("[data-i18n-alt]").forEach((el) => {
      const key = el.getAttribute("data-i18n-alt");
      if (data[key] != null) el.setAttribute("alt", data[key]);
    });

    $$("[data-i18n-aria]").forEach((el) => {
      const key = el.getAttribute("data-i18n-aria");
      if (data[key] != null) el.setAttribute("aria-label", data[key]);
    });

    if (data["meta.title"]) document.title = data["meta.title"];

    const description = $('meta[name="description"]');
    if (description && data["meta.description"]) {
      description.setAttribute("content", data["meta.description"]);
    }

    const ogTitle = $('meta[property="og:title"]');
    if (ogTitle && data["meta.title"]) ogTitle.setAttribute("content", data["meta.title"]);

    const ogDescription = $('meta[property="og:description"]');
    if (ogDescription && data["meta.description"]) {
      ogDescription.setAttribute("content", data["meta.description"]);
    }

    syncMenuLabel();
  }

  function syncMenuLabel() {
    const button = $("#menu-btn");
    if (!button || !currentDict) return;
    const key = menuOpen ? "a11y.close" : "a11y.menu";
    if (currentDict[key]) button.setAttribute("aria-label", currentDict[key]);
  }

  async function setLanguage(lang, options = {}) {
    const { persist = true, updateUrl = true } = options;
    const target = SUPPORTED.includes(lang) ? lang : DEFAULT_LANG;
    let data;

    try {
      data = await loadDict(target);
    } catch (error) {
      if (target !== DEFAULT_LANG) {
        try {
          data = await loadDict(DEFAULT_LANG);
        } catch (fallbackError) {
          console.warn(fallbackError);
          return;
        }
      } else {
        console.warn(error);
        return;
      }
    }

    currentLang = target;
    applyDict(data);
    document.documentElement.lang = target;

    const select = $("#lang-select");
    if (select) select.value = target;

    if (persist) {
      try {
        localStorage.setItem(STORAGE_LANG, target);
      } catch (error) {
        /* storage may be unavailable */
      }
    }

    if (updateUrl) {
      try {
        const url = new URL(window.location.href);
        url.searchParams.set("lang", target);
        window.history.replaceState(null, "", url);
      } catch (error) {
        /* file:// or restricted context */
      }
    }
  }

  function applyTheme(theme, persist = true) {
    const target = theme === "light" ? "light" : "dark";
    document.documentElement.dataset.theme = target;
    const meta = $('meta[name="theme-color"]');
    if (meta) meta.setAttribute("content", target === "light" ? "#f4f7fd" : "#07111f");
    $$("img[data-shot]").forEach((img) => {
      const name = img.getAttribute("data-shot");
      if (name) img.src = `assets/screens/${target}/${name}.png`;
    });
    if (persist) {
      try {
        localStorage.setItem(STORAGE_THEME, target);
      } catch (error) {
        /* storage may be unavailable */
      }
    }
  }

  function initialTheme() {
    let stored = null;
    try {
      stored = localStorage.getItem(STORAGE_THEME);
    } catch (error) {
      /* storage may be unavailable */
    }
    if (stored === "light" || stored === "dark") return stored;
    return window.matchMedia && window.matchMedia("(prefers-color-scheme: light)").matches
      ? "light"
      : "dark";
  }

  function setMenu(open) {
    menuOpen = Boolean(open);
    const header = $(".site-header");
    const button = $("#menu-btn");
    if (header) header.classList.toggle("nav-open", menuOpen);
    if (button) button.setAttribute("aria-expanded", menuOpen ? "true" : "false");
    syncMenuLabel();
  }

  function setupMenu() {
    const button = $("#menu-btn");
    if (!button) return;

    button.addEventListener("click", () => setMenu(!menuOpen));

    $$("#nav-links a").forEach((link) => {
      link.addEventListener("click", () => setMenu(false));
    });

    document.addEventListener("click", (event) => {
      if (!menuOpen) return;
      const header = $(".site-header");
      if (header && !header.contains(event.target)) setMenu(false);
    });

    document.addEventListener("keydown", (event) => {
      if (event.key === "Escape" && menuOpen) setMenu(false);
    });
  }

  function setupReveal() {
    const elements = $$(".reveal");
    if (!elements.length) return;

    if (!("IntersectionObserver" in window)) {
      elements.forEach((el) => el.classList.add("visible"));
      return;
    }

    const observer = new IntersectionObserver(
      (entries) => {
        entries.forEach((entry) => {
          if (entry.isIntersecting) {
            entry.target.classList.add("visible");
            observer.unobserve(entry.target);
          }
        });
      },
      { threshold: 0.12, rootMargin: "0px 0px -40px 0px" }
    );

    elements.forEach((el) => observer.observe(el));
  }

  function setupFaq() {
    const items = $$(".faq-item");
    items.forEach((item) => {
      item.addEventListener("toggle", () => {
        if (!item.open) return;
        items.forEach((other) => {
          if (other !== item && other.open) other.open = false;
        });
      });
    });
  }

  function setupScrollHeader() {
    const header = $(".site-header");
    if (!header) return;
    const update = () => header.classList.toggle("scrolled", window.scrollY > 8);
    window.addEventListener("scroll", update, { passive: true });
    update();
  }

  function setupReleaseLinks() {
    // The static download links point at /releases/latest. Keep them working
    // even when the API is unavailable or rate-limited.
    fetch("https://api.github.com/repos/XiaoFiOvO/LSPGuard/releases/latest", {
      headers: { Accept: "application/vnd.github+json" },
    })
      .then((response) => (response.ok ? response.json() : null))
      .then((release) => {
        if (!release) return;
        const asset = (release.assets || []).find(
          (item) => item && typeof item.name === "string" && item.name.endsWith(".apk")
        );
        const href = asset ? asset.browser_download_url : release.html_url;
        if (!href) return;
        $$("[data-download-link]").forEach((link) => {
          link.setAttribute("href", href);
        });
      })
      .catch(() => {
        /* static links remain */
      });
  }

  function init() {
    applyTheme(initialTheme(), false);

    const themeToggle = $("#theme-toggle");
    if (themeToggle) {
      themeToggle.addEventListener("click", () => {
        applyTheme(document.documentElement.dataset.theme === "light" ? "dark" : "light");
      });
    }

    const langSelect = $("#lang-select");
    if (langSelect) {
      langSelect.addEventListener("change", (event) => {
        setLanguage(event.target.value);
      });
    }

    setupMenu();
    setupReveal();
    setupFaq();
    setupScrollHeader();
    setupReleaseLinks();

    const lang = initialLang();
    if (langSelect) langSelect.value = lang;
    setLanguage(lang, { persist: false, updateUrl: false });
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})();
