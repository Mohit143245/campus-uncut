/* =========================================================
   UniLens — Frontend Script
   Stack: HTML + CSS + Vanilla JavaScript
   Backend: Spring Boot + Neo4j
   API: auto-detects localhost:8080 locally, or same-origin /api on Vercel
   ========================================================= */

"use strict";

const IS_LOCAL_HOST = (
  window.location.hostname === "localhost" ||
  window.location.hostname === "127.0.0.1" ||
  window.location.hostname === "" ||
  window.location.protocol === "file:"
);
const API_ORIGIN = window.UNILENS_API_ORIGIN || (IS_LOCAL_HOST ? "http://localhost:8080" : window.location.origin);
const API_BASE = `${API_ORIGIN}/api/colleges`;
const API_GRAPH_BASE = `${API_ORIGIN}/api/graph`;
const API_AI_BASE = `${API_ORIGIN}/api/ai`;
const API_AUTH_BASE = `${API_ORIGIN}/api/auth`;
const REVIEW_API = `${API_ORIGIN}/api/reviews`;
const PAGE_SIZE = 18;
const COMPARE_PINS_KEY = "unilens_compare_pins_v1";
const THEME_KEY = "unilens_theme_v1";
const AUTH_TOKEN_KEY = "unilens_auth_token_v1";
const AUTH_USER_KEY = "unilens_auth_user_v1";

/* Restrained editorial avatar tones (deep, composed, high-contrast) */
const AVATAR_GRADIENTS = [
  "linear-gradient(135deg, #1e1b4b, #4338ca)",
  "linear-gradient(135deg, #18181b, #3f3f46)",
  "linear-gradient(135deg, #3b0764, #86198f)",
  "linear-gradient(135deg, #0c4a6e, #0e7490)",
  "linear-gradient(135deg, #064e3b, #0f766e)",
  "linear-gradient(135deg, #4c1d95, #6d28d9)",
  "linear-gradient(135deg, #881337, #be185d)",
  "linear-gradient(135deg, #1e293b, #334155)"
];

const RATING_LABELS = {
  overall: "Overall",
  placements: "Placements",
  labs_practical: "Labs & Practical",
  faculty: "Faculty",
  student_support: "Student Support",
  infrastructure: "Infrastructure"
};

const ICONS = {
  moon: `<svg class="icon-svg icon-svg-sm" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M12 3a6 6 0 0 0 9 9 9 9 0 1 1-9-9Z"/></svg>`,
  sun: `<svg class="icon-svg icon-svg-sm" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><circle cx="12" cy="12" r="4"/><path d="M12 2v2"/><path d="M12 20v2"/><path d="m4.93 4.93 1.41 1.41"/><path d="m17.66 17.66 1.41 1.41"/><path d="M2 12h2"/><path d="M20 12h2"/><path d="m6.34 17.66-1.41 1.41"/><path d="m19.07 4.93-1.41 1.41"/></svg>`,
  plug: `<svg class="icon-svg icon-svg-lg" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M12 22v-5"/><path d="M9 8V2"/><path d="M15 8V2"/><path d="M18 8v5a4 4 0 0 1-4 4h-4a4 4 0 0 1-4-4V8Z"/></svg>`,
  search: `<svg class="icon-svg icon-svg-lg" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><circle cx="11" cy="11" r="8"/><path d="m21 21-4.3-4.3"/></svg>`,
  compass: `<svg class="icon-svg icon-svg-lg" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><circle cx="12" cy="12" r="10"/><polygon points="16.24 7.76 14.12 14.12 7.76 16.24 9.88 9.88 16.24 7.76"/></svg>`,
  chart: `<svg class="icon-svg icon-svg-lg" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M3 3v18h18"/><path d="m19 9-5 5-4-4-3 3"/></svg>`,
  mapPin: `<svg class="icon-svg icon-svg-sm" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M20 10c0 6-8 12-8 12s-8-6-8-12a8 8 0 0 1 16 0Z"/><circle cx="12" cy="10" r="3"/></svg>`,
  copy: `<svg class="icon-svg icon-svg-sm" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><rect width="14" height="14" x="8" y="8" rx="2"/><path d="M4 16c-1.1 0-2-.9-2-2V4c0-1.1.9-2 2-2h10c1.1 0 2 .9 2 2"/></svg>`,
  spark: `<svg class="icon-svg icon-svg-sm" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M12 3l1.9 5.8a2 2 0 0 0 1.3 1.3L21 12l-5.8 1.9a2 2 0 0 0-1.3 1.3L12 21l-1.9-5.8a2 2 0 0 0-1.3-1.3L3 12l5.8-1.9a2 2 0 0 0 1.3-1.3L12 3z"/></svg>`,
  msg: `<svg class="icon-svg icon-svg-lg" viewBox="0 0 24 24" fill="none" stroke="currentColor" aria-hidden="true"><path d="M7.9 20A9 9 0 1 0 4 16.1L2 22Z"/></svg>`
};

/* =========================================================
   THEME, SPOTLIGHT, SCROLL REVEAL, TOAST & CONFETTI
   ========================================================= */

function initTheme() {
  const saved = localStorage.getItem(THEME_KEY) || "light";
  applyTheme(saved);

  const toggle = document.getElementById("themeToggle");
  if (!toggle) return;

  toggle.addEventListener("click", () => {
    const current = document.documentElement.getAttribute("data-theme") === "midnight"
      ? "midnight"
      : "light";
    const next = current === "light" ? "midnight" : "light";
    applyTheme(next);
    localStorage.setItem(THEME_KEY, next);
    showToast(next === "midnight" ? "Obsidian dark mode enabled" : "Gallery light mode enabled");
  });
}

function applyTheme(theme) {
  if (theme === "midnight") {
    document.documentElement.setAttribute("data-theme", "midnight");
  } else {
    document.documentElement.removeAttribute("data-theme");
  }
  const toggle = document.getElementById("themeToggle");
  if (toggle) {
    toggle.innerHTML = theme === "midnight" ? ICONS.sun : ICONS.moon;
    toggle.title = theme === "midnight" ? "Switch to light mode" : "Switch to dark mode";
  }
}

function initSpotlightCards() {
  document.addEventListener("pointermove", event => {
    const card = event.target.closest?.(".glass-card");
    if (!card) return;
    const rect = card.getBoundingClientRect();
    card.style.setProperty("--mx", `${event.clientX - rect.left}px`);
    card.style.setProperty("--my", `${event.clientY - rect.top}px`);
  });
}

function initScrollReveals() {
  const elements = document.querySelectorAll(".reveal");
  if (!elements.length) return;

  if (!("IntersectionObserver" in window)) {
    elements.forEach(el => el.classList.add("is-visible"));
    return;
  }

  const observer = new IntersectionObserver(
    entries => {
      entries.forEach(entry => {
        if (entry.isIntersecting) {
          entry.target.classList.add("is-visible");
          observer.unobserve(entry.target);
        }
      });
    },
    { threshold: 0.01, rootMargin: "0px 0px 80px 0px" }
  );

  elements.forEach(el => {
    const rect = el.getBoundingClientRect();
    if (rect.top < window.innerHeight + 80) {
      el.classList.add("is-visible");
    } else {
      observer.observe(el);
    }
  });
}

let toastTimer;
function showToast(message) {
  let toast = document.getElementById("unilens-toast");
  if (!toast) {
    toast = document.createElement("div");
    toast.id = "unilens-toast";
    toast.className = "toast";
    toast.setAttribute("role", "status");
    toast.setAttribute("aria-live", "polite");
    document.body.appendChild(toast);
  }
  toast.textContent = message;
  toast.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => {
    toast.classList.remove("show");
  }, 2400);
}

function launchConfetti() {
  const colors = ["#4f46e5", "#8b5cf6", "#ec4899", "#f97316", "#06b6d4", "#111118"];
  for (let i = 0; i < 36; i++) {
    const piece = document.createElement("span");
    piece.className = "confetti-piece";
    piece.style.left = `${15 + Math.random() * 70}vw`;
    piece.style.top = `${15 + Math.random() * 15}vh`;
    piece.style.background = colors[i % colors.length];
    piece.style.setProperty("--tx", `${(Math.random() - 0.5) * 240}px`);
    piece.style.setProperty("--ty", `${320 + Math.random() * 380}px`);
    piece.style.animationDelay = `${Math.random() * 0.25}s`;
    document.body.appendChild(piece);
    setTimeout(() => piece.remove(), 2200);
  }
}

/* =========================================================
   COMPARE PIN STORE (LOCALSTORAGE)
   ========================================================= */

function getComparePins() {
  try {
    const parsed = JSON.parse(localStorage.getItem(COMPARE_PINS_KEY) || "[]");
    return Array.isArray(parsed) ? parsed.slice(0, 2) : [];
  } catch {
    return [];
  }
}

function saveComparePins(pins) {
  try {
    localStorage.setItem(COMPARE_PINS_KEY, JSON.stringify(pins.slice(0, 2)));
  } catch {
    // Ignore storage quota errors
  }
  updateCompareNavBadge();
}

function isPinned(aisheCode) {
  if (!aisheCode) return false;
  return getComparePins().some(item => String(item.aisheCode) === String(aisheCode));
}

function toggleComparePin(college) {
  const code = String(college.aisheCode || "");
  if (!code) {
    showToast("This record has no AISHE code to compare.");
    return false;
  }

  let pins = getComparePins();
  const exists = pins.some(item => String(item.aisheCode) === code);

  if (exists) {
    pins = pins.filter(item => String(item.aisheCode) !== code);
    saveComparePins(pins);
    showToast(`Removed from Compare (${pins.length}/2)`);
    return false;
  }

  pins = pins.length >= 2 ? [pins[1], college] : [...pins, college];
  saveComparePins(pins);
  showToast(
    pins.length === 2
      ? "Two colleges pinned. Ready to compare."
      : `Pinned for comparison (${pins.length}/2)`
  );
  return true;
}

function updateCompareNavBadge() {
  const pins = getComparePins();
  const badge = document.getElementById("compareNavCount");
  if (badge) {
    badge.textContent = String(pins.length);
    badge.style.display = pins.length > 0 ? "inline-grid" : "none";
  }

  const banner = document.getElementById("pinnedCompareBanner");
  if (banner) {
    if (pins.length > 0) {
      banner.style.display = "inline-flex";
      banner.textContent =
        pins.length === 2
          ? "2 colleges pinned — Open Compare →"
          : `${pins.length} pinned — Add 1 more to compare →`;
    } else {
      banner.style.display = "none";
    }
  }
}

/* =========================================================
   SHARED HELPERS
   ========================================================= */

async function apiGet(url) {
  const response = await fetch(url);
  if (!response.ok) {
    throw new Error(`API request failed: HTTP ${response.status}`);
  }
  return response.json();
}

async function fetchApprovedRatings(aisheCode) {
  if (!aisheCode) return {};
  try {
    const data = await apiGet(`${API_BASE}/${encodeURIComponent(aisheCode)}/ratings`);
    return data && typeof data === "object" ? data : {};
  } catch {
    return {};
  }
}

function escapeHTML(value) {
  return String(value ?? "").replace(/[&<>"']/g, ch => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#039;"
  })[ch]);
}

function getCollegeLocation(college) {
  const cleanPart = v => {
    const s = String(v ?? "").trim();
    return s && !["null", "undefined", "nan", "none"].includes(s.toLowerCase()) ? s : "";
  };
  const dist = cleanPart(college.district);
  const state = cleanPart(college.state);
  const fallback = cleanPart(college.collegeLocation || college.location);
  const parts = [dist, state].filter(Boolean);
  if (parts.length) return parts.join(", ");
  if (fallback) return fallback;
  return cleanPart(college.locationType) || "India";
}

function getCollegeGradient(name) {
  const str = String(name || "UniLens");
  let hash = 0;
  for (let i = 0; i < str.length; i++) {
    hash = (hash * 31 + str.charCodeAt(i)) >>> 0;
  }
  return AVATAR_GRADIENTS[hash % AVATAR_GRADIENTS.length];
}

function getCollegeInitials(name) {
  const stopWords = new Set(["of", "the", "and", "for", "in", "at", "a", "an"]);
  const words = String(name || "UL")
    .replace(/[^\w\s]/g, " ")
    .split(/\s+/)
    .filter(w => w && !stopWords.has(w.toLowerCase()));
  if (!words.length) return "UL";
  if (words.length === 1) return words[0].slice(0, 2).toUpperCase();
  return (words[0][0] + words[1][0]).toUpperCase();
}

function createCollegeUrl(college) {
  const params = new URLSearchParams();
  if (college.aisheCode) params.set("id", college.aisheCode);
  if (college.name) params.set("name", college.name);
  return `college.html?${params.toString()}`;
}

function createSafeWebsiteUrl(website) {
  if (!website) return null;
  let safe = String(website).trim();
  if (!safe) return null;
  if (!/^https?:\/\//i.test(safe)) {
    safe = `https://${safe}`;
  }
  try {
    const parsed = new URL(safe);
    if (["http:", "https:"].includes(parsed.protocol)) {
      return parsed.href;
    }
  } catch {
    return null;
  }
  return null;
}

function showStateCard(container, iconSvg, heading, message, actionEl = null) {
  if (!container) return;
  container.replaceChildren();

  const wrap = document.createElement("div");
  wrap.className = "state-card";

  const icon = document.createElement("div");
  icon.className = "state-icon-ring";
  icon.innerHTML = iconSvg;

  const title = document.createElement("h3");
  title.textContent = heading;

  const body = document.createElement("p");
  body.textContent = message;

  wrap.append(icon, title, body);
  if (actionEl) wrap.appendChild(actionEl);
  container.appendChild(wrap);
}

function renderSkeletonCards(container, count = 6) {
  if (!container) return;
  container.replaceChildren();
  for (let i = 0; i < count; i++) {
    const card = document.createElement("div");
    card.className = "skeleton-card";
    card.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:center;">
        <div class="skel skel-avatar"></div>
        <div class="skel" style="width:32px;height:32px;border-radius:50%;"></div>
      </div>
      <div class="skel skel-title"></div>
      <div class="skel skel-line"></div>
      <div class="skel skel-line-lg"></div>
      <div class="skel skel-btn"></div>
    `;
    container.appendChild(card);
  }
}

function animateCountUp(el, target) {
  if (!el || !Number.isFinite(target)) return;
  const duration = 1000;
  const startTime = performance.now();

  function tick(now) {
    const progress = Math.min((now - startTime) / duration, 1);
    const eased = 1 - Math.pow(1 - progress, 3);
    el.textContent = Math.round(eased * target).toLocaleString("en-IN");
    if (progress < 1) requestAnimationFrame(tick);
  }
  requestAnimationFrame(tick);
}

function createCollegeCard(college, index = 0) {
  const card = document.createElement("article");
  card.className = "glass-card college-card";
  card.style.animationDelay = `${Math.min(index * 40, 360)}ms`;

  const top = document.createElement("div");
  top.className = "college-card-top";

  const avatar = document.createElement("div");
  avatar.className = "college-avatar";
  avatar.style.background = getCollegeGradient(college.name);
  avatar.textContent = getCollegeInitials(college.name);

  const pinBtn = document.createElement("button");
  pinBtn.type = "button";
  pinBtn.className = "pin-compare-btn";
  const pinned = isPinned(college.aisheCode);
  if (pinned) pinBtn.classList.add("pinned");
  pinBtn.textContent = pinned ? "✓" : "+";
  pinBtn.title = pinned ? "Remove from Compare" : "Pin to Compare";
  pinBtn.setAttribute("aria-label", pinBtn.title);
  pinBtn.dataset.aishe = String(college.aisheCode || "");

  pinBtn.addEventListener("click", () => {
    toggleComparePin(college);
    syncAllPinButtons();
  });

  top.append(avatar, pinBtn);

  const title = document.createElement("h3");
  title.textContent = college.name || "Unnamed college";

  const loc = document.createElement("p");
  loc.className = "college-loc";
  loc.innerHTML = `${ICONS.mapPin}<span>${escapeHTML(getCollegeLocation(college))}</span>`;

  const tags = document.createElement("div");
  tags.className = "tags";

  const isUni = college.institutionType === "University" || college.collegeType === "University";
  if (isUni) {
    const u = document.createElement("span");
    u.className = "tag tag-accent";
    u.textContent = "University";
    tags.appendChild(u);
  } else if (college.collegeType) {
    const t = document.createElement("span");
    t.className = "tag";
    t.textContent = college.collegeType;
    tags.appendChild(t);
  }
  if (college.management) {
    const m = document.createElement("span");
    m.className = "tag";
    m.textContent = college.management;
    tags.appendChild(m);
  }
  if (college.establishedYear) {
    const y = document.createElement("span");
    y.className = "tag mono";
    y.textContent = `Est. ${college.establishedYear}`;
    tags.appendChild(y);
  }

  card.append(top, title, loc);
  if (tags.children.length) card.appendChild(tags);

  if (college.universityName) {
    const uni = document.createElement("p");
    uni.className = "college-uni";
    uni.textContent = `Affiliated: ${college.universityName}`;
    card.appendChild(uni);
  }

  const actions = document.createElement("div");
  actions.className = "college-card-actions";

  const detailBtn = document.createElement("a");
  detailBtn.href = createCollegeUrl(college);
  detailBtn.className = "btn btn-secondary small-btn";
  detailBtn.textContent = "View Profile →";

  actions.appendChild(detailBtn);
  card.appendChild(actions);

  return card;
}

function syncAllPinButtons() {
  document.querySelectorAll(".pin-compare-btn[data-aishe]").forEach(btn => {
    const active = isPinned(btn.dataset.aishe);
    btn.classList.toggle("pinned", active);
    btn.textContent = active ? "✓" : "+";
    btn.title = active ? "Remove from Compare" : "Pin to Compare";
  });
}

function createPager(container, currentPage, totalPages, onPageChange) {
  if (!container) return;
  container.replaceChildren();
  if (totalPages <= 1) return;

  const wrapper = document.createElement("div");
  wrapper.className = "pager-wrap";

  const prev = document.createElement("button");
  prev.type = "button";
  prev.className = "btn btn-secondary small-btn";
  prev.textContent = "← Previous";
  prev.disabled = currentPage <= 0;
  prev.addEventListener("click", () => {
    onPageChange(currentPage - 1);
    document.getElementById("smart-search")?.scrollIntoView({ behavior: "smooth" });
  });

  const label = document.createElement("span");
  label.className = "pager-pill mono";
  label.textContent = `Page ${currentPage + 1} / ${totalPages}`;

  const next = document.createElement("button");
  next.type = "button";
  next.className = "btn btn-secondary small-btn";
  next.textContent = "Next →";
  next.disabled = currentPage >= totalPages - 1;
  next.addEventListener("click", () => {
    onPageChange(currentPage + 1);
    document.getElementById("smart-search")?.scrollIntoView({ behavior: "smooth" });
  });

  wrapper.append(prev, label, next);
  container.appendChild(wrapper);
}

function getOrCreatePager(grid) {
  let pager = document.getElementById("unilens-pagination");
  if (!pager) {
    pager = document.createElement("div");
    pager.id = "unilens-pagination";
    if (grid?.parentElement) {
      grid.insertAdjacentElement("afterend", pager);
    }
  }
  return pager;
}

function getPageUrl(query, page, size = PAGE_SIZE, type = "all") {
  const trimmed = query.trim();
  const url = new URL(trimmed ? `${API_BASE}/search/page` : `${API_BASE}/page`);
  if (trimmed) url.searchParams.set("name", trimmed);
  url.searchParams.set("page", page);
  url.searchParams.set("size", size);
  if (type && type !== "all") url.searchParams.set("type", type);
  return url;
}

/* =========================================================
   HERO TYPING ANIMATION
   ========================================================= */

function initHeroTyping() {
  const el = document.getElementById("heroTypingText");
  if (!el) return;

  const phrases = [
    "Punjab engineering",
    "Chandigarh university",
    "Govt college in Delhi",
    "Thapar Patiala",
    "Science in Mohali"
  ];

  let phraseIdx = 0;
  let charIdx = 0;
  let deleting = false;

  function step() {
    const current = phrases[phraseIdx];
    if (!deleting) {
      charIdx++;
      el.textContent = current.slice(0, charIdx);
      if (charIdx === current.length) {
        deleting = true;
        setTimeout(step, 1800);
        return;
      }
      setTimeout(step, 50);
    } else {
      charIdx--;
      el.textContent = current.slice(0, charIdx);
      if (charIdx === 0) {
        deleting = false;
        phraseIdx = (phraseIdx + 1) % phrases.length;
        setTimeout(step, 340);
        return;
      }
      setTimeout(step, 24);
    }
  }

  setTimeout(step, 1000);
}

/* =========================================================
   HOME PAGE — SMART SEARCH, AUTOCOMPLETE & STATE FILTERS
   ========================================================= */

async function initHomePage() {
  const grid = document.getElementById("searchResultsGrid");
  const input = document.getElementById("smartSearchInput");
  const button = document.getElementById("smartSearchBtn");
  const filterChips = document.querySelectorAll(".filter-chip");
  const countText = document.getElementById("resultsCountText");
  const dropdown = document.getElementById("aiSuggestDropdown");
  const liveCountEl = document.getElementById("liveCollegeCount");
  const liveUniEl = document.getElementById("liveUniversityCount");
  const liveAffEl = document.getElementById("liveAffiliationCount");

  if (!grid) return;

  initHeroTyping();

  apiGet(`${API_GRAPH_BASE}/overview`)
    .then(stats => {
      if (liveCountEl && Number.isFinite(Number(stats.colleges))) {
        animateCountUp(liveCountEl, Number(stats.colleges));
      }
      if (liveUniEl && Number.isFinite(Number(stats.universities))) {
        animateCountUp(liveUniEl, Number(stats.universities));
      }
      if (liveAffEl && Number.isFinite(Number(stats.affiliations))) {
        animateCountUp(liveAffEl, Number(stats.affiliations));
      }
    })
    .catch(() => {
      apiGet(`${API_BASE}/count`)
        .then(count => {
          if (liveCountEl && Number.isFinite(Number(count))) {
            animateCountUp(liveCountEl, Number(count));
          }
        })
        .catch(() => {
          if (liveCountEl) liveCountEl.textContent = "AISHE";
        });
    });

  const pager = getOrCreatePager(grid);

  let currentPage = 0;
  let currentQuery = "";
  let currentTypeFilter = "all";
  let activeStateFilter = null;
  let requestNumber = 0;
  let suggestRequestId = 0;
  let suggestTimer;

  function hideDropdown() {
    if (!dropdown) return;
    dropdown.classList.remove("open");
    dropdown.replaceChildren();
  }

  async function renderLiveSuggestions(query) {
    if (!dropdown) return;
    const trimmed = query.trim();
    if (trimmed.length < 2) {
      hideDropdown();
      return;
    }

    const thisReq = ++suggestRequestId;
    dropdown.replaceChildren();

    const header = document.createElement("div");
    header.className = "suggest-header";
    header.innerHTML = `<span class="ai-mini-orb" style="width:14px;height:14px;"></span><span>Live suggestions &middot; "${escapeHTML(trimmed)}"</span>`;
    dropdown.appendChild(header);

    const loadingRow = document.createElement("p");
    loadingRow.className = "text-muted";
    loadingRow.style.padding = "10px 12px";
    loadingRow.style.fontSize = "0.86rem";
    loadingRow.textContent = "Searching verified directory...";
    dropdown.appendChild(loadingRow);
    dropdown.classList.add("open");

    try {
      const url = new URL(`${API_BASE}/search/page`);
      url.searchParams.set("name", trimmed);
      url.searchParams.set("page", "0");
      url.searchParams.set("size", "6");
      const result = await apiGet(url);
      if (thisReq !== suggestRequestId) return;

      const items = result.content || [];
      dropdown.replaceChildren(header);

      if (items.length === 0) {
        const empty = document.createElement("p");
        empty.className = "text-muted";
        empty.style.padding = "10px 12px";
        empty.style.fontSize = "0.86rem";
        empty.textContent = "No direct name match — try the AI Match Engine below.";
        dropdown.appendChild(empty);
      } else {
        items.forEach(college => {
          const item = document.createElement("a");
          item.className = "suggest-item";
          item.href = createCollegeUrl(college);

          const main = document.createElement("div");
          main.className = "suggest-item-main";

          const title = document.createElement("span");
          title.className = "suggest-item-title";
          title.textContent = college.name || "Unnamed college";

          const sub = document.createElement("span");
          sub.className = "suggest-item-sub";
          sub.textContent = `${getCollegeLocation(college)}${college.collegeType ? ` · ${college.collegeType}` : ""}`;

          main.append(title, sub);

          const arrow = document.createElement("span");
          arrow.className = "tag";
          arrow.textContent = "View";

          item.append(main, arrow);
          dropdown.appendChild(item);
        });
      }

      const aiAction = document.createElement("a");
      aiAction.className = "suggest-item suggest-ai-action";
      aiAction.href = `match.html?q=${encodeURIComponent(trimmed)}`;
      aiAction.innerHTML = `
        <div class="suggest-item-main">
          <span class="suggest-item-title" style="display:flex;align-items:center;gap:6px;">${ICONS.spark}<span>Run AI Match for "${escapeHTML(trimmed)}"</span></span>
          <span class="suggest-item-sub">Score keyword, location, and affiliation fit</span>
        </div>
        <span class="tag tag-accent">Open &rarr;</span>
      `;
      dropdown.appendChild(aiAction);
    } catch {
      if (thisReq !== suggestRequestId) return;
      hideDropdown();
    }
  }

  function renderOfflineState() {
    const actions = document.createElement("div");
    actions.style.display = "flex";
    actions.style.gap = "10px";
    actions.style.flexWrap = "wrap";
    actions.style.justifyContent = "center";

    const retry = document.createElement("button");
    retry.type = "button";
    retry.className = "btn btn-primary small-btn";
    retry.textContent = "Retry Connection";
    retry.addEventListener("click", () => {
      if (activeStateFilter) loadByState(activeStateFilter);
      else loadColleges(currentQuery, currentPage);
    });

    const aiBtn = document.createElement("a");
    aiBtn.href = "match.html";
    aiBtn.className = "btn btn-secondary small-btn";
    aiBtn.textContent = "Open AI Match";

    actions.append(retry, aiBtn);

    showStateCard(
      grid,
      ICONS.plug,
      "Backend not reachable",
      IS_LOCAL_HOST
        ? "Start Neo4j and your Spring Boot server on http://localhost:8080, then retry to load live AISHE records."
        : "The UniLens backend service is waking up or unavailable right now. Please retry in a few seconds.",
      actions
    );
    if (countText) countText.textContent = IS_LOCAL_HOST ? "Awaiting backend (localhost:8080)" : "Awaiting live backend";
  }

  async function loadColleges(query = currentQuery, page = 0, type = currentTypeFilter) {
    activeStateFilter = null;
    currentQuery = query.trim();
    currentPage = Math.max(0, page);
    currentTypeFilter = type || "all";
    const thisRequest = ++requestNumber;

    renderSkeletonCards(grid, 6);
    pager.replaceChildren();
    if (countText) countText.textContent = "Querying directory...";

    try {
      const result = await apiGet(getPageUrl(currentQuery, currentPage, PAGE_SIZE, currentTypeFilter));
      if (thisRequest !== requestNumber) return;

      const colleges = result.content || [];
      const total = result.totalElements ?? colleges.length;

      const labelType = currentTypeFilter === "university"
        ? "universities"
        : currentTypeFilter === "college"
          ? "colleges"
          : "colleges & universities";

      if (countText) {
        countText.textContent = currentQuery
          ? `${total.toLocaleString("en-IN")} matches for "${currentQuery}"`
          : `Showing ${colleges.length} of ${total.toLocaleString("en-IN")} verified ${labelType}`;
      }

      grid.replaceChildren();

      if (colleges.length === 0) {
        const cta = document.createElement("a");
        cta.href = `match.html?q=${encodeURIComponent(currentQuery)}`;
        cta.className = "btn btn-ai small-btn";
        cta.textContent = "Try AI Match instead";
        showStateCard(
          grid,
          ICONS.search,
          "No exact matches found",
          `No college matched "${currentQuery}". Try a shorter keyword, a city name, or launch AI Match.`,
          cta
        );
      } else {
        colleges.forEach((college, i) => grid.appendChild(createCollegeCard(college, i)));
      }

      createPager(
        pager,
        result.number ?? currentPage,
        result.totalPages ?? 0,
        nextPage => loadColleges(currentQuery, nextPage, currentTypeFilter)
      );
    } catch (error) {
      console.error("UniLens college API error:", error);
      if (thisRequest === requestNumber) renderOfflineState();
    }
  }

  async function loadByState(stateName) {
    activeStateFilter = stateName;
    const thisRequest = ++requestNumber;
    renderSkeletonCards(grid, 6);
    pager.replaceChildren();
    if (countText) countText.textContent = `Filtering by ${stateName}...`;

    try {
      const url = new URL(`${API_BASE}/state`);
      url.searchParams.set("state", stateName);
      const list = await apiGet(url);
      if (thisRequest !== requestNumber) return;

      const colleges = Array.isArray(list) ? list : [];
      const displayList = colleges.slice(0, PAGE_SIZE * 2);

      if (countText) {
        countText.textContent = colleges.length > displayList.length
          ? `Showing ${displayList.length} of ${colleges.length.toLocaleString("en-IN")} records in ${stateName}`
          : `${colleges.length.toLocaleString("en-IN")} records in ${stateName}`;
      }

      grid.replaceChildren();
      if (displayList.length === 0) {
        showStateCard(
          grid,
          ICONS.compass,
          `No records in ${stateName}`,
          "Switch back to All Colleges or search by institution name."
        );
      } else {
        displayList.forEach((college, i) => grid.appendChild(createCollegeCard(college, i)));
      }
    } catch (error) {
      console.error("UniLens state filter error:", error);
      if (thisRequest === requestNumber) renderOfflineState();
    }
  }

  function runSearch() {
    hideDropdown();
    filterChips.forEach(chip => chip.classList.toggle("active", chip.dataset.filter === "all"));
    loadColleges(input?.value || "", 0);
  }

  button?.addEventListener("click", runSearch);

  input?.addEventListener("keydown", event => {
    if (event.key === "Enter") {
      event.preventDefault();
      runSearch();
    } else if (event.key === "Escape") {
      hideDropdown();
    }
  });

  input?.addEventListener("input", () => {
    clearTimeout(suggestTimer);
    suggestTimer = setTimeout(() => renderLiveSuggestions(input.value), 220);
  });

  document.addEventListener("click", event => {
    if (dropdown && input && !dropdown.contains(event.target) && !input.contains(event.target)) {
      hideDropdown();
    }
  });

  filterChips.forEach(chip => {
    chip.addEventListener("click", () => {
      filterChips.forEach(item => item.classList.remove("active"));
      chip.classList.add("active");
      hideDropdown();

      const filter = chip.dataset.filter || "all";
      if (filter === "all") {
        loadColleges(input?.value || "", 0, "all");
      } else if (filter.startsWith("type:")) {
        loadColleges(input?.value || "", 0, filter.slice("type:".length));
      } else if (filter.startsWith("state:")) {
        loadByState(filter.slice("state:".length));
      } else {
        pager.replaceChildren();
        const isPlacements = filter === "placements";
        if (countText) {
          countText.textContent = isPlacements
            ? "Placement rankings awaiting approved evidence"
            : "Lab ratings awaiting approved evidence";
        }

        const actions = document.createElement("div");
        actions.style.display = "flex";
        actions.style.gap = "10px";
        actions.style.flexWrap = "wrap";
        actions.style.justifyContent = "center";

        const reviewBtn = document.createElement("a");
        reviewBtn.href = "review.html";
        reviewBtn.className = "btn btn-primary small-btn";
        reviewBtn.textContent = "Write First Review";

        const backBtn = document.createElement("button");
        backBtn.type = "button";
        backBtn.className = "btn btn-secondary small-btn";
        backBtn.textContent = "View All Colleges";
        backBtn.addEventListener("click", () => {
          filterChips.forEach(c => c.classList.toggle("active", c.dataset.filter === "all"));
          loadColleges("", 0);
        });

        actions.append(reviewBtn, backBtn);

        showStateCard(
          grid,
          ICONS.chart,
          isPlacements ? "No approved placement ratings yet" : "No approved lab ratings yet",
          isPlacements
            ? "UniLens never publishes unverified placement claims. Submit a moderated review to build real student evidence."
            : "Lab and infrastructure scores populate strictly from approved student reviews.",
          actions
        );
      }
    });
  });

  updateCompareNavBadge();
  await loadColleges("", 0);
}

/* =========================================================
   COLLEGE DETAIL PAGE
   ========================================================= */

async function initCollegePage() {
  const container = document.getElementById("college-detail-container");
  if (!container) return;

  const params = new URLSearchParams(window.location.search);
  const id = params.get("id");
  const name = params.get("name");

  if (!id && !name) {
    const back = document.createElement("a");
    back.href = "index.html";
    back.className = "btn btn-primary small-btn";
    back.textContent = "Browse Directory";
    showStateCard(container, ICONS.compass, "No college selected", "Return to Explore and choose an institution to view its full record.", back);
    return;
  }

  container.innerHTML = `<div class="skeleton-card" style="padding:32px;"><div class="skel skel-title" style="width:55%;height:32px;"></div><div class="skel skel-line" style="width:35%;"></div><div class="skel skel-line-lg" style="height:120px;"></div></div>`;

  try {
    let college = null;
    if (id) {
      try {
        college = await apiGet(`${API_BASE}/${encodeURIComponent(id)}`);
      } catch {
        college = null;
      }
    }

    if (!college) {
      const searchName = name || id;
      const url = new URL(`${API_BASE}/search/page`);
      url.searchParams.set("name", searchName);
      url.searchParams.set("page", "0");
      url.searchParams.set("size", "100");
      const result = await apiGet(url);
      const colleges = result.content || [];
      college = id
        ? colleges.find(item => String(item.aisheCode) === String(id))
        : colleges.find(item => String(item.name || "").toLowerCase() === String(name || "").toLowerCase());
    }

    if (!college) {
      const back = document.createElement("a");
      back.href = "index.html";
      back.className = "btn btn-primary small-btn";
      back.textContent = "Back to Search";
      showStateCard(container, ICONS.search, "College not found", "We could not locate that AISHE record in Neo4j.", back);
      return;
    }

    const [approvedRatings, graphData] = await Promise.all([
      fetchApprovedRatings(college.aisheCode),
      apiGet(`${API_GRAPH_BASE}/college/${encodeURIComponent(college.aisheCode)}`).catch(() => null)
    ]);

    container.replaceChildren();

    const heroCard = document.createElement("article");
    heroCard.className = "glass-card premium-card detail-hero no-lift";

    const banner = document.createElement("div");
    banner.className = "detail-banner";
    banner.style.background = getCollegeGradient(college.name);

    const emblem = document.createElement("div");
    emblem.className = "detail-banner-emblem";
    emblem.textContent = getCollegeInitials(college.name);

    const rightBanner = document.createElement("div");
    if (college.aisheCode) {
      const copyBtn = document.createElement("button");
      copyBtn.type = "button";
      copyBtn.className = "copy-pill";
      copyBtn.innerHTML = `${ICONS.copy}<span>${escapeHTML(college.aisheCode)}</span>`;
      copyBtn.title = "Copy AISHE code";
      copyBtn.addEventListener("click", () => {
        navigator.clipboard?.writeText(String(college.aisheCode)).catch(() => {});
        showToast(`Copied ${college.aisheCode}`);
      });
      rightBanner.appendChild(copyBtn);
    }

    banner.append(emblem, rightBanner);

    const body = document.createElement("div");
    body.className = "detail-body";

    const badge = document.createElement("div");
    badge.className = "pill-badge pill-badge-fresh";
    badge.style.marginBottom = "12px";
    const isUniProfile = college.institutionType === "University" || college.collegeType === "University";
    badge.textContent = isUniProfile ? "Official AISHE University Record" : "Official AISHE College Record";

    const title = document.createElement("h1");
    title.style.fontSize = "clamp(1.75rem, 3.8vw, 2.55rem)";
    title.style.marginBottom = "8px";
    title.textContent = college.name || "Unnamed college";

    const location = document.createElement("p");
    location.className = "college-loc";
    location.style.fontSize = "0.98rem";
    location.innerHTML = `${ICONS.mapPin}<span>${escapeHTML(getCollegeLocation(college))}</span>`;

    const details = [
      ["AISHE Code", college.aisheCode],
      ["College Type", college.collegeType],
      ["Management", college.management],
      ["Established", college.establishedYear],
      ["Location Type", college.locationType],
      ["District", college.district],
      ["State", college.state],
      ["University", college.universityName],
      ["University Type", college.universityType],
      ["University Code", college.universityAisheCode]
    ].filter(([, value]) => value !== null && value !== undefined && String(value).trim() !== "");

    const detailGrid = document.createElement("div");
    detailGrid.className = "detail-meta-grid";

    details.forEach(([label, value]) => {
      const box = document.createElement("div");
      box.className = "stat-box";
      const key = document.createElement("span");
      key.className = "stat-label";
      key.textContent = label;
      const val = document.createElement("span");
      val.className = "stat-value";
      val.textContent = String(value);
      box.append(key, val);
      detailGrid.appendChild(box);
    });

    const actions = document.createElement("div");
    actions.style.display = "flex";
    actions.style.gap = "10px";
    actions.style.flexWrap = "wrap";
    actions.style.marginTop = "22px";

    const reviewParams = new URLSearchParams({
      collegeId: college.aisheCode || "",
      collegeName: college.name || ""
    });

    const reviewLink = document.createElement("a");
    reviewLink.href = `review.html?${reviewParams.toString()}`;
    reviewLink.className = "btn btn-primary";
    reviewLink.textContent = "Write a Review";

    const pinBtn = document.createElement("button");
    pinBtn.type = "button";
    pinBtn.className = "btn btn-secondary";
    const updatePinLabel = () => {
      pinBtn.textContent = isPinned(college.aisheCode) ? "Pinned to Compare" : "Add to Compare";
    };
    updatePinLabel();
    pinBtn.addEventListener("click", () => {
      toggleComparePin(college);
      updatePinLabel();
    });

    const aiLink = document.createElement("a");
    aiLink.href = `match.html?q=${encodeURIComponent([college.district, college.state, college.collegeType].filter(Boolean).join(" "))}`;
    aiLink.className = "btn btn-ai";
    aiLink.textContent = "Find Similar";

    const dirQuery = [college.name, college.district, college.state].filter(Boolean).join(", ");
    const directionsLink = document.createElement("a");
    directionsLink.href = `https://www.google.com/maps/dir/?api=1&destination=${encodeURIComponent(dirQuery)}`;
    directionsLink.target = "_blank";
    directionsLink.rel = "noopener noreferrer";
    directionsLink.className = "btn btn-secondary";
    directionsLink.innerHTML = `${ICONS.mapPin}<span>Get Directions ↗</span>`;

    actions.append(reviewLink, pinBtn, directionsLink, aiLink);

    const safeWeb = createSafeWebsiteUrl(college.website);
    if (safeWeb) {
      const webLink = document.createElement("a");
      webLink.href = safeWeb;
      webLink.target = "_blank";
      webLink.rel = "noopener noreferrer";
      webLink.className = "btn btn-ghost";
      webLink.textContent = "Official Website ↗";
      actions.appendChild(webLink);
    }

    body.append(badge, title, location, detailGrid, actions);
    heroCard.append(banner, body);
    container.appendChild(heroCard);

    const ratingsCard = document.createElement("section");
    ratingsCard.className = "glass-card no-lift";
    ratingsCard.style.marginTop = "20px";

    const ratingKeys = Object.keys(approvedRatings);
    if (ratingKeys.length > 0) {
      ratingsCard.innerHTML = `
        <div class="pill-badge pill-badge-fresh" style="margin-bottom:10px;">Approved Evidence</div>
        <h2 style="font-size:1.55rem;margin-bottom:6px;">Student Ratings</h2>
        <p class="text-muted" style="font-size:0.9rem;">Aggregated exclusively from approved reviews on a 1.0 – 5.0 scale.</p>
      `;
      const bars = document.createElement("div");
      bars.className = "ratings-bars";

      ratingKeys.forEach(key => {
        const val = Number(approvedRatings[key]);
        if (!Number.isFinite(val)) return;
        const pct = Math.max(0, Math.min(100, (val / 5) * 100));

        const row = document.createElement("div");
        row.className = "rating-bar-row";

        const label = document.createElement("span");
        label.className = "rating-bar-label";
        label.textContent = RATING_LABELS[key] || key.replace(/_/g, " ");

        const track = document.createElement("div");
        track.className = "rating-bar-track";

        const fill = document.createElement("div");
        fill.className = "rating-bar-fill";
        track.appendChild(fill);

        const score = document.createElement("span");
        score.className = "rating-bar-score";
        score.textContent = val.toFixed(1);

        row.append(label, track, score);
        bars.appendChild(row);

        requestAnimationFrame(() => setTimeout(() => { fill.style.width = `${pct}%`; }, 120));
      });

      ratingsCard.appendChild(bars);
    } else {
      const reviewCta = document.createElement("a");
      reviewCta.href = `review.html?${reviewParams.toString()}`;
      reviewCta.className = "btn btn-primary small-btn";
      reviewCta.textContent = "Submit First Review";

      showStateCard(
        ratingsCard,
        ICONS.msg,
        "No approved ratings yet",
        "UniLens never invents scores. Submissions for this college are either pending moderation or not yet contributed.",
        reviewCta
      );
      ratingsCard.style.border = "1px solid var(--border)";
      ratingsCard.style.background = "var(--surface)";
    }

    container.appendChild(ratingsCard);

    // Public Student Reviews posted specifically for THIS college (name only, ★ Agree stars)
    const collegeReviewsSection = document.createElement("section");
    collegeReviewsSection.className = "glass-card no-lift";
    collegeReviewsSection.style.marginTop = "20px";
    collegeReviewsSection.innerHTML = `
      <div style="display:flex;justify-content:space-between;align-items:flex-end;gap:12px;flex-wrap:wrap;margin-bottom:16px;">
        <div>
          <div class="pill-badge pill-badge-fresh" style="margin-bottom:8px;">Student Voices</div>
          <h2 style="font-size:1.45rem;margin-bottom:2px;">Reviews for <span class="serif-accent">this college</span></h2>
          <p class="text-muted" style="font-size:0.86rem;">Only student names are shown publicly &mdash; emails stay private.</p>
        </div>
        <a href="reviews.html?q=${encodeURIComponent(college.name || "")}" class="btn btn-secondary small-btn">All Reviews &rarr;</a>
      </div>
      <div id="collegeProfileReviewsList" class="reviews-feed-grid" style="grid-template-columns:1fr;"></div>
    `;
    container.appendChild(collegeReviewsSection);

    const listEl = collegeReviewsSection.querySelector("#collegeProfileReviewsList");
    try {
      const token = getAuthToken();
      const revRes = await fetch(
        `${REVIEW_API}/public?collegeAisheCode=${encodeURIComponent(college.aisheCode)}&sort=agreed`,
        { headers: token ? { Authorization: `Bearer ${token}` } : {} }
      );
      const revData = await revRes.json();
      const revs = Array.isArray(revData.reviews) ? revData.reviews : [];
      if (!revs.length) {
        const emptyCta = document.createElement("a");
        emptyCta.href = `review.html?${reviewParams.toString()}`;
        emptyCta.className = "btn btn-primary small-btn";
        emptyCta.textContent = "Write First Review";
        showStateCard(listEl, ICONS.msg, "No public student reviews yet", "Be the first student or alumnus to share an honest review for this college.", emptyCta);
      } else {
        revs.forEach(rv => listEl.appendChild(createPublicReviewCard(rv, { showCollegeLink: false })));
      }
    } catch {
      listEl.innerHTML = `<p class="text-muted" style="font-size:0.86rem;">Could not load student reviews right now.</p>`;
    }

    // Interactive Neo4j Relationship Graph
    if (graphData && graphData.university && (!graphData.isUniversityView || (graphData.peers && graphData.peers.length > 0))) {
      container.appendChild(buildNeo4jGraphCard(graphData));
    }
  } catch (error) {
    console.error("UniLens detail API error:", error);
    const back = document.createElement("a");
    back.href = "index.html";
    back.className = "btn btn-secondary small-btn";
    back.textContent = "Back to Explore";
    showStateCard(
      container,
      ICONS.plug,
      "Could not load college details",
      IS_LOCAL_HOST
        ? "Ensure Neo4j and the Spring Boot backend are running at http://localhost:8080, then refresh."
        : "The UniLens backend service could not be reached right now. Please refresh in a moment.",
      back
    );
  }
}

/* =========================================================
   COMPARE PAGE
   ========================================================= */

async function initComparePage() {
  const select1 = document.getElementById("col1-select");
  const select2 = document.getElementById("col2-select");
  const results = document.getElementById("compare-results");
  const placeholder = document.getElementById("compare-placeholder");
  const ratingsSection = document.getElementById("compare-ratings-section");

  if (!select1 || !select2 || !results) return;

  const selectedColleges = new Map();
  const controls = new Map();

  function buildSearchControl(select, label, index) {
    select.replaceChildren();
    select.style.display = "none";
    select.setAttribute("aria-hidden", "true");

    const origLabel = select.parentElement?.querySelector(`label[for="${select.id}"]`);
    if (origLabel) {
      origLabel.style.display = "none";
      origLabel.setAttribute("aria-hidden", "true");
    }

    const wrapper = document.createElement("div");
    wrapper.className = "form-group";
    wrapper.style.minWidth = "0";

    const searchLabel = document.createElement("label");
    searchLabel.textContent = label;
    searchLabel.htmlFor = `compare-search-${index}`;

    const input = document.createElement("input");
    input.id = `compare-search-${index}`;
    input.type = "search";
    input.className = "form-control";
    input.placeholder = "Search college name...";
    input.autocomplete = "off";
    input.setAttribute("aria-label", label);

    const selected = document.createElement("p");
    selected.className = "text-muted mono";
    selected.style.fontSize = "0.75rem";
    selected.style.marginTop = "2px";
    selected.textContent = "No college selected";

    const suggestions = document.createElement("div");
    suggestions.className = "compare-dropdown";
    suggestions.style.display = "none";

    wrapper.append(searchLabel, input, selected, suggestions);
    select.insertAdjacentElement("beforebegin", wrapper);

    let requestId = 0;
    let debounceTimer;

    function hideSuggestions() {
      suggestions.style.display = "none";
      suggestions.replaceChildren();
    }

    function showSuggestionMessage(message) {
      suggestions.replaceChildren();
      const msg = document.createElement("p");
      msg.className = "text-muted";
      msg.style.padding = "10px 12px";
      msg.style.fontSize = "0.85rem";
      msg.textContent = message;
      suggestions.appendChild(msg);
      suggestions.style.display = "block";
    }

    function chooseCollege(college, triggerRender = true) {
      const code = String(college.aisheCode ?? "");
      if (!code) {
        showSuggestionMessage("This record has no AISHE code and cannot be compared.");
        return;
      }

      selectedColleges.set(select, college);

      select.replaceChildren();
      const option = document.createElement("option");
      option.value = code;
      option.textContent = college.name || "Unnamed college";
      option.selected = true;
      select.appendChild(option);
      select.value = code;

      input.value = college.name || "Unnamed college";
      selected.textContent = `Selected: ${college.district || getCollegeLocation(college)}`;
      selected.style.color = "var(--ink)";

      hideSuggestions();
      if (triggerRender) renderComparison();
    }

    async function searchColleges(query) {
      const thisRequest = ++requestId;
      const trimmed = query.trim();
      if (trimmed.length < 2) {
        hideSuggestions();
        return;
      }

      showSuggestionMessage("Searching directory...");

      try {
        const url = new URL(`${API_BASE}/search/page`);
        url.searchParams.set("name", trimmed);
        url.searchParams.set("page", "0");
        url.searchParams.set("size", "10");
        const result = await apiGet(url);
        if (thisRequest !== requestId) return;

        const colleges = result.content || [];
        suggestions.replaceChildren();

        if (!colleges.length) {
          showSuggestionMessage("No colleges found. Try another name.");
          return;
        }

        colleges.forEach(college => {
          const btn = document.createElement("button");
          btn.type = "button";
          btn.className = "suggest-item";

          const main = document.createElement("div");
          main.className = "suggest-item-main";
          const t = document.createElement("span");
          t.className = "suggest-item-title";
          t.textContent = college.name || "Unnamed college";
          const s = document.createElement("span");
          s.className = "suggest-item-sub";
          s.textContent = `${college.district || college.state || "India"}${college.institutionType === "University" ? " · University" : ""}`;
          main.append(t, s);

          btn.appendChild(main);
          btn.addEventListener("click", () => chooseCollege(college));
          suggestions.appendChild(btn);
        });

        suggestions.style.display = "block";
      } catch (error) {
        console.error("UniLens comparison search error:", error);
        if (thisRequest === requestId) {
          showSuggestionMessage(
            IS_LOCAL_HOST
              ? "Backend offline. Start Spring Boot on localhost:8080."
              : "Backend waking up — please try searching again in a moment."
          );
        }
      }
    }

    input.addEventListener("input", () => {
      clearTimeout(debounceTimer);
      const current = selectedColleges.get(select);
      if (current && input.value.trim() !== current.name) {
        selectedColleges.delete(select);
        select.replaceChildren();
        selected.textContent = "No college selected";
        selected.style.color = "";
        renderComparison();
      }
      debounceTimer = setTimeout(() => searchColleges(input.value), 240);
    });

    input.addEventListener("focus", () => {
      if (input.value.trim().length >= 2 && !selectedColleges.has(select)) {
        searchColleges(input.value);
      }
    });

    input.addEventListener("keydown", event => {
      if (event.key === "Escape") hideSuggestions();
    });

    document.addEventListener("click", event => {
      if (!wrapper.contains(event.target)) hideSuggestions();
    });

    controls.set(select, { chooseCollege });
  }

  buildSearchControl(select1, "First College", 1);
  buildSearchControl(select2, "Second College", 2);

  function createComparisonCard(college, otherCollege, accentColor) {
    const card = document.createElement("article");
    card.className = "glass-card premium-card college-card";
    card.style.borderTop = `2px solid ${accentColor}`;

    const header = document.createElement("div");
    header.className = "college-card-top";

    const avatar = document.createElement("div");
    avatar.className = "college-avatar";
    avatar.style.background = getCollegeGradient(college.name);
    avatar.textContent = getCollegeInitials(college.name);

    const codeTag = document.createElement("span");
    codeTag.className = "tag mono";
    codeTag.textContent = college.aisheCode || "—";

    header.append(avatar, codeTag);

    const title = document.createElement("h3");
    title.style.fontSize = "1.24rem";
    title.textContent = college.name || "Unnamed college";

    const loc = document.createElement("p");
    loc.className = "college-loc";
    loc.innerHTML = `${ICONS.mapPin}<span>${escapeHTML(getCollegeLocation(college))}</span>`;

    const fields = [
      ["College Type", college.collegeType, otherCollege.collegeType],
      ["Management", college.management, otherCollege.management],
      ["Established", college.establishedYear, otherCollege.establishedYear],
      ["Location Type", college.locationType, otherCollege.locationType],
      ["University", college.universityName, otherCollege.universityName],
      ["University Type", college.universityType, otherCollege.universityType]
    ];

    const list = document.createElement("div");
    list.style.marginTop = "4px";

    fields.forEach(([fieldLabel, value, otherValue]) => {
      const row = document.createElement("div");
      row.className = "compare-field-row";

      const key = document.createElement("span");
      key.className = "text-muted";
      key.style.fontSize = "0.84rem";
      key.textContent = fieldLabel;

      const val = document.createElement("strong");
      val.style.textAlign = "right";
      val.style.fontSize = "0.86rem";
      val.style.fontWeight = "600";
      val.style.overflowWrap = "anywhere";
      val.textContent = value || "Not available";
      if (value && otherValue && String(value) !== String(otherValue)) {
        val.style.color = accentColor;
      }

      row.append(key, val);
      list.appendChild(row);
    });

    const actions = document.createElement("div");
    actions.className = "college-card-actions";
    const link = document.createElement("a");
    link.href = createCollegeUrl(college);
    link.className = "btn btn-secondary small-btn";
    link.textContent = "View Profile →";
    actions.appendChild(link);

    card.append(header, title, loc, list, actions);
    return card;
  }

  function updateEvidenceSections(first, second, r1, r2) {
    const sourceEl = document.getElementById("compare-source-summary");
    const officialEl = document.getElementById("compare-official-evidence");
    const categoryEl = document.getElementById("compare-category-details");
    const limitsEl = document.getElementById("compare-data-limitations");

    const r1Keys = Object.keys(r1);
    const r2Keys = Object.keys(r2);

    if (sourceEl) {
      sourceEl.innerHTML = `<p style="font-size:0.86rem;">Verified via <strong>AISHE Neo4j Directory</strong>. Approved rating categories: <strong>${r1Keys.length}</strong> (${escapeHTML(first.name)}) and <strong>${r2Keys.length}</strong> (${escapeHTML(second.name)}).</p>`;
    }

    if (officialEl) {
      officialEl.replaceChildren();
      [first, second].forEach(col => {
        const p = document.createElement("p");
        p.style.fontSize = "0.86rem";
        p.style.marginBottom = "6px";
        const web = createSafeWebsiteUrl(col.website);
        p.append(`${col.name}: `);
        if (web) {
          const a = document.createElement("a");
          a.href = web;
          a.target = "_blank";
          a.rel = "noopener noreferrer";
          a.style.color = "var(--accent)";
          a.style.fontWeight = "600";
          a.textContent = "Official website ↗";
          p.appendChild(a);
        } else {
          const span = document.createElement("span");
          span.className = "text-muted";
          span.textContent = "No link in directory.";
          p.appendChild(span);
        }
        officialEl.appendChild(p);
      });
    }

    if (categoryEl) {
      const allCats = [...new Set([...r1Keys, ...r2Keys])];
      categoryEl.textContent = allCats.length
        ? `Available approved categories: ${allCats.map(k => RATING_LABELS[k] || k).join(", ")}.`
        : "No approved ratings exist yet for either institution.";
    }

    if (limitsEl) {
      const missing = [];
      if (!r1Keys.length) missing.push(`${first.name} has no approved student ratings yet.`);
      if (!r2Keys.length) missing.push(`${second.name} has no approved student ratings yet.`);
      if (!first.establishedYear || !second.establishedYear) missing.push("Established year is absent for at least one record.");
      limitsEl.textContent = missing.length
        ? missing.join(" ")
        : "Directory metadata and approved ratings are available for both records.";
    }
  }

  async function renderComparison() {
    const first = selectedColleges.get(select1);
    const second = selectedColleges.get(select2);

    results.replaceChildren();
    if (ratingsSection) {
      ratingsSection.style.display = "none";
      ratingsSection.replaceChildren();
    }

    if (!first || !second) {
      if (placeholder) placeholder.style.display = "flex";
      return;
    }

    if (placeholder) placeholder.style.display = "none";

    const grid = document.createElement("div");
    grid.className = "compare-results-grid";
    grid.append(
      createComparisonCard(first, second, "#4f46e5"),
      createComparisonCard(second, first, "#db2777")
    );
    results.appendChild(grid);

    const [r1, r2] = await Promise.all([
      fetchApprovedRatings(first.aisheCode),
      fetchApprovedRatings(second.aisheCode)
    ]);

    updateEvidenceSections(first, second, r1, r2);

    if (ratingsSection) {
      const categories = [...new Set([...Object.keys(r1), ...Object.keys(r2)])];
      const box = document.createElement("div");
      box.className = "glass-card no-lift";

      if (categories.length > 0) {
        box.innerHTML = `
          <div class="pill-badge pill-badge-fresh" style="margin-bottom:10px;">Approved Evidence</div>
          <h3 style="font-size:1.35rem;margin-bottom:18px;">Category Comparison</h3>
        `;
        categories.forEach(cat => {
          const s1 = Number(r1[cat]);
          const s2 = Number(r2[cat]);
          const row = document.createElement("div");
          row.style.marginBottom = "18px";
          row.innerHTML = `
            <div style="font-weight:600;font-size:0.88rem;margin-bottom:6px;">${escapeHTML(RATING_LABELS[cat] || cat)}</div>
            <div class="rating-bar-row" style="margin-bottom:6px;">
              <span class="text-muted" style="font-size:0.78rem;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHTML(first.name)}</span>
              <div class="rating-bar-track"><div class="rating-bar-fill" style="width:${Number.isFinite(s1) ? (s1 / 5) * 100 : 0}%;background:#4f46e5;"></div></div>
              <span class="rating-bar-score">${Number.isFinite(s1) ? s1.toFixed(1) : "—"}</span>
            </div>
            <div class="rating-bar-row">
              <span class="text-muted" style="font-size:0.78rem;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeHTML(second.name)}</span>
              <div class="rating-bar-track"><div class="rating-bar-fill" style="width:${Number.isFinite(s2) ? (s2 / 5) * 100 : 0}%;background:#db2777;"></div></div>
              <span class="rating-bar-score">${Number.isFinite(s2) ? s2.toFixed(1) : "—"}</span>
            </div>
          `;
          box.appendChild(row);
        });
      } else {
        box.innerHTML = `
          <div style="display:flex;align-items:center;justify-content:space-between;gap:16px;flex-wrap:wrap;">
            <div>
              <span class="tag">Pending Evidence</span>
              <h3 style="margin-top:8px;">No approved ratings yet</h3>
              <p class="text-muted" style="font-size:0.88rem;margin-top:4px;">Submit a moderated review for either institution to populate comparison bars.</p>
            </div>
            <a href="review.html" class="btn btn-primary small-btn">Write Review</a>
          </div>
        `;
      }

      ratingsSection.appendChild(box);
      ratingsSection.style.display = "block";
    }
  }

  const pins = getComparePins();
  if (pins[0]) controls.get(select1)?.chooseCollege(pins[0], false);
  if (pins[1]) controls.get(select2)?.chooseCollege(pins[1], false);
  if (pins.length === 2) renderComparison();
}

/* =========================================================
   INTERACTIVE NEO4J RELATIONSHIP GRAPH (SVG)
   ========================================================= */

function truncateLabel(str, max = 22) {
  const s = String(str || "").trim();
  return s.length > max ? `${s.slice(0, max - 1)}…` : s;
}

function buildNeo4jGraphCard(graphData) {
  const section = document.createElement("section");
  section.className = "glass-card no-lift";
  section.style.marginTop = "20px";

  const isUniView = Boolean(graphData.isUniversityView);
  const uni = graphData.university;
  const center = graphData.center || {};
  const peers = Array.isArray(graphData.peers) ? graphData.peers.slice(0, isUniView ? 10 : 8) : [];
  const ev = graphData.evidenceSummary || { approved: 0, pending: 0, total: 0 };

  section.innerHTML = `
    <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;flex-wrap:wrap;">
      <div>
        <div class="pill-badge" style="margin-bottom:8px;">Neo4j Graph View</div>
        <h2 style="font-size:1.45rem;margin-bottom:4px;">${isUniView ? "Affiliated" : "Affiliation"} <span class="serif-accent">Network</span></h2>
        <p class="text-muted" style="font-size:0.88rem;">
          ${isUniView
            ? `<strong>${escapeHTML(uni.name || "University")}</strong> has <strong>${Number(uni.totalAffiliated || 0).toLocaleString("en-IN")}</strong> affiliated colleges in Neo4j. Click any node to explore.`
            : `Connected to <strong>${escapeHTML(uni.name || "University")}</strong> (${Number(uni.totalAffiliated || 0).toLocaleString("en-IN")} affiliated colleges). Click any peer node to explore.`}
        </p>
      </div>
      <span class="tag mono">${ev.approved} approved / ${ev.pending} pending reviews</span>
    </div>
  `;

  const wrap = document.createElement("div");
  wrap.className = "graph-canvas-wrap";

  const W = 760;
  const H = 360;
  const uniX = 380;
  const uniY = 175;
  const svgNS = "http://www.w3.org/2000/svg";

  const svg = document.createElementNS(svgNS, "svg");
  svg.setAttribute("viewBox", `0 0 ${W} ${H}`);
  svg.setAttribute("class", "graph-svg");
  svg.setAttribute("role", "img");
  svg.setAttribute("aria-label", `Neo4j graph showing ${center.name} affiliated with ${uni.name}`);

  const totalSatellites = isUniView ? peers.length : (1 + peers.length);
  const positions = [];
  for (let i = 0; i < totalSatellites; i++) {
    const angle = (i / Math.max(1, totalSatellites)) * Math.PI * 2 - Math.PI / 2;
    const rx = (!isUniView && i === 0) ? 190 : 250;
    const ry = (!isUniView && i === 0) ? 115 : 126;
    positions.push({
      x: uniX + Math.cos(angle) * rx,
      y: uniY + Math.sin(angle) * ry
    });
  }

  // Edges
  positions.forEach((pos, idx) => {
    const line = document.createElementNS(svgNS, "line");
    line.setAttribute("x1", String(uniX));
    line.setAttribute("y1", String(uniY));
    line.setAttribute("x2", String(pos.x));
    line.setAttribute("y2", String(pos.y));
    line.setAttribute("class", "graph-edge");
    if (!isUniView && idx === 0) {
      line.setAttribute("stroke", "#4f46e5");
      line.setAttribute("stroke-width", "2.4");
      line.removeAttribute("stroke-dasharray");
    }
    svg.appendChild(line);
  });

  function drawNode({ x, y, r, fill, stroke, label, sub, href }) {
    const g = document.createElementNS(svgNS, "g");
    g.setAttribute("class", "graph-node");
    if (href) {
      g.addEventListener("click", () => { window.location.href = href; });
    }
    const titleEl = document.createElementNS(svgNS, "title");
    titleEl.textContent = label + (sub ? ` (${sub})` : "");
    g.appendChild(titleEl);

    const circle = document.createElementNS(svgNS, "circle");
    circle.setAttribute("cx", String(x));
    circle.setAttribute("cy", String(y));
    circle.setAttribute("r", String(r));
    circle.setAttribute("fill", fill);
    if (stroke) {
      circle.setAttribute("stroke", stroke);
      circle.setAttribute("stroke-width", "2.5");
    }
    g.appendChild(circle);

    const text = document.createElementNS(svgNS, "text");
    text.setAttribute("x", String(x));
    text.setAttribute("y", String(y + r + 14));
    text.setAttribute("text-anchor", "middle");
    text.setAttribute("class", "graph-node-label");
    text.textContent = truncateLabel(label, 22);
    g.appendChild(text);

    if (sub) {
      const subEl = document.createElementNS(svgNS, "text");
      subEl.setAttribute("x", String(x));
      subEl.setAttribute("y", String(y + r + 26));
      subEl.setAttribute("text-anchor", "middle");
      subEl.setAttribute("class", "graph-node-sub");
      subEl.textContent = sub;
      g.appendChild(subEl);
    }
    return g;
  }

  // Selected college node (college view only)
  if (!isUniView && positions[0]) {
    svg.appendChild(drawNode({
      x: positions[0].x,
      y: positions[0].y,
      r: 18,
      fill: "#4f46e5",
      stroke: "#ffffff",
      label: center.name || "Selected College",
      sub: center.aisheCode || ""
    }));
  }

  // Peer / Affiliated college nodes
  peers.forEach((peer, i) => {
    const pos = positions[isUniView ? i : i + 1];
    if (!pos) return;
    svg.appendChild(drawNode({
      x: pos.x,
      y: pos.y,
      r: 11,
      fill: "#64748b",
      stroke: "#ffffff",
      label: peer.name || "College",
      sub: peer.district || peer.aisheCode || "",
      href: createCollegeUrl(peer)
    }));
  });

  // Central University node on top
  svg.appendChild(drawNode({
    x: uniX,
    y: uniY,
    r: 24,
    fill: "#db2777",
    stroke: "#ffffff",
    label: uni.name || "University",
    sub: uni.aisheCode || "AFFILIATED_WITH"
  }));

  wrap.appendChild(svg);
  section.appendChild(wrap);

  const legend = document.createElement("div");
  legend.className = "graph-legend";
  legend.innerHTML = isUniView
    ? `<span><span class="graph-legend-dot" style="background:#db2777;"></span>Current University</span><span><span class="graph-legend-dot" style="background:#64748b;"></span>Affiliated Colleges (${peers.length} shown)</span>`
    : `<span><span class="graph-legend-dot" style="background:#4f46e5;"></span>Current College</span><span><span class="graph-legend-dot" style="background:#db2777;"></span>Affiliated University</span><span><span class="graph-legend-dot" style="background:#64748b;"></span>Peer Colleges (${peers.length} shown)</span>`;
  section.appendChild(legend);
  return section;
}

/* =========================================================
   AI MATCH PAGE — REAL-TIME STREAMING CHAT WITH YUMIKO
   ========================================================= */

async function initMatchPage() {
  const chatMessages = document.getElementById("chatMessages");
  const chatForm = document.getElementById("chatForm");
  const chatInput = document.getElementById("chatInput");
  const chatSendBtn = document.getElementById("chatSendBtn");
  const newChatBtn = document.getElementById("newChatBtn");
  const togglePdfBtn = document.getElementById("togglePdfDrawerBtn");
  const composerPdfBtn = document.getElementById("composerPdfBtn");
  const pdfDrawer = document.getElementById("pdfDrawer");
  const modeTabs = document.querySelectorAll(".mode-tab");

  // Status elements
  const neo4jDot = document.getElementById("neo4jDot");
  const neo4jStatusText = document.getElementById("neo4jStatusText");
  const qwenDot = document.getElementById("qwenDot");
  const qwenStatusText = document.getElementById("qwenStatusText");
  const pdfDot = document.getElementById("pdfDot");
  const pdfStatusText = document.getElementById("pdfStatusText");
  const yumikoDot = document.getElementById("yumikoPresenceDot");

  // PDF elements
  const pdfDropZone = document.getElementById("pdfDropZone");
  const pdfFileInput = document.getElementById("pdfFileInput");
  const pdfUploadStatus = document.getElementById("pdfUploadStatus");
  const pdfDocList = document.getElementById("pdfDocList");

  if (!chatMessages || !chatForm || !chatInput || !chatSendBtn) {
    return;
  }

  const CLOUD_PDF_KEY = "unilens_cloud_pdfs_v1";
  let currentMode = "hybrid";
  let conversationHistory = [];
  let sending = false;
  let isCloudStatelessPdf = false;

  function loadCloudPdfStore() {
    try {
      const raw = sessionStorage.getItem(CLOUD_PDF_KEY);
      const parsed = raw ? JSON.parse(raw) : null;
      if (parsed && Array.isArray(parsed.documents) && Array.isArray(parsed.chunks)) {
        return parsed;
      }
    } catch {
      // ignore storage errors
    }
    return { documents: [], chunks: [] };
  }

  function saveCloudPdfStore(store) {
    try {
      sessionStorage.setItem(CLOUD_PDF_KEY, JSON.stringify(store));
    } catch {
      // ignore quota errors for very large PDFs
    }
  }

  function pickRelevantPdfChunks(question, topK = 3) {
    const store = loadCloudPdfStore();
    if (!store.chunks.length) return [];
    const tokens = (question || "")
      .toLowerCase()
      .replace(/[^a-z0-9\s]/g, " ")
      .split(/\s+/)
      .filter(t => t.length >= 2);
    if (!tokens.length) return store.chunks.slice(0, Math.min(topK, 2));
    const scored = store.chunks
      .map(ch => {
        const txt = String(ch.text || "").toLowerCase();
        let score = 0;
        for (const t of tokens) {
          if (txt.includes(t)) score += 1;
        }
        return { ch, score };
      })
      .filter(x => x.score > 0)
      .sort((a, b) => b.score - a.score);
    return (scored.length ? scored.map(x => x.ch) : store.chunks).slice(0, topK);
  }

  const STARTERS = [
    "Suggest B.Tech colleges in Chandigarh under 7 lakh",
    "Best government engineering colleges in Punjab",
    "BCA or B.Tech colleges in Delhi",
    "Medical or nursing colleges in Chandigarh"
  ];

  function scrollToBottom() {
    requestAnimationFrame(() => {
      chatMessages.scrollTop = chatMessages.scrollHeight;
    });
  }

  function autoSizeInput() {
    chatInput.style.height = "auto";
    chatInput.style.height = `${Math.min(chatInput.scrollHeight, 120)}px`;
  }

  chatInput.addEventListener("input", autoSizeInput);
  chatInput.addEventListener("keydown", e => {
    if (e.key === "Enter" && !e.shiftKey) {
      e.preventDefault();
      chatForm.requestSubmit();
    }
  });

  function togglePdfDrawer(forceOpen) {
    if (!pdfDrawer) return;
    const isHidden = pdfDrawer.style.display === "none";
    const open = typeof forceOpen === "boolean" ? forceOpen : isHidden;
    pdfDrawer.style.display = open ? "block" : "none";
  }

  togglePdfBtn?.addEventListener("click", () => togglePdfDrawer());
  composerPdfBtn?.addEventListener("click", () => {
    togglePdfDrawer(true);
    pdfFileInput?.click();
  });

  modeTabs.forEach(tab => {
    tab.addEventListener("click", () => {
      modeTabs.forEach(t => {
        t.classList.remove("active");
        t.setAttribute("aria-selected", "false");
      });
      tab.classList.add("active");
      tab.setAttribute("aria-selected", "true");
      currentMode = tab.dataset.mode || "hybrid";
      chatInput.placeholder = currentMode === "pdf"
        ? "Ask Yumiko anything about your uploaded AISHE PDF..."
        : "Message Yumiko... e.g., B.Tech colleges in Chandigarh under 7 lakh";
    });
  });

  function appendUserBubble(text) {
    const row = document.createElement("div");
    row.className = "chat-row user";
    const wrap = document.createElement("div");
    wrap.className = "chat-bubble-wrap";
    const bubble = document.createElement("div");
    bubble.className = "chat-bubble";
    bubble.textContent = text;
    wrap.appendChild(bubble);
    row.appendChild(wrap);
    chatMessages.appendChild(row);
    scrollToBottom();
  }

  function setRichChatText(el, raw) {
    const safe = escapeHTML(raw).replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>");
    el.innerHTML = safe;
  }

  function createYumikoRow(initialText = "") {
    const row = document.createElement("div");
    row.className = "chat-row yumiko";

    const avatar = document.createElement("div");
    avatar.className = "chat-row-avatar";
    avatar.setAttribute("aria-hidden", "true");

    const wrap = document.createElement("div");
    wrap.className = "chat-bubble-wrap";

    const nameLabel = document.createElement("span");
    nameLabel.className = "chat-bubble-name";
    nameLabel.textContent = "Yumiko";

    const bubble = document.createElement("div");
    bubble.className = "chat-bubble";
    if (initialText) {
      bubble.textContent = initialText;
    } else {
      bubble.innerHTML = `<div class="chat-typing" aria-label="Yumiko is typing"><span></span><span></span><span></span></div>`;
    }

    const extras = document.createElement("div");
    extras.style.display = "flex";
    extras.style.flexDirection = "column";
    extras.style.gap = "10px";

    wrap.append(nameLabel, bubble, extras);
    row.append(avatar, wrap);
    chatMessages.appendChild(row);
    scrollToBottom();

    return { row, bubble, extras };
  }

  function renderWelcome() {
    chatMessages.replaceChildren();
    conversationHistory = [];
    const { extras } = createYumikoRow(
      "Hey! I'm Yumiko — your UniLens college buddy.\nJust passed 12th and figuring out where to go next? Tell me your city, course, or budget and I'll help you shortlist real colleges. You can also tap + PDF to share a college brochure and ask questions about it!"
    );

    const startersWrap = document.createElement("div");
    startersWrap.className = "chat-starters";
    STARTERS.forEach(text => {
      const chip = document.createElement("button");
      chip.type = "button";
      chip.className = "chat-starter-chip";
      chip.textContent = text;
      chip.addEventListener("click", () => {
      if (text.toLowerCase().includes("brochure")) {
        togglePdfDrawer(true);
      }
      sendMessage(text);
      });
      startersWrap.appendChild(chip);
    });
    extras.appendChild(startersWrap);
  }

  function renderVerifiedColleges(extras, colleges, budgetNote) {
    if (budgetNote) {
      const note = document.createElement("div");
      note.className = "chat-budget-note";
      note.textContent = budgetNote;
      extras.appendChild(note);
    }

    if (!Array.isArray(colleges) || colleges.length === 0) return;

    const label = document.createElement("div");
    label.className = "mono";
    label.style.fontSize = "0.69rem";
    label.style.color = "var(--text-faint)";
    label.style.letterSpacing = "0.06em";
    label.style.textTransform = "uppercase";
    label.textContent = `Verified AISHE Matches (${colleges.length})`;
    extras.appendChild(label);

    const grid = document.createElement("div");
    grid.className = "chat-colleges-grid";

    colleges.forEach(col => {
      const isUni = col.nodeType === "University";
      const card = document.createElement("a");
      card.className = "chat-college-mini";
      card.href = createCollegeUrl(col);

      const title = document.createElement("div");
      title.className = "chat-college-mini-title";
      title.textContent = col.name || "Unnamed college";

      const meta = document.createElement("div");
      meta.className = "chat-college-mini-meta";
      const loc = getCollegeLocation(col);
      const mgmt = col.management || col.collegeType || (isUni ? "University" : "");
      meta.textContent = `${loc}${mgmt ? ` · ${mgmt}` : ""}`;

      const foot = document.createElement("div");
      foot.className = "chat-college-mini-foot";
      const code = document.createElement("span");
      code.textContent = `${col.aisheCode || "—"}`;
      const action = document.createElement("span");
      action.textContent = isUni ? "University Profile →" : "Profile & Graph →";
      action.style.color = "var(--accent)";
      foot.append(code, action);

      card.append(title, meta, foot);
      grid.appendChild(card);
    });

    extras.appendChild(grid);
    scrollToBottom();
  }

  function renderStudentReviewsInChat(extras, reviews) {
    if (!Array.isArray(reviews) || !reviews.length) return;
    const label = document.createElement("div");
    label.className = "mono";
    label.style.fontSize = "0.69rem";
    label.style.color = "var(--text-faint)";
    label.style.letterSpacing = "0.06em";
    label.style.textTransform = "uppercase";
    label.textContent = `Student Reviews Referenced (${reviews.length})`;
    extras.appendChild(label);

    const wrap = document.createElement("div");
    wrap.className = "citations-grid";
    wrap.style.marginTop = "2px";
    wrap.style.paddingTop = "8px";
    reviews.forEach(r => {
      const item = document.createElement("div");
      item.className = "citation-item";
      const status = r.enrollmentStatus === "ALUMNI" ? "Passed Out" : "Currently Studying";
      const head = document.createElement("strong");
      head.textContent = `${r.collegeName || "College"} · ★ ${Number(r.overallRating || 0).toFixed(1)} · ${r.reviewerName || "Student"} (${r.courseName || "Course"}, ${status})`;
      const snip = document.createElement("span");
      const text = r.practicalRealitySummary || r.strengthsComplaints || "";
      snip.textContent = `${text.slice(0, 180)}${text.length > 180 ? "..." : ""} · ${Number(r.agreeCount || 0)} agree ★`;
      item.append(head, snip);
      wrap.appendChild(item);
    });
    extras.appendChild(wrap);
    scrollToBottom();
  }

  function renderCitations(extras, citations) {
    if (!Array.isArray(citations) || !citations.length) return;
    const citWrap = document.createElement("div");
    citWrap.className = "citations-grid";
    citWrap.style.marginTop = "2px";
    citWrap.style.paddingTop = "8px";
    citations.forEach(c => {
      const item = document.createElement("div");
      item.className = "citation-item";
      const head = document.createElement("strong");
      head.textContent = `${c.filename} · Page ${c.page}`;
      const snip = document.createElement("span");
      snip.textContent = c.snippet || "";
      item.append(head, snip);
      citWrap.appendChild(item);
    });
    extras.appendChild(citWrap);
    scrollToBottom();
  }

  async function refreshStatus() {
    apiGet(`${API_GRAPH_BASE}/overview`)
      .then(stats => {
        neo4jDot?.classList.remove("offline", "warn");
        neo4jDot?.classList.add("online");
        if (neo4jStatusText) {
          const prefix = stats.source === "aishe-csv" ? "AISHE" : "Neo4j";
          neo4jStatusText.textContent = `${prefix} ${Number(stats.colleges || 0).toLocaleString("en-IN")}`;
        }
      })
      .catch(() => {
        neo4jDot?.classList.remove("online", "warn");
        neo4jDot?.classList.add("offline");
        if (neo4jStatusText) neo4jStatusText.textContent = "Neo4j offline";
      });

    try {
      const st = await apiGet(`${API_AI_BASE}/status`);
      qwenDot?.classList.remove("online", "warn", "offline");
      yumikoDot?.classList.remove("warn", "offline");
      if (st.llmOnline || st.smartFallbackOnline) {
        qwenDot?.classList.add("online");
        if (qwenStatusText) {
          qwenStatusText.textContent = st.llmOnline ? "Yumiko ready" : "Yumiko smart mode";
          qwenStatusText.title = st.llmOnline
            ? `Live AI (${st.engine || "cloud"})`
            : "Smart Graph Mode active 24/7 — add a free AI key for open-ended chat";
        }
      } else {
        qwenDot?.classList.add("warn");
        yumikoDot?.classList.add("warn");
        if (qwenStatusText) qwenStatusText.textContent = "Yumiko waking up";
      }
      const cloudDocs = loadCloudPdfStore().documents.length;
      const docs = Math.max(Number(st.documentsCount || 0), cloudDocs);
      pdfDot?.classList.remove("online", "warn", "offline");
      pdfDot?.classList.add(docs > 0 ? "online" : "warn");
      if (pdfStatusText) pdfStatusText.textContent = `${docs} PDF${docs === 1 ? "" : "s"}`;
    } catch {
      qwenDot?.classList.remove("online", "warn");
      qwenDot?.classList.add("offline");
      yumikoDot?.classList.add("offline");
      if (qwenStatusText) qwenStatusText.textContent = "Yumiko offline";
      pdfDot?.classList.remove("online", "warn");
      pdfDot?.classList.add("offline");
      if (pdfStatusText) pdfStatusText.textContent = "PDF offline";
    }
  }

  async function refreshDocuments() {
    if (!pdfDocList) return;
    try {
      const data = await apiGet(`${API_AI_BASE}/documents`);
      isCloudStatelessPdf = Boolean(data.cloudMode);
      const docs = isCloudStatelessPdf
        ? loadCloudPdfStore().documents
        : (Array.isArray(data.documents) ? data.documents : []);
      pdfDocList.replaceChildren();
      if (!docs.length) return;

      docs.forEach(doc => {
        const row = document.createElement("div");
        row.className = "pdf-doc-item";

        const name = document.createElement("span");
        name.className = "pdf-doc-name";
        name.textContent = doc.filename || "document.pdf";

        const right = document.createElement("div");
        right.style.display = "flex";
        right.style.alignItems = "center";
        right.style.gap = "8px";

        const meta = document.createElement("span");
        meta.className = "pdf-doc-meta";
        meta.textContent = `${doc.pages || 0}p · ${doc.chunks || 0} chunks`;

        const del = document.createElement("button");
        del.type = "button";
        del.className = "pdf-del-btn";
        del.textContent = "Remove";
        del.addEventListener("click", async () => {
          try {
            if (isCloudStatelessPdf) {
              const store = loadCloudPdfStore();
              store.documents = store.documents.filter(d => d.docId !== doc.docId);
              store.chunks = store.chunks.filter(c => c.docId !== doc.docId);
              saveCloudPdfStore(store);
            } else {
              await fetch(`${API_AI_BASE}/documents/${encodeURIComponent(doc.docId)}`, { method: "DELETE" });
            }
            showToast(`Removed ${doc.filename}`);
            await refreshDocuments();
            await refreshStatus();
          } catch {
            showToast("Could not remove PDF.");
          }
        });

        right.append(meta, del);
        row.append(name, right);
        pdfDocList.appendChild(row);
      });
    } catch {
      pdfDocList.replaceChildren();
    }
  }

  async function handlePdfUpload(file) {
    if (!file) return;
    if (!file.name.toLowerCase().endsWith(".pdf")) {
      if (pdfUploadStatus) pdfUploadStatus.textContent = "Please choose a .pdf file.";
      return;
    }

    if (pdfUploadStatus) pdfUploadStatus.textContent = `Reading ${file.name}...`;
    const formData = new FormData();
    formData.append("file", file);

    try {
      const response = await fetch(`${API_AI_BASE}/upload-pdf`, { method: "POST", body: formData });
      const data = await response.json();
      if (!response.ok) throw new Error(data.error || "Upload failed");

      const doc = data.document || {};
      if (data.cloudStateless && Array.isArray(data.extractedChunks)) {
        isCloudStatelessPdf = true;
        const store = loadCloudPdfStore();
        store.documents.push(doc);
        store.chunks.push(...data.extractedChunks);
        saveCloudPdfStore(store);
      }
      if (data.warning) {
        if (pdfUploadStatus) pdfUploadStatus.textContent = data.warning;
      } else {
        if (pdfUploadStatus) {
          pdfUploadStatus.textContent = `Indexed "${doc.filename}" (${doc.pages || 0} pages, ${doc.chunks || 0} chunks). Ask Yumiko anything about it!`;
        }
        createYumikoRow(`Got it! I just read "${doc.filename}" (${doc.pages || 0} pages). Ask me anything inside it!`);
      }
      await refreshDocuments();
      await refreshStatus();
    } catch (err) {
      if (pdfUploadStatus) pdfUploadStatus.textContent = `Error: ${err.message}`;
    } finally {
      if (pdfFileInput) pdfFileInput.value = "";
    }
  }

  pdfFileInput?.addEventListener("change", () => {
    const file = pdfFileInput.files?.[0];
    if (file) handlePdfUpload(file);
  });

  if (pdfDropZone) {
    ["dragenter", "dragover"].forEach(evtName => {
      pdfDropZone.addEventListener(evtName, e => {
        e.preventDefault();
        pdfDropZone.classList.add("drag-over");
      });
    });
    ["dragleave", "drop"].forEach(evtName => {
      pdfDropZone.addEventListener(evtName, e => {
        e.preventDefault();
        pdfDropZone.classList.remove("drag-over");
      });
    });
    pdfDropZone.addEventListener("drop", e => {
      const file = e.dataTransfer?.files?.[0];
      if (file) handlePdfUpload(file);
    });
  }

  async function sendMessage(rawText) {
    const text = (rawText ?? chatInput.value).trim();
    if (!text || sending) return;

    sending = true;
    chatSendBtn.disabled = true;
    chatInput.value = "";
    autoSizeInput();

    appendUserBubble(text);
    const { bubble, extras } = createYumikoRow("");

    const pdfContext = currentMode === "off" ? [] : pickRelevantPdfChunks(text, 3);

    // Step 1: Ultra-fast graph/AISHE lookup so verified matches appear right away
    let fastData = { colleges: [], pdfCitations: [], budgetNote: null, isGreeting: false };
    try {
      const fastRes = await fetch(`${API_AI_BASE}/match-fast`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ question: text, mode: currentMode, pdfContext })
      });
      if (fastRes.ok) {
        fastData = await fastRes.json();
        if (fastData.colleges?.length || fastData.budgetNote) {
          renderVerifiedColleges(extras, fastData.colleges || [], fastData.budgetNote || null);
        }
        if (fastData.studentReviews?.length) {
          renderStudentReviewsInChat(extras, fastData.studentReviews);
        }
        if (fastData.pdfCitations?.length) {
          renderCitations(extras, fastData.pdfCitations);
        }
      }
    } catch {
      // Continue to stream attempt cleanly
    }

    // Step 2: Stream Yumiko's warm reply token-by-token via SSE
    let fullReply = "";
    let firstToken = true;

    try {
      const streamRes = await fetch(`${API_AI_BASE}/chat-stream`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({
          question: text,
          mode: currentMode,
          history: conversationHistory.slice(-6),
          pdfContext
        })
      });

      if (!streamRes.ok || !streamRes.body) {
        throw new Error(`HTTP ${streamRes.status}`);
      }

      const reader = streamRes.body.getReader();
      const decoder = new TextDecoder("utf-8");
      let sseBuffer = "";

      while (true) {
        const { value, done } = await reader.read();
        if (done) break;
        sseBuffer += decoder.decode(value, { stream: true });

        const parts = sseBuffer.split("\n\n");
        sseBuffer = parts.pop() || "";

        for (const part of parts) {
          const line = part.split("\n").find(l => l.startsWith("data:"));
          if (!line) continue;
          try {
            const payload = JSON.parse(line.slice(5).trim());
            if (payload.delta) {
              if (firstToken) {
                bubble.textContent = "";
                firstToken = false;
              }
              fullReply += payload.delta;
              setRichChatText(bubble, fullReply);
              scrollToBottom();
            }
          } catch {
            // Skip partial chunk
          }
        }
      }

      if (!fullReply) {
        if (fastData.colleges?.length) {
          fullReply = `I pulled ${fastData.colleges.length} verified options from Neo4j for you below!`;
        } else {
          fullReply = "Hmm, I didn't find an exact match for that. Try naming a city or course like \"B.Tech in Chandigarh\"!";
        }
        bubble.textContent = fullReply;
      }

      conversationHistory.push({ role: "user", content: text });
      conversationHistory.push({ role: "assistant", content: fullReply });
    } catch (error) {
      console.error("Yumiko chat error:", error);
      bubble.textContent = fastData.colleges?.length
        ? `I grabbed ${fastData.colleges.length} verified matches from Neo4j below! (My chat voice is temporarily offline — make sure Spring Boot & Yumiko are running.)`
        : "I couldn't reach the backend right now. Make sure Neo4j, Spring Boot (8080), and Yumiko (8001) are running!";
    } finally {
      sending = false;
      chatSendBtn.disabled = false;
      chatInput.focus();
      scrollToBottom();
    }
  }

  chatForm.addEventListener("submit", e => {
    e.preventDefault();
    sendMessage();
  });

  newChatBtn?.addEventListener("click", () => {
    renderWelcome();
    showToast("Started a fresh chat with Yumiko");
    chatInput.focus();
  });

  renderWelcome();
  await Promise.all([refreshStatus(), refreshDocuments()]);

  const preQuery = new URLSearchParams(window.location.search).get("q");
  if (preQuery && preQuery.trim().length >= 2) {
    sendMessage(preQuery.trim());
  }
}

/* =========================================================
   STUDENT AUTH HELPERS (LOCALSTORAGE + SPRING BOOT /api/auth)
   ========================================================= */

function getAuthToken() {
  return localStorage.getItem(AUTH_TOKEN_KEY) || "";
}

function getStoredStudent() {
  try {
    return JSON.parse(localStorage.getItem(AUTH_USER_KEY) || "null");
  } catch {
    return null;
  }
}

function saveSession(token, student) {
  if (token) localStorage.setItem(AUTH_TOKEN_KEY, token);
  if (student) localStorage.setItem(AUTH_USER_KEY, JSON.stringify(student));
}

function clearSession() {
  localStorage.removeItem(AUTH_TOKEN_KEY);
  localStorage.removeItem(AUTH_USER_KEY);
}

/* =========================================================
   REVIEW PAGE — STUDENT AUTH GATE + REVIEW STUDIO
   ========================================================= */

async function initReviewPage() {
  const authGate = document.getElementById("reviewAuthGate");
  const accountBar = document.getElementById("studentAccountBar");
  const reviewFormWrapper = document.getElementById("reviewFormWrapper");
  const changePwdPanel = document.getElementById("changePasswordPanel");

  const authStatus = document.getElementById("authStatus");
  const authTabs = document.querySelectorAll("[data-auth-tab]");
  const loginForm = document.getElementById("loginForm");
  const registerForm = document.getElementById("registerForm");
  const forgotForm = document.getElementById("forgotForm");
  const sendResetCodeBtn = document.getElementById("sendResetCodeBtn");
  const resetStepFields = document.getElementById("resetStepFields");
  const googleLoginBtn = document.getElementById("googleLoginBtn");
  const googleAuthDivider = document.getElementById("googleAuthDivider");
  const forgotEmailNotice = document.getElementById("forgotEmailNotice");
  const forgotEmailGroup = document.getElementById("forgotEmailGroup");
  const forgotEmailInput = document.getElementById("forgotEmail");

  const logoutBtn = document.getElementById("logoutBtn");
  const openSetPwdBtn = document.getElementById("openSetPasswordBtn");
  const closeChangePwdBtn = document.getElementById("closeChangePasswordBtn");
  const changePwdForm = document.getElementById("changePasswordForm");
  const changePwdStatus = document.getElementById("changePwdStatus");

  const studentInitials = document.getElementById("studentInitials");
  const studentDisplayName = document.getElementById("studentDisplayName");
  const studentDisplayEmail = document.getElementById("studentDisplayEmail");

  function setBoxStatus(el, msg, kind = "info") {
    if (!el) return;
    el.textContent = msg;
    el.className = "review-status-pill";
    if (msg) {
      el.classList.add(kind === "success" ? "is-success" : kind === "error" ? "is-error" : "is-info");
    }
  }

  function switchAuthTab(tabName) {
    authTabs.forEach(t => {
      const active = t.dataset.authTab === tabName;
      t.classList.toggle("active", active);
      t.setAttribute("aria-selected", active ? "true" : "false");
    });
    if (loginForm) loginForm.style.display = tabName === "login" ? "flex" : "none";
    if (registerForm) registerForm.style.display = tabName === "register" ? "flex" : "none";
    if (forgotForm) forgotForm.style.display = tabName === "forgot" ? "flex" : "none";
    setBoxStatus(authStatus, "");
  }

  authTabs.forEach(t => t.addEventListener("click", () => switchAuthTab(t.dataset.authTab)));
  document.querySelectorAll("[data-switch-tab]").forEach(btn => {
    btn.addEventListener("click", () => switchAuthTab(btn.dataset.switchTab));
  });

  function showSignedInUI(student) {
    if (authGate) authGate.style.display = "none";
    if (accountBar) accountBar.style.display = "flex";
    if (reviewFormWrapper) reviewFormWrapper.style.display = "block";
    if (studentDisplayName) studentDisplayName.textContent = student.fullName || "Student";
    if (studentDisplayEmail) studentDisplayEmail.textContent = student.email || "";
    if (studentInitials) studentInitials.textContent = getCollegeInitials(student.fullName || student.email || "S").slice(0, 1);
  }

  function showSignedOutUI() {
    if (authGate) authGate.style.display = "flex";
    if (accountBar) accountBar.style.display = "none";
    if (changePwdPanel) changePwdPanel.style.display = "none";
    if (reviewFormWrapper) reviewFormWrapper.style.display = "none";
  }

  // Verify existing session token against backend
  async function syncAuthState() {
    const token = getAuthToken();
    if (!token) {
      showSignedOutUI();
      return;
    }
    try {
      const res = await fetch(`${API_AUTH_BASE}/me`, {
        headers: { Authorization: `Bearer ${token}` }
      });
      if (!res.ok) throw new Error("Expired");
      const data = await res.json();
      saveSession(token, data.student);
      showSignedInUI(data.student);
    } catch {
      clearSession();
      showSignedOutUI();
    }
  }

  async function readJsonSafe(res, fallbackMessage) {
    try {
      return await res.json();
    } catch {
      return { error: fallbackMessage };
    }
  }

  let googleGsiPromise = null;
  let googleGsiReady = false;
  let googleClientIdCache = "";

  function loadGoogleGsiScript() {
    if (window.google?.accounts?.id) return Promise.resolve();
    if (googleGsiPromise) return googleGsiPromise;
    googleGsiPromise = new Promise((resolve, reject) => {
      const s = document.createElement("script");
      s.src = "https://accounts.google.com/gsi/client";
      s.async = true;
      s.defer = true;
      s.onload = () => resolve();
      s.onerror = () => reject(new Error("Could not load Google Sign-In script. Check your network or ad blocker."));
      document.head.appendChild(s);
    });
    return googleGsiPromise;
  }

  async function handleGoogleCredential(response) {
    if (!response?.credential) {
      setBoxStatus(authStatus, "Google did not return a sign-in token. Please try again.", "error");
      return;
    }
    setBoxStatus(authStatus, "Verifying your Google account...", "info");
    try {
      const res = await fetch(`${API_AUTH_BASE}/google`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ credential: response.credential })
      });
      const data = await readJsonSafe(res, "Google sign-in failed.");
      if (!res.ok) throw new Error(data.error || "Google sign-in failed.");
      saveSession(data.token, data.student);
      showSignedInUI(data.student);
      showToast(`Welcome, ${data.student.fullName}!`);
    } catch (err) {
      setBoxStatus(authStatus, err.message, "error");
    }
  }

  let resetEmailAvailable = false;

  async function setupGoogleSignIn(interactive = false) {
    const cfg = await apiGet(`${API_AUTH_BASE}/config`);

    // Configure Forgot Password tab honestly based on live server capability
    resetEmailAvailable = Boolean(cfg.passwordResetEmailEnabled || cfg.demoResetCodeEnabled);
    if (!resetEmailAvailable) {
      if (forgotEmailNotice) {
        forgotEmailNotice.textContent =
          "Automated password reset emails are not enabled yet. Click the button below to open Help and email Mohitsingh2118@hotmail.com to reset your password.";
        forgotEmailNotice.style.display = "block";
      }
      if (forgotEmailGroup) forgotEmailGroup.style.display = "none";
      if (forgotEmailInput) forgotEmailInput.required = false;
      if (sendResetCodeBtn) sendResetCodeBtn.textContent = "Open Help to Reset Password";
    } else {
      if (forgotEmailNotice) forgotEmailNotice.style.display = "none";
      if (forgotEmailGroup) forgotEmailGroup.style.display = "";
      if (forgotEmailInput) forgotEmailInput.required = true;
      if (sendResetCodeBtn) sendResetCodeBtn.textContent = "Send 6-Digit Reset Code";
    }

    if (!cfg.googleEnabled || !cfg.googleClientId) {
      if (googleLoginBtn) googleLoginBtn.style.display = "none";
      if (googleAuthDivider) googleAuthDivider.style.display = "none";
      const existingGsi = document.getElementById("googleGsiButton");
      if (existingGsi) existingGsi.style.display = "none";
      return false;
    }

    await loadGoogleGsiScript();
    if (!googleGsiReady || googleClientIdCache !== cfg.googleClientId) {
      window.google.accounts.id.initialize({
        client_id: cfg.googleClientId,
        callback: handleGoogleCredential,
        auto_select: false
      });
      googleClientIdCache = cfg.googleClientId;
      googleGsiReady = true;
    }

    if (googleAuthDivider) googleAuthDivider.style.display = "flex";
    if (googleLoginBtn && googleLoginBtn.parentElement) {
      let gsiWrap = document.getElementById("googleGsiButton");
      if (!gsiWrap) {
        gsiWrap = document.createElement("div");
        gsiWrap.id = "googleGsiButton";
        gsiWrap.style.cssText = "display:flex;justify-content:center;width:100%;margin-bottom:2px;";
        googleLoginBtn.insertAdjacentElement("afterend", gsiWrap);
      }
      gsiWrap.style.display = "flex";
      gsiWrap.innerHTML = "";
      window.google.accounts.id.renderButton(gsiWrap, {
        theme: document.documentElement.dataset.theme === "light" ? "outline" : "filled_black",
        size: "large",
        shape: "pill",
        text: "continue_with",
        width: Math.min(Math.max(googleLoginBtn.parentElement.clientWidth - 4, 240), 360)
      });
      googleLoginBtn.style.display = "none";
    }

    if (interactive) {
      window.google.accounts.id.prompt(notification => {
        if (notification.isNotDisplayed() || notification.isSkippedMoment()) {
          setBoxStatus(authStatus, "Click the Continue with Google button above to open the sign-in popup.", "info");
        }
      });
    }
    return true;
  }

  googleLoginBtn?.addEventListener("click", async () => {
    try {
      await setupGoogleSignIn(true);
    } catch (err) {
      setBoxStatus(
        authStatus,
        err?.message && !/fetch|network/i.test(err.message)
          ? err.message
          : IS_LOCAL_HOST
            ? "Backend offline. Start Spring Boot on localhost:8080 to sign in."
            : "Backend service unavailable right now. Please try again in a moment.",
        "error"
      );
    }
  });

  // Preload official Google Sign-In button when configured
  setupGoogleSignIn(false).catch(() => {});

  loginForm?.addEventListener("submit", async e => {
    e.preventDefault();
    const email = document.getElementById("loginEmail").value.trim();
    const password = document.getElementById("loginPassword").value;
    setBoxStatus(authStatus, "Signing you in...", "info");
    try {
      const res = await fetch(`${API_AUTH_BASE}/login`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email, password })
      });
      const data = await readJsonSafe(res, "Login failed. Please try again.");
      if (!res.ok) throw new Error(data.error || "Login failed.");
      saveSession(data.token, data.student);
      showSignedInUI(data.student);
      showToast(`Welcome back, ${data.student.fullName}!`);
      loginForm.reset();
    } catch (err) {
      setBoxStatus(authStatus, err.message, "error");
    }
  });

  registerForm?.addEventListener("submit", async e => {
    e.preventDefault();
    const fullName = document.getElementById("regName").value.trim();
    const email = document.getElementById("regEmail").value.trim();
    const password = document.getElementById("regPassword").value;
    const confirm = document.getElementById("regPasswordConfirm").value;

    if (password !== confirm) {
      setBoxStatus(authStatus, "Passwords do not match.", "error");
      return;
    }

    setBoxStatus(authStatus, "Creating your student profile...", "info");
    try {
      const res = await fetch(`${API_AUTH_BASE}/register`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ fullName, email, password })
      });
      const data = await readJsonSafe(res, "Registration failed. Please try again.");
      if (!res.ok) throw new Error(data.error || "Registration failed.");
      saveSession(data.token, data.student);
      showSignedInUI(data.student);
      showToast(`Account created! Welcome, ${data.student.fullName}`);
      registerForm.reset();
    } catch (err) {
      setBoxStatus(authStatus, err.message, "error");
    }
  });

  sendResetCodeBtn?.addEventListener("click", async () => {
    if (!resetEmailAvailable) {
      const helpModal = document.getElementById("helpModal");
      if (helpModal) {
        helpModal.classList.add("open");
      } else {
        setBoxStatus(authStatus, "Email Mohitsingh2118@hotmail.com via Help to reset your password.", "info");
      }
      return;
    }
    const email = document.getElementById("forgotEmail").value.trim();
    if (!email) {
      setBoxStatus(authStatus, "Enter your account email first.", "error");
      return;
    }
    setBoxStatus(authStatus, "Generating reset code...", "info");
    try {
      const res = await fetch(`${API_AUTH_BASE}/forgot-password`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email })
      });
      const data = await readJsonSafe(res, "Could not send reset code.");
      if (!res.ok) throw new Error(data.error || "Could not send reset code.");
      if (resetStepFields) resetStepFields.style.display = data.demoResetCode ? "flex" : "none";
      const codeNote = data.demoResetCode
        ? ` Local demo mode (no SMTP configured) — your reset code is: ${data.demoResetCode}`
        : "";
      setBoxStatus(authStatus, `${data.message}${codeNote}`, "info");
    } catch (err) {
      setBoxStatus(authStatus, err.message, "error");
    }
  });

  forgotForm?.addEventListener("submit", async e => {
    e.preventDefault();
    if (!resetEmailAvailable || (resetStepFields && resetStepFields.style.display === "none")) {
      sendResetCodeBtn?.click();
      return;
    }
    const email = document.getElementById("forgotEmail").value.trim();
    const resetCode = document.getElementById("resetCodeInput").value.trim();
    const newPassword = document.getElementById("resetNewPassword").value;
    setBoxStatus(authStatus, "Setting new password...", "info");
    try {
      const res = await fetch(`${API_AUTH_BASE}/reset-password`, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ email, resetCode, newPassword })
      });
      const data = await readJsonSafe(res, "Password reset failed.");
      if (!res.ok) throw new Error(data.error || "Password reset failed.");
      saveSession(data.token, data.student);
      showSignedInUI(data.student);
      showToast("Password updated & signed in!");
      forgotForm.reset();
      if (resetStepFields) resetStepFields.style.display = "none";
    } catch (err) {
      setBoxStatus(authStatus, err.message, "error");
    }
  });

  openSetPwdBtn?.addEventListener("click", () => {
    if (changePwdPanel) changePwdPanel.style.display = "block";
    setBoxStatus(changePwdStatus, "");
  });
  closeChangePwdBtn?.addEventListener("click", () => {
    if (changePwdPanel) changePwdPanel.style.display = "none";
  });

  changePwdForm?.addEventListener("submit", async e => {
    e.preventDefault();
    const currentPassword = document.getElementById("curPwd").value;
    const newPassword = document.getElementById("newPwd").value;
    setBoxStatus(changePwdStatus, "Updating password...", "info");
    try {
      const res = await fetch(`${API_AUTH_BASE}/set-password`, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${getAuthToken()}`
        },
        body: JSON.stringify({ currentPassword, newPassword })
      });
      const data = await readJsonSafe(res, "Could not update password.");
      if (!res.ok) throw new Error(data.error || "Could not update password.");
      setBoxStatus(changePwdStatus, "Password updated successfully!", "success");
      changePwdForm.reset();
    } catch (err) {
      setBoxStatus(changePwdStatus, err.message, "error");
    }
  });

  logoutBtn?.addEventListener("click", async () => {
    const token = getAuthToken();
    try {
      await fetch(`${API_AUTH_BASE}/logout`, {
        method: "POST",
        headers: token ? { Authorization: `Bearer ${token}` } : {}
      });
    } catch {
      // Clear local session regardless
    }
    clearSession();
    showSignedOutUI();
    showToast("Signed out safely");
  });

  await syncAuthState();

  const form = document.querySelector(".review-form");
  const collegeInput = document.getElementById("collegeName");
  const collegeOptions = document.getElementById("collegeOptions");
  const customDropdown = document.getElementById("reviewCollegeDropdown");
  const collegeCodeInput = document.getElementById("collegeAisheCode");
  const selectedBadge = document.getElementById("selectedCollegeBadge");
  const status = document.getElementById("reviewStatus");
  const submitButton = document.getElementById("submitReviewButton");
  const ratedCountBadge = document.getElementById("ratedCountBadge");

  if (!form || !collegeInput || !collegeCodeInput || !status || !submitButton) {
    console.error("UniLens review form: required HTML elements are missing.");
    return;
  }

  const metricIds = [
    "overallRating",
    "placementScore",
    "labsScore",
    "facultyScore",
    "studentSupportScore",
    "infrastructureScore"
  ];

  // Enrollment status toggle (Currently Studying vs Passed Out / Alumni)
  const enrollmentHidden = document.getElementById("enrollmentStatus");
  document.querySelectorAll(".enrollment-btn[data-status]").forEach(btn => {
    btn.addEventListener("click", () => {
      document.querySelectorAll(".enrollment-btn[data-status]").forEach(b => {
        b.classList.remove("active");
        b.setAttribute("aria-pressed", "false");
      });
      btn.classList.add("active");
      btn.setAttribute("aria-pressed", "true");
      if (enrollmentHidden) enrollmentHidden.value = btn.dataset.status || "CURRENTLY_STUDYING";
    });
  });

  function getScoreLabel(score) {
    if (!Number.isFinite(score)) return "—";
    if (score >= 4.5) return "Excellent";
    if (score >= 3.8) return "Strong";
    if (score >= 3.0) return "Average";
    if (score >= 2.0) return "Below avg";
    return "Poor";
  }

  function refreshRatedCount() {
    const count = metricIds.filter(id => {
      const val = Number(document.getElementById(id)?.value);
      return Number.isFinite(val) && val >= 1 && val <= 5;
    }).length;
    if (ratedCountBadge) ratedCountBadge.textContent = `${count} / 6 rated`;
  }

  function updateMetricLabel(id) {
    const input = document.getElementById(id);
    const tag = document.querySelector(`[data-vibe-for="${id}"]`);
    const raw = input?.value ?? "";
    const val = raw === "" ? NaN : Number(raw);
    if (tag) {
      tag.textContent = getScoreLabel(val);
      tag.classList.toggle("is-rated", Number.isFinite(val) && val >= 1 && val <= 5);
    }
    refreshRatedCount();
  }

  document.querySelectorAll(".rating-range[data-sync]").forEach(slider => {
    const id = slider.dataset.sync;
    const numInput = document.getElementById(id);
    if (!numInput) return;

    slider.addEventListener("input", () => {
      numInput.value = Number(slider.value).toFixed(1);
      updateMetricLabel(id);
    });

    numInput.addEventListener("input", () => {
      const val = Number(numInput.value);
      if (Number.isFinite(val) && val >= 1 && val <= 5) {
        slider.value = String(val);
      }
      updateMetricLabel(id);
    });
  });

  function attachCounter(textareaId, counterId) {
    const ta = document.getElementById(textareaId);
    const counter = document.getElementById(counterId);
    if (!ta || !counter) return;
    const update = () => { counter.textContent = `${ta.value.length} / 2000`; };
    ta.addEventListener("input", update);
    update();
  }
  attachCounter("practicalRealitySummary", "practicalCounter");
  attachCounter("strengthsComplaints", "strengthsCounter");

  function setStatus(message, kind = "info") {
    status.textContent = message;
    status.className = "review-status-pill";
    if (message) {
      status.classList.add(kind === "success" ? "is-success" : kind === "error" ? "is-error" : "is-info");
    }
  }

  const collegesByLabel = new Map();
  let searchTimer;
  let searchRequestNumber = 0;
  let selectedCollegeLabel = "";

  // Clean student-friendly label: ONLY Name + City/District (no AISHE code dump!)
  function makeCollegeLabel(college) {
    const city = college.district || college.state || "";
    return [college.name, city].filter(Boolean).join(", ");
  }

  function hideCustomDropdown() {
    if (customDropdown) {
      customDropdown.style.display = "none";
      customDropdown.replaceChildren();
    }
  }

  function clearCollegeSelection() {
    collegeCodeInput.value = "";
    selectedCollegeLabel = "";
    if (selectedBadge) {
      selectedBadge.textContent = "Pick your college or university from the list below.";
      selectedBadge.style.color = "";
    }
  }

  function selectCollege(college, label) {
    selectedCollegeLabel = label;
    collegeInput.value = label;
    collegeCodeInput.value = college.aisheCode;
    collegesByLabel.set(label, college.aisheCode);
    if (selectedBadge) {
      const city = college.district || college.state || "";
      selectedBadge.textContent = `Selected: ${college.name}${city ? `, ${city}` : ""}`;
      selectedBadge.style.color = "var(--accent-emerald)";
    }
    hideCustomDropdown();
    setStatus("College selected and ready!", "info");
  }

  async function searchColleges(query) {
    const thisRequest = ++searchRequestNumber;
    const trimmed = query.trim();

    // Never wipe a valid selection if input already matches what the user picked
    if (selectedCollegeLabel && trimmed === selectedCollegeLabel && collegeCodeInput.value) {
      hideCustomDropdown();
      return;
    }

    collegesByLabel.clear();
    if (collegeOptions) collegeOptions.replaceChildren();
    clearCollegeSelection();

    if (trimmed.length < 2) {
      hideCustomDropdown();
      return;
    }

    setStatus("Searching...", "info");

    try {
      const url = new URL(`${API_BASE}/search`);
      url.searchParams.set("name", trimmed);
      const colleges = await apiGet(url);
      if (thisRequest !== searchRequestNumber) return;

      if (customDropdown) customDropdown.replaceChildren();

      const validColleges = (colleges || []).filter(c => c.aisheCode && c.name);
      validColleges.slice(0, 12).forEach(college => {
        const label = makeCollegeLabel(college);
        collegesByLabel.set(label, college.aisheCode);

        if (collegeOptions) {
          const opt = document.createElement("option");
          opt.value = label;
          collegeOptions.appendChild(opt);
        }

        if (customDropdown) {
          const item = document.createElement("button");
          item.type = "button";
          item.className = "suggest-item";
          const main = document.createElement("div");
          main.className = "suggest-item-main";
          const t = document.createElement("span");
          t.className = "suggest-item-title";
          t.textContent = college.name;
          const s = document.createElement("span");
          s.className = "suggest-item-sub";
          const city = college.district || college.state || "India";
          const isUni = college.institutionType === "University" || college.collegeType === "University";
          s.textContent = `${city}${isUni ? " · University" : ""}`;
          main.append(t, s);
          item.appendChild(main);
          item.addEventListener("mousedown", e => {
            e.preventDefault();
            selectCollege(college, label);
          });
          item.addEventListener("click", () => selectCollege(college, label));
          customDropdown.appendChild(item);
        }
      });

      if (customDropdown && validColleges.length > 0) {
        customDropdown.style.display = "block";
      } else {
        hideCustomDropdown();
      }

      setStatus(
        validColleges.length ? "Tap your college or university from the list." : "No matching colleges found.",
        validColleges.length ? "info" : "error"
      );
    } catch (error) {
      console.error("UniLens review college search error:", error);
      if (thisRequest === searchRequestNumber) {
        setStatus(
          IS_LOCAL_HOST
            ? "Could not search colleges. Ensure backend is running on localhost:8080."
            : "Could not search colleges right now. Please retry in a moment.",
          "error"
        );
      }
    }
  }

  collegeInput.addEventListener("input", () => {
    const val = collegeInput.value.trim();
    if (selectedCollegeLabel && val === selectedCollegeLabel && collegeCodeInput.value) {
      return;
    }
    clearCollegeSelection();
    setStatus("");
    clearTimeout(searchTimer);
    searchTimer = setTimeout(() => searchColleges(collegeInput.value), 240);
  });

  collegeInput.addEventListener("change", () => {
    const val = collegeInput.value.trim();
    if (selectedCollegeLabel && val === selectedCollegeLabel && collegeCodeInput.value) {
      return;
    }
    const matchedCode = collegesByLabel.get(val);
    if (matchedCode) {
      collegeCodeInput.value = matchedCode;
      selectedCollegeLabel = val;
      setStatus("College selected and ready!", "info");
    }
  });

  document.addEventListener("click", event => {
    if (customDropdown && !customDropdown.contains(event.target) && !collegeInput.contains(event.target)) {
      hideCustomDropdown();
    }
  });

  // Seamless prefill from college profile
  const params = new URLSearchParams(window.location.search);
  const preId = params.get("collegeId");
  const preName = params.get("collegeName");
  if (preId && preName) {
    try {
      const college = await apiGet(`${API_BASE}/${encodeURIComponent(preId)}`);
      if (college && college.aisheCode) {
        const label = makeCollegeLabel(college);
        selectCollege(college, label);
      }
    } catch (error) {
      console.error("Could not prefill selected college:", error);
    }
  }

  // Fallback resolver if the user typed an exact name or pasted a full label without clicking
  async function resolveCollegeCodeIfNeeded() {
    if (collegeCodeInput.value) return collegeCodeInput.value;
    const raw = collegeInput.value.trim();
    if (raw.length < 2) return "";

    // 1. Check if raw already exists in collegesByLabel (case-insensitive)
    for (const [label, code] of collegesByLabel.entries()) {
      if (label.toLowerCase() === raw.toLowerCase()) {
        collegeCodeInput.value = code;
        selectedCollegeLabel = label;
        return code;
      }
    }

    // 2. Check if user pasted a label containing an AISHE code like U-0747 or C-10342
    const codeMatch = raw.match(/\b([UC]-\d{3,6})\b/i);
    if (codeMatch) {
      try {
        const found = await apiGet(`${API_BASE}/${encodeURIComponent(codeMatch[1].toUpperCase())}`);
        if (found && found.aisheCode) {
          selectCollege(found, makeCollegeLabel(found));
          return found.aisheCode;
        }
      } catch {
        // Fall through to name search
      }
    }

    // 3. Query backend using the clean name part (before any comma or dash)
    const namePart = raw.split(/[,—]/)[0].trim();
    if (namePart.length >= 2) {
      try {
        const matches = await apiGet(`${API_BASE}/search?name=${encodeURIComponent(namePart)}`);
        if (Array.isArray(matches) && matches.length > 0) {
          const exact = matches.find(m => (m.name || "").toLowerCase() === namePart.toLowerCase()) || matches[0];
          if (exact && exact.aisheCode) {
            selectCollege(exact, makeCollegeLabel(exact));
            return exact.aisheCode;
          }
        }
      } catch {
        // Leave empty
      }
    }
    return "";
  }

  form.addEventListener("submit", async event => {
    event.preventDefault();
    const collegeAisheCode = await resolveCollegeCodeIfNeeded();

    if (!collegeAisheCode) {
      setStatus("Could not find that college or university. Type its name and pick from the list.", "error");
      collegeInput.focus();
      return;
    }

    const declarationChecked = document.getElementById("declarationCheckbox")?.checked ?? true;
    const enrollmentStatus = document.getElementById("enrollmentStatus")?.value || "CURRENTLY_STUDYING";
    const batchYear = document.getElementById("batchYear")?.value.trim() || "";

    const payload = {
      collegeAisheCode,
      courseName: document.getElementById("courseName").value.trim(),
      enrollmentStatus,
      batchYear,
      declarationAccepted: declarationChecked,
      overallRating: Number(document.getElementById("overallRating").value),
      placementScore: Number(document.getElementById("placementScore").value),
      labsScore: Number(document.getElementById("labsScore").value),
      facultyScore: Number(document.getElementById("facultyScore").value),
      studentSupportScore: Number(document.getElementById("studentSupportScore").value),
      infrastructureScore: Number(document.getElementById("infrastructureScore").value),
      practicalRealitySummary: document.getElementById("practicalRealitySummary").value.trim(),
      strengthsComplaints: document.getElementById("strengthsComplaints").value.trim()
    };

    if (!payload.courseName || payload.courseName.length < 2) {
      setStatus("Please enter the course you are studying or passed from.", "error");
      document.getElementById("courseName")?.focus();
      return;
    }

    if (!declarationChecked) {
      setStatus("Please confirm you personally study or passed out from this college in this course.", "error");
      return;
    }

    const scores = [
      payload.overallRating,
      payload.placementScore,
      payload.labsScore,
      payload.facultyScore,
      payload.studentSupportScore,
      payload.infrastructureScore
    ];

    if (scores.some(s => !Number.isFinite(s) || s < 1 || s > 5)) {
      setStatus("All six ratings must be between 1.0 and 5.0.", "error");
      return;
    }

    if (!payload.practicalRealitySummary && !payload.strengthsComplaints) {
      setStatus("Provide at least one written observation.", "error");
      return;
    }

    submitButton.disabled = true;
    submitButton.textContent = "Submitting...";
    setStatus("Submitting your review for moderation...", "info");

    try {
      const token = getAuthToken();
      if (!token) {
        setStatus("Please sign in to submit your review.", "error");
        showSignedOutUI();
        return;
      }

      const response = await fetch(REVIEW_API, {
        method: "POST",
        headers: {
          "Content-Type": "application/json",
          Authorization: `Bearer ${token}`
        },
        body: JSON.stringify(payload)
      });
      const result = await readJsonSafe(response, "Review submission failed.");

      if (response.status === 401) {
        clearSession();
        showSignedOutUI();
        throw new Error(result.error || "Session expired. Please sign in again.");
      }

      if (!response.ok) {
        throw new Error(result.error || "Review submission failed.");
      }

      launchConfetti();
      status.className = "review-status-pill is-success";
      status.innerHTML = `Your review is now live on <a href="reviews.html" style="font-weight:700;text-decoration:underline;color:inherit;">Student Reviews &rarr;</a> (Rating averages update after moderation.)`;

      form.reset();
      collegeCodeInput.value = "";
      if (collegeOptions) collegeOptions.replaceChildren();
      collegesByLabel.clear();
      clearCollegeSelection();
      metricIds.forEach(updateMetricLabel);
      document.getElementById("practicalCounter").textContent = "0 / 2000";
      document.getElementById("strengthsCounter").textContent = "0 / 2000";
      searchRequestNumber++;
    } catch (error) {
      console.error("UniLens review submission error:", error);
      setStatus(error.message || "Could not submit your review. Check backend connection.", "error");
    } finally {
      submitButton.disabled = false;
      submitButton.textContent = "Submit Review →";
    }
  });
}

/* =========================================================
   SHARED HELP CONTACT & T&C FOOTER / MODALS (ALL PAGES)
   ========================================================= */

const TC_ITEMS = [
  "We do not provide student info to any university or organisation",
  "All student data is secure",
  "Fully student friendly",
  "All reviews are verified",
  "College info is collected from official govt site AISHE"
];

function initSupportAndTerms() {
  // Build shared Help & T&C modals once
  const helpModal = document.createElement("div");
  helpModal.className = "ul-modal-backdrop";
  helpModal.id = "helpModal";
  helpModal.setAttribute("role", "dialog");
  helpModal.setAttribute("aria-modal", "true");
  helpModal.setAttribute("aria-labelledby", "helpModalTitle");
  helpModal.innerHTML = `
    <div class="ul-modal">
      <div class="ul-modal-head">
        <div>
          <span class="pill-badge" style="margin-bottom:6px;">Support</span>
          <h3 id="helpModalTitle" style="font-size:1.35rem;">Need Help?</h3>
        </div>
        <button type="button" class="btn btn-ghost small-btn" data-close-modal="helpModal">Close</button>
      </div>
      <p class="text-muted" style="font-size:0.9rem;">
        Have a question, found wrong college data, or want to report a bug? Reach out directly:
      </p>
      <a class="ul-contact-row" href="mailto:Mohitsingh2118@hotmail.com">
        <div>
          <div class="mono" style="font-size:0.69rem;color:var(--text-faint);text-transform:uppercase;">Email</div>
          <div style="font-weight:600;font-size:0.92rem;">Mohitsingh2118@hotmail.com</div>
        </div>
        <span class="tag">Email &rarr;</span>
      </a>
      <a class="ul-contact-row" href="https://github.com/Mohit143245" target="_blank" rel="noopener noreferrer">
        <div>
          <div class="mono" style="font-size:0.69rem;color:var(--text-faint);text-transform:uppercase;">GitHub</div>
          <div style="font-weight:600;font-size:0.92rem;">github.com/Mohit143245</div>
        </div>
        <span class="tag">Open &nearr;</span>
      </a>
    </div>
  `;

  const tcModal = document.createElement("div");
  tcModal.className = "ul-modal-backdrop";
  tcModal.id = "tcModal";
  tcModal.setAttribute("role", "dialog");
  tcModal.setAttribute("aria-modal", "true");
  tcModal.setAttribute("aria-labelledby", "tcModalTitle");
  tcModal.innerHTML = `
    <div class="ul-modal">
      <div class="ul-modal-head">
        <div>
          <span class="pill-badge pill-badge-fresh" style="margin-bottom:6px;">Terms &amp; Privacy</span>
          <h3 id="tcModalTitle" style="font-size:1.35rem;">UniLens T&amp;C</h3>
        </div>
        <button type="button" class="btn btn-ghost small-btn" data-close-modal="tcModal">Close</button>
      </div>
      <ul class="ul-tc-list">
        ${TC_ITEMS.map(item => `<li>${escapeHTML(item)}</li>`).join("")}
      </ul>
      <p class="text-muted" style="font-size:0.78rem;">
        Submitted reviews are moderated before affecting public ratings. Student account details are never published or sold.
      </p>
    </div>
  `;

  document.body.append(helpModal, tcModal);

  function openModal(id) {
    document.getElementById(id)?.classList.add("open");
  }
  function closeModal(id) {
    document.getElementById(id)?.classList.remove("open");
  }

  document.querySelectorAll("[data-close-modal]").forEach(btn => {
    btn.addEventListener("click", () => closeModal(btn.dataset.closeModal));
  });
  [helpModal, tcModal].forEach(backdrop => {
    backdrop.addEventListener("click", e => {
      if (e.target === backdrop) backdrop.classList.remove("open");
    });
  });
  document.addEventListener("keydown", e => {
    if (e.key === "Escape") {
      helpModal.classList.remove("open");
      tcModal.classList.remove("open");
    }
  });

  // Append Help + T&C buttons + full bullet promise strip to existing footer (or create subtle footer for cover/match)
  const footer = document.querySelector(".site-footer");
  if (footer) {
    const inner = footer.querySelector(".footer-inner");
    const linksWrap = inner?.querySelector(".footer-links");
    if (linksWrap) {
      const helpBtn = document.createElement("button");
      helpBtn.type = "button";
      helpBtn.className = "footer-action-btn";
      helpBtn.textContent = "Help";
      helpBtn.addEventListener("click", () => openModal("helpModal"));

      const tcBtn = document.createElement("button");
      tcBtn.type = "button";
      tcBtn.className = "footer-action-btn";
      tcBtn.textContent = "T&C";
      tcBtn.addEventListener("click", () => openModal("tcModal"));

      linksWrap.append(helpBtn, tcBtn);
    }

    const container = footer.querySelector(".container") || footer;
    const tcBar = document.createElement("div");
    tcBar.className = "unilens-tc-bar";
    tcBar.innerHTML = `
      <span class="mono" style="font-size:0.68rem;color:var(--text-faint);letter-spacing:0.08em;text-transform:uppercase;">Terms &amp; Student Privacy</span>
      <ul class="unilens-tc-bullets">
        ${TC_ITEMS.map(item => `<li>${escapeHTML(item)}</li>`).join("")}
      </ul>
    `;
    container.appendChild(tcBar);
  } else {
    // Minimal floating Help + T&C bar on full-screen pages (cover.html, match.html)
    const compact = document.createElement("div");
    compact.style.cssText = "display:flex;justify-content:center;align-items:center;gap:10px;flex-wrap:wrap;padding:0 16px 20px;";
    const helpBtn = document.createElement("button");
    helpBtn.type = "button";
    helpBtn.className = "footer-action-btn";
    helpBtn.textContent = "Help";
    helpBtn.addEventListener("click", () => openModal("helpModal"));

    const tcBtn = document.createElement("button");
    tcBtn.type = "button";
    tcBtn.className = "footer-action-btn";
    tcBtn.textContent = "T&C";
    tcBtn.addEventListener("click", () => openModal("tcModal"));

    compact.append(helpBtn, tcBtn);
    document.body.appendChild(compact);
  }
}

/* =========================================================
   PUBLIC STUDENT REVIEWS PAGE & SHARED REVIEW CARD
   ========================================================= */

function formatShortDate(iso) {
  if (!iso) return "";
  try {
    return new Date(iso).toLocaleDateString("en-IN", { day: "numeric", month: "short", year: "numeric" });
  } catch {
    return "";
  }
}

function renderAgreeStars(count) {
  const filled = Math.min(5, Math.max(0, count > 0 ? Math.min(5, Math.ceil(count / 2)) : 0));
  return "★".repeat(filled) + "☆".repeat(5 - filled);
}

function createPublicReviewCard(review, options = { showCollegeLink: true }) {
  const card = document.createElement("article");
  card.className = "glass-card review-public-card no-lift";

  const head = document.createElement("div");
  head.className = "review-public-head";

  const reviewerRow = document.createElement("div");
  reviewerRow.className = "review-reviewer-row";

  const avatar = document.createElement("div");
  avatar.className = "review-reviewer-avatar";
  avatar.textContent = getCollegeInitials(review.reviewerName || "S").slice(0, 1);

  const nameBlock = document.createElement("div");
  const nameEl = document.createElement("div");
  nameEl.style.fontWeight = "600";
  nameEl.style.fontSize = "0.92rem";
  nameEl.style.color = "var(--ink)";
  // ONLY reviewer name is displayed — email is NEVER returned or shown
  nameEl.textContent = review.reviewerName || "Verified Student";

  const metaLine = document.createElement("div");
  metaLine.className = "text-muted mono";
  metaLine.style.fontSize = "0.69rem";
  const dateStr = formatShortDate(review.createdAt);
  metaLine.textContent = dateStr || "Community Review";

  nameBlock.append(nameEl, metaLine);
  reviewerRow.append(avatar, nameBlock);

  const overall = document.createElement("span");
  overall.className = "review-overall-badge";
  const ovScore = Number(review.overallRating);
  overall.textContent = `★ ${Number.isFinite(ovScore) ? ovScore.toFixed(1) : "—"}`;

  head.append(reviewerRow, overall);
  card.appendChild(head);

  if (options.showCollegeLink && review.collegeName) {
    const colLink = document.createElement("a");
    colLink.className = "review-college-link";
    colLink.href = createCollegeUrl({ aisheCode: review.collegeAisheCode, name: review.collegeName });
    colLink.textContent = review.collegeName;
    card.appendChild(colLink);
  }

  const badges = document.createElement("div");
  badges.className = "tags";

  const isAlumni = review.enrollmentStatus === "ALUMNI";
  const statusTag = document.createElement("span");
  statusTag.className = isAlumni ? "tag tag-accent" : "tag tag-emerald";
  statusTag.textContent = isAlumni ? "Passed Out · Alumni" : "Currently Studying";
  badges.appendChild(statusTag);

  if (review.courseName) {
    const cTag = document.createElement("span");
    cTag.className = "tag";
    cTag.textContent = review.courseName;
    badges.appendChild(cTag);
  }

  if (review.batchYear) {
    const bTag = document.createElement("span");
    bTag.className = "tag mono";
    bTag.textContent = `Batch ${review.batchYear}`;
    badges.appendChild(bTag);
  }

  card.appendChild(badges);

  // 5 dimension mini-scores strip
  const scoreItems = [
    ["Placements", review.placementScore],
    ["Labs", review.labsScore],
    ["Faculty", review.facultyScore],
    ["Support", review.studentSupportScore],
    ["Infra", review.infrastructureScore]
  ];
  const scoreStrip = document.createElement("div");
  scoreStrip.className = "review-scores-strip";
  scoreItems.forEach(([label, val]) => {
    const cell = document.createElement("div");
    cell.className = "review-score-cell";
    const num = Number(val);
    cell.innerHTML = `<span>${label}</span><strong>${Number.isFinite(num) ? num.toFixed(1) : "—"}</strong>`;
    scoreStrip.appendChild(cell);
  });
  card.appendChild(scoreStrip);

  if (review.practicalRealitySummary) {
    const p = document.createElement("div");
    p.className = "review-obs-block";
    p.innerHTML = `<span class="review-obs-label">Practical Reality</span>`;
    const txt = document.createElement("span");
    txt.textContent = review.practicalRealitySummary;
    p.appendChild(txt);
    card.appendChild(p);
  }

  if (review.strengthsComplaints) {
    const p = document.createElement("div");
    p.className = "review-obs-block";
    p.innerHTML = `<span class="review-obs-label">Strengths &amp; Concerns</span>`;
    const txt = document.createElement("span");
    txt.textContent = review.strengthsComplaints;
    p.appendChild(txt);
    card.appendChild(p);
  }

  // Footer: Agree star button + count
  const foot = document.createElement("div");
  foot.className = "review-public-foot";

  const agreeBtn = document.createElement("button");
  agreeBtn.type = "button";
  agreeBtn.className = `agree-star-btn ${review.viewerAgreed ? "agreed" : ""}`;
  if (review.isOwnReview) {
    agreeBtn.disabled = true;
    agreeBtn.title = "You cannot agree with your own review";
  }

  let count = Number(review.agreeCount || 0);
  let agreed = Boolean(review.viewerAgreed);

  function paintAgree() {
    agreeBtn.classList.toggle("agreed", agreed);
    agreeBtn.innerHTML = `<span class="agree-stars-mini" aria-hidden="true">${agreed ? "★" : "☆"}</span><span>${agreed ? "Agreed" : "Agree"}</span><span class="mono">(${count})</span>`;
  }
  paintAgree();

  agreeBtn.addEventListener("click", async () => {
    const token = getAuthToken();
    if (!token) {
      showToast("Sign in on Write Review to agree with a student review!");
      return;
    }
    agreeBtn.disabled = true;
    try {
      const res = await fetch(`${REVIEW_API}/${encodeURIComponent(review.id)}/agree`, {
        method: "POST",
        headers: { Authorization: `Bearer ${token}` }
      });
      const data = await res.json().catch(() => ({}));
      if (res.status === 401) {
        clearSession();
        showToast("Please sign in again to agree.");
        return;
      }
      if (!res.ok) throw new Error(data.error || "Could not update vote.");
      count = Number(data.agreeCount || 0);
      agreed = Boolean(data.viewerAgreed);
      paintAgree();
      const starsMini = foot.querySelector(".js-stars-pattern");
      if (starsMini) {
        starsMini.textContent = count > 0 ? `${renderAgreeStars(count)} · ${count} agreed` : "Be first to agree";
      }
      showToast(agreed ? "Marked as accurate!" : "Removed your agreement");
    } catch (err) {
      showToast(err.message);
    } finally {
      agreeBtn.disabled = Boolean(review.isOwnReview);
    }
  });

  const agreeNote = document.createElement("span");
  agreeNote.className = "mono js-stars-pattern";
  agreeNote.style.fontSize = "0.72rem";
  agreeNote.style.color = "var(--text-faint)";
  agreeNote.textContent = count > 0 ? `${renderAgreeStars(count)} · ${count} agreed` : "Be first to agree";

  foot.append(agreeBtn, agreeNote);
  card.appendChild(foot);

  return card;
}

async function initReviewsPage() {
  const grid = document.getElementById("publicReviewsGrid");
  const searchInput = document.getElementById("reviewsSearchInput");
  const courseFilter = document.getElementById("reviewsCourseFilter");
  const statusFilter = document.getElementById("reviewsStatusFilter");
  const sortSelect = document.getElementById("reviewsSortSelect");
  const countText = document.getElementById("reviewsCountText");

  if (!grid) return;

  // Populate query param if arriving from a college page
  const preQ = new URLSearchParams(window.location.search).get("q");
  if (preQ && searchInput) searchInput.value = preQ;

  // Load distinct courses for dropdown
  apiGet(`${REVIEW_API}/courses`)
    .then(data => {
      const courses = Array.isArray(data.courses) ? data.courses : [];
      courses.forEach(c => {
        const opt = document.createElement("option");
        opt.value = c;
        opt.textContent = c;
        courseFilter?.appendChild(opt);
      });
    })
    .catch(() => {});

  let debounceTimer;
  async function loadReviews() {
    if (countText) countText.textContent = "Loading student reviews...";
    const url = new URL(`${REVIEW_API}/public`);
    if (searchInput?.value.trim()) url.searchParams.set("q", searchInput.value.trim());
    if (courseFilter?.value && courseFilter.value !== "all") url.searchParams.set("course", courseFilter.value);
    if (statusFilter?.value && statusFilter.value !== "all") url.searchParams.set("status", statusFilter.value);
    if (sortSelect?.value) url.searchParams.set("sort", sortSelect.value);

    try {
      const token = getAuthToken();
      const res = await fetch(url, { headers: token ? { Authorization: `Bearer ${token}` } : {} });
      const data = await res.json();
      const reviews = Array.isArray(data.reviews) ? data.reviews : [];

      if (countText) {
        countText.textContent = `${reviews.length} public student review${reviews.length === 1 ? "" : "s"}`;
      }

      grid.replaceChildren();
      if (!reviews.length) {
        const cta = document.createElement("a");
        cta.href = "review.html";
        cta.className = "btn btn-primary small-btn";
        cta.textContent = "Write First Review";
        showStateCard(
          grid,
          ICONS.msg,
          "No matching reviews yet",
          "Once students sign in and share their real college experiences, they appear here publicly — with emails kept completely private.",
          cta
        );
        return;
      }

      reviews.forEach(r => grid.appendChild(createPublicReviewCard(r, { showCollegeLink: true })));
    } catch {
      if (countText) countText.textContent = "Could not load reviews";
      showStateCard(
        grid,
        ICONS.plug,
        "Backend not reachable",
        IS_LOCAL_HOST
          ? "Start Spring Boot on http://localhost:8080 and Neo4j to view public student reviews."
          : "The UniLens backend service is unavailable right now. Please retry in a moment."
      );
    }
  }

  searchInput?.addEventListener("input", () => {
    clearTimeout(debounceTimer);
    debounceTimer = setTimeout(loadReviews, 220);
  });
  courseFilter?.addEventListener("change", loadReviews);
  statusFilter?.addEventListener("change", loadReviews);
  sortSelect?.addEventListener("change", loadReviews);

  await loadReviews();
}

/* =========================================================
   BOOT
   ========================================================= */

document.addEventListener("DOMContentLoaded", () => {
  initTheme();
  initSpotlightCards();
  initScrollReveals();
  updateCompareNavBadge();
  initSupportAndTerms();

  const page = document.body?.dataset?.page;
  if (page === "home") initHomePage();
  if (page === "college") initCollegePage();
  if (page === "compare") initComparePage();
  if (page === "match") initMatchPage();
  if (page === "review") initReviewPage();
  if (page === "reviews") initReviewsPage();
});
