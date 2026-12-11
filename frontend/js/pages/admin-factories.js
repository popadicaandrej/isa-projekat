import { api, qs } from "../api.js";
import { requireAdmin } from "../auth.js";
import { renderAdminSide, $, esc, highlight, formatNumber, debounce, toast } from "../ui.js";

if (requireAdmin()) {
  renderAdminSide("factories");

  const state = { cursors: [null], pageIndex: 0, nextCursor: null, items: [], editing: null, conflict: null };
  const form = $("#form");

  async function load() {
    const q = $("#q").value.trim();
    try {
      const res = await api.get("/admin/factories" + qs({
        q, country: $("#country").value.trim(), city: $("#city").value.trim(),
        cursor: state.cursors[state.pageIndex], limit: 20,
      }));
      state.items = res.items;
      state.nextCursor = res.nextCursor;
      $("#rows").innerHTML = res.items.map((f) => `
        <tr class="${state.editing && state.editing.id === f.id ? "selected" : ""}">
          <th scope="row" style="font-weight:600">${highlight(f.name, q)}</th>
          <td class="muted">${highlight(f.address, q)}</td>
          <td class="muted">${esc(f.city)}, ${esc(f.country)}</td>
          <td style="text-align:right;white-space:nowrap">
            <button type="button" class="link-btn" data-edit="${f.id}">Edit</button>
            <button type="button" class="link-btn danger" style="margin-left:16px" data-delete="${f.id}">Delete</button>
          </td>
        </tr>`).join("") || `<tr><td colspan="4" class="muted">No factories match these filters.</td></tr>`;
      $("#count").textContent = res.total != null ? formatNumber(res.total) + " factories" : "Factories";
      $("#pageNo").textContent = "Page " + (state.pageIndex + 1);
      $("#prev").disabled = state.pageIndex === 0;
      $("#next").disabled = !state.nextCursor;
    } catch (e) {
      toast(e.message, true);
    }
  }

  function reset() { state.cursors = [null]; state.pageIndex = 0; load(); }

  function fill(f) {
    for (const k of ["name", "address", "city", "country"]) form.elements[k].value = f ? f[k] : "";
  }

  function openDrawer(factory) {
    state.editing = factory ? { ...factory } : null;
    state.conflict = null;
    $("#conflict").hidden = true;
    $("#formError").hidden = true;
    $("#drawerTitle").textContent = factory ? "Edit factory" : "New factory";
    $("#saveBtn").textContent = factory ? "Save changes" : "Create factory";
    fill(factory);
    $("#drawer").hidden = false;
    form.elements.name.focus();
    load();
  }

  function closeDrawer() {
    $("#drawer").hidden = true;
    state.editing = null;
    load();
  }

  function values() {
    const v = {};
    for (const k of ["name", "address", "city", "country"]) v[k] = form.elements[k].value.trim();
    return v;
  }

  async function save(version) {
    const v = values();
    if (Object.values(v).some((x) => !x)) {
      $("#formError").hidden = false;
      $("#formError").textContent = "Fill in all four fields.";
      return;
    }
    $("#formError").hidden = true;
    try {
      if (state.editing) {
        const saved = await api.put("/admin/factories/" + state.editing.id, { ...v, version });
        state.editing = saved;
        toast("Factory saved");
      } else {
        await api.post("/admin/factories", v);
        toast("Factory created");
        fill(null);
      }
      $("#conflict").hidden = true;
      load();
    } catch (e) {
      if (e.status === 409 && e.body && e.body.current) {
        // Optimistic locking: neko drugi je izmenio fabriku – ne pregazi bez znanja admina.
        state.conflict = e.body.current;
        const c = e.body.current;
        $("#conflictText").textContent = `Now: ${c.name}, ${c.address}, ${c.city}, ${c.country}. Your changes were not saved.`;
        $("#conflict").hidden = false;
      } else if (e.status === 404) {
        toast("This factory no longer exists.", true);
        closeDrawer();
      } else {
        $("#formError").hidden = false;
        $("#formError").textContent = e.message;
      }
    }
  }

  form.addEventListener("submit", (e) => {
    e.preventDefault();
    save(state.editing ? state.editing.version : undefined);
  });
  $("#loadLatest").addEventListener("click", () => {
    state.editing = { ...state.conflict };
    fill(state.conflict);
    $("#conflict").hidden = true;
  });
  $("#keepMine").addEventListener("click", () => save(state.conflict.version));
  $("#newBtn").addEventListener("click", () => openDrawer(null));
  $("#closeDrawer").addEventListener("click", closeDrawer);

  $("#rows").addEventListener("click", async (e) => {
    const editId = e.target.closest("[data-edit]")?.dataset.edit;
    const delId = e.target.closest("[data-delete]")?.dataset.delete;
    if (editId) openDrawer(state.items.find((f) => String(f.id) === editId));
    if (delId) {
      const f = state.items.find((x) => String(x.id) === delId);
      if (!confirm(`Delete “${f.name}” permanently?`)) return;
      try {
        await api.del("/admin/factories/" + delId);
        toast("Factory deleted");
        if (state.editing && String(state.editing.id) === delId) closeDrawer();
      } catch (err) {
        toast(err.status === 404 ? "This factory was already deleted." : err.message, true);
      }
      load();
    }
  });

  $("#q").addEventListener("input", debounce(reset, 300));
  $("#country").addEventListener("input", debounce(reset, 300));
  $("#city").addEventListener("input", debounce(reset, 300));
  $("#next").addEventListener("click", () => { if (!state.nextCursor) return; state.cursors[++state.pageIndex] = state.nextCursor; load(); });
  $("#prev").addEventListener("click", () => { if (state.pageIndex === 0) return; state.pageIndex--; load(); });
  load();
}
