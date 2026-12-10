import { api, qs } from "../api.js";
import { CONFIG } from "../config.js";
import { renderHeader, $, esc, imageOrShoe, debounce, toast, formatNumber } from "../ui.js";

renderHeader("catalogue");

// Paginacija preko kursora (keyset): pamtimo kursore prethodnih strana.
const state = { cursors: [null], pageIndex: 0, nextCursor: null };

for (let n = 33; n <= 47; n++) $("#size").insertAdjacentHTML("beforeend", `<option value="${n}">EU ${n}</option>`);

api.get("/brands").then((brands) => {
  $("#brand").insertAdjacentHTML("beforeend", brands.map((b) => `<option value="${b.id}">${esc(b.name)}</option>`).join(""));
}).catch(() => {});

function filters() {
  return {
    q: $("#q").value.trim(),
    brandId: $("#brand").value,
    size: $("#size").value,
    inStock: $("#inStock").checked ? "true" : "",
    sort: $("#sort").value,
  };
}

async function load() {
  const cursor = state.cursors[state.pageIndex];
  try {
    const res = await api.get("/sneakers" + qs({ ...filters(), cursor, limit: CONFIG.PAGE_SIZE }));
    state.nextCursor = res.nextCursor;
    render(res);
  } catch (e) {
    toast(e.message, true);
  }
}

function render(res) {
  const grid = $("#grid");
  grid.innerHTML = res.items.map((s) => `
    <a class="card" href="/sneaker.html?id=${encodeURIComponent(s.id)}">
      <div class="tile">
        ${imageOrShoe(s.coverImageUrl, s.id, s.name)}
        ${s.lowStock ? `<span class="tag">Last pairs</span>` : ""}
      </div>
      <div style="display:flex;flex-direction:column;gap:6px">
        <span class="lbl">${esc(s.brand)}</span>
        <span class="name">${esc(s.name)}</span>
        <span class="muted" style="font-size:13px">${s.sizes.length ? "EU " + s.sizes.map(esc).join(" · ") : "Out of stock"}</span>
      </div>
    </a>`).join("");
  $("#empty").hidden = res.items.length > 0;
  $("#count").textContent = res.total != null ? "Catalogue · " + formatNumber(res.total) + " pairs" : "Catalogue";
  $("#pageNo").textContent = "Page " + (state.pageIndex + 1);
  $("#prev").disabled = state.pageIndex === 0;
  $("#next").disabled = !state.nextCursor;
}

function reset() {
  state.cursors = [null];
  state.pageIndex = 0;
  load();
}

$("#q").addEventListener("input", debounce(reset, 300));
["#brand", "#size", "#inStock", "#sort"].forEach((s) => $(s).addEventListener("change", reset));
$("#next").addEventListener("click", () => {
  if (!state.nextCursor) return;
  state.cursors[state.pageIndex + 1] = state.nextCursor;
  state.pageIndex++;
  load();
  window.scrollTo({ top: 0, behavior: "smooth" });
});
$("#prev").addEventListener("click", () => {
  if (state.pageIndex === 0) return;
  state.pageIndex--;
  load();
  window.scrollTo({ top: 0, behavior: "smooth" });
});

load();
