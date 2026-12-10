// Zajednički delovi interfejsa: header, admin meni, crtež patike, poruke.
import { CONFIG } from "./config.js";
import { currentUser, clearSession, isAdmin } from "./auth.js";

export function esc(value) {
  return String(value ?? "")
    .replace(/&/g, "&amp;")
    .replace(/</g, "&lt;")
    .replace(/>/g, "&gt;")
    .replace(/"/g, "&quot;")
    .replace(/'/g, "&#39;");
}

export function $(sel, root = document) {
  return root.querySelector(sel);
}

export function initials(first, last) {
  return ((first || "").charAt(0) + (last || "").charAt(0)).toUpperCase() || "?";
}

const SHOE_COLORS = [
  ["#111111", "#F7F6F3"], ["#F2EFEA", "#2B2A28"], ["#6B6259", "#F2EFEA"],
  ["#3B4038", "#EDEAE4"], ["#D9D4CB", "#111111"], ["#5A2E2A", "#EDEAE4"],
];

// Crtež patike kada artikal nema sliku (npr. sintetički podaci iz seed-a).
export function shoeSvg(seed = 0, style = "") {
  const [shoe, sole] = SHOE_COLORS[Math.abs(seed) % SHOE_COLORS.length];
  return `<svg viewBox="0 0 126 64" style="${style}" aria-hidden="true">
    <path d="M10 44c0-8 6-13 14-15l22-7c6-2 10-7 13-13h11c2 8 10 14 22 17l14 4c7 2 10 7 10 12v4H10z" fill="${shoe}"/>
    <rect x="10" y="46" width="106" height="8" rx="2" fill="${sole}"/>
    <path d="M24 39h86" stroke="${sole}" stroke-width="1" stroke-dasharray="2 3" opacity=".7"/>
    <path d="M48 24l5 7M55 21l5 7M62 18l5 7" stroke="${sole}" stroke-width="1.6" stroke-linecap="round"/>
  </svg>`;
}

export function imageOrShoe(url, seed, alt = "") {
  return url ? `<img src="${esc(url)}" alt="${esc(alt)}" loading="lazy">` : shoeSvg(seed);
}

function mockBanner() {
  return CONFIG.MOCK ? `<div class="mock-banner">Demo mode: sample data, no backend connected</div>` : "";
}

export function renderHeader(active) {
  const user = currentUser();
  const el = document.getElementById("site-header");
  if (!el) return;
  const account = user
    ? `<button class="link-btn" id="logout" type="button">Sign out</button>
       <span class="avatar" title="${esc(user.firstName + " " + user.lastName)}">${
         user.avatarUrl ? `<img src="${esc(user.avatarUrl)}" alt="">` : esc(initials(user.firstName, user.lastName))
       }</span>`
    : `<a class="btn" href="/auth.html">Sign in</a>`;
  el.innerHTML = `${mockBanner()}
    <header class="site-header">
      <div class="inner">
        <nav class="site-nav" aria-label="Main">
          <a href="/index.html" class="${active === "catalogue" ? "active" : ""}">Catalogue</a>
          ${isAdmin() ? `<a href="/admin/users.html">Admin</a>` : ""}
        </nav>
        <a href="/index.html" class="wordmark">ONLYKICKS<span>.</span></a>
        <div class="account">${account}</div>
      </div>
    </header>`;
  const out = document.getElementById("logout");
  if (out) out.addEventListener("click", () => { clearSession(); location.href = "/index.html"; });
}

export function renderAdminSide(active) {
  const el = document.getElementById("admin-side");
  if (!el) return;
  const items = [
    ["users", "/admin/users.html", "Users"],
    ["factories", "/admin/factories.html", "Factories"],
    ["sneakers", "/admin/sneaker-form.html", "Sneakers"],
    ["production", "/admin/production.html", "Production"],
  ];
  el.innerHTML = `
    <div style="display:flex;flex-direction:column;gap:6px">
      <a href="/index.html" class="wordmark">ONLYKICKS<span>.</span></a>
      <span class="lbl">Admin</span>
    </div>
    <nav class="admin-nav" aria-label="Admin">
      ${items.map(([key, href, label]) => `<a href="${href}" class="${key === active ? "active" : ""}">${label}</a>`).join("")}
    </nav>
    <a href="/index.html" class="back">← Back to store</a>`;
  if (CONFIG.MOCK) document.body.insertAdjacentHTML("afterbegin", mockBanner());
}

let toastTimer;
export function toast(message, isError = false) {
  let el = document.querySelector(".toast");
  if (!el) {
    el = document.createElement("div");
    el.className = "toast";
    el.setAttribute("role", "status");
    document.body.appendChild(el);
  }
  el.textContent = message;
  el.classList.toggle("error", isError);
  el.hidden = false;
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => { el.hidden = true; }, 3500);
}

export function formatDate(iso) {
  if (!iso) return "";
  return new Date(iso).toLocaleDateString("en-GB", { day: "numeric", month: "short", year: "numeric" });
}

export function timeAgo(iso) {
  const s = Math.floor((Date.now() - new Date(iso).getTime()) / 1000);
  if (s < 60) return "just now";
  if (s < 3600) return Math.floor(s / 60) + " min ago";
  if (s < 86400) return Math.floor(s / 3600) + " h ago";
  if (s < 172800) return "yesterday";
  return formatDate(iso);
}

export function formatNumber(n) {
  return Number(n || 0).toLocaleString("en-US");
}

export function debounce(fn, ms = 300) {
  let t;
  return (...args) => { clearTimeout(t); t = setTimeout(() => fn(...args), ms); };
}

// Označi deo teksta koji se poklapa sa pretragom (bezbedno, posle escape-a).
export function highlight(text, q) {
  const safe = esc(text);
  if (!q) return safe;
  const i = String(text).toLowerCase().indexOf(q.toLowerCase());
  if (i < 0) return safe;
  return esc(text.slice(0, i)) + "<mark>" + esc(text.slice(i, i + q.length)) + "</mark>" + esc(text.slice(i + q.length));
}
