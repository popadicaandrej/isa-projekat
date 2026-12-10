import { api, qs } from "../api.js";
import { CONFIG } from "../config.js";
import { requireAdmin } from "../auth.js";
import { renderAdminSide, $, esc, debounce } from "../ui.js";

if (requireAdmin()) {
  renderAdminSide("production");

  const TITLES = { "1d": "last 24 hours", "3d": "last 3 days", "7d": "last 7 days", "30d": "last 30 days", "6M": "last 6 months", "1y": "last 12 months" };
  const BARS = { "1d": 24, "3d": 12, "7d": 7, "30d": 30, "6M": 26, "1y": 12 };
  const state = { period: "1d", sneaker: null, options: [] };

  // Grafana dashboard (uid = CONFIG.GRAFANA_DASHBOARD_UID) treba da ima promenljivu "sneaker".
  // Prazna vrednost znači sve patike. Panel 1 prikazuje broj proizvedenih pari.
  function grafanaUrl() {
    const p = new URLSearchParams({
      orgId: "1",
      from: "now-" + state.period,
      to: "now",
      "var-sneaker": state.sneaker ? String(state.sneaker.id) : "",
      panelId: "1",
      theme: "light",
    });
    return CONFIG.GRAFANA_URL + "/d-solo/" + CONFIG.GRAFANA_DASHBOARD_UID + "/production?" + p.toString();
  }

  function render() {
    $("#chartTitle").textContent = "Pairs produced · " + TITLES[state.period];
    $("#filterLabel").textContent = state.sneaker ? state.sneaker.name : "All sneakers";
    $("#clearSneaker").hidden = !state.sneaker;
    document.querySelectorAll("#periods button").forEach((b) => b.classList.toggle("on", b.dataset.p === state.period));
    if (CONFIG.MOCK) {
      $("#mockChart").hidden = false;
      const n = BARS[state.period];
      const seed = state.sneaker ? state.sneaker.id : 0;
      let html = "";
      for (let i = 0; i < n; i++) {
        const v = 55 + 22 * Math.sin((i + seed) * 0.9) + 14 * Math.sin((i + 1) * 2.3 + seed);
        html += `<div style="height:${Math.max(18, Math.min(96, v)).toFixed(0)}%"></div>`;
      }
      $("#bars").innerHTML = html;
      $("#bars").style.gap = n > 20 ? "3px" : "8px";
    } else {
      $("#grafana").hidden = false;
      $("#grafana").src = grafanaUrl();
    }
  }

  $("#periods").addEventListener("click", (e) => {
    const b = e.target.closest("button[data-p]");
    if (!b) return;
    state.period = b.dataset.p;
    render();
  });

  const search = $("#sneakerSearch");
  search.addEventListener("input", debounce(async () => {
    const q = search.value.trim();
    const picked = state.options.find((o) => o.name === q);
    if (picked) { state.sneaker = picked; render(); return; }
    if (q.length < 2) return;
    try {
      const res = await api.get("/sneakers" + qs({ q, limit: 10 }));
      state.options = res.items;
      $("#sneakerList").innerHTML = res.items.map((s) => `<option value="${esc(s.name)}">${esc(s.brand)}</option>`).join("");
    } catch { /* ignore */ }
  }, 250));
  $("#clearSneaker").addEventListener("click", () => { state.sneaker = null; search.value = ""; render(); });

  render();
}
