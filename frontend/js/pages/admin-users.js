import { api, qs } from "../api.js";
import { requireAdmin } from "../auth.js";
import { renderAdminSide, $, esc, highlight, formatDate, formatNumber, debounce, toast, initials } from "../ui.js";

if (requireAdmin()) {
  renderAdminSide("users");

  const state = { cursors: [null], pageIndex: 0, nextCursor: null };

  async function load() {
    const q = $("#q").value.trim();
    try {
      const res = await api.get("/admin/users" + qs({
        q, role: $("#role").value, status: $("#status").value, joinedWithinDays: $("#joined").value,
        cursor: state.cursors[state.pageIndex], limit: 20,
      }));
      state.nextCursor = res.nextCursor;
      $("#rows").innerHTML = res.items.map((u) => `
        <tr>
          <th scope="row">
            <div class="person">
              <span class="avatar ${u.role === "ADMIN" ? "is-admin" : ""}">${u.avatarUrl ? `<img src="${esc(u.avatarUrl)}" alt="">` : esc(initials(u.firstName, u.lastName))}</span>
              <div><div style="font-weight:600">${highlight(u.firstName + " " + u.lastName, q)}</div><small>${highlight(u.email, q)}</small></div>
            </div>
          </th>
          <td>${u.role === "ADMIN" ? `<span class="role-admin">Admin</span>` : "Customer"}</td>
          <td><span class="status ${u.active ? "active" : "pending"}">${u.active ? "Active" : "Pending activation"}</span></td>
          <td class="muted">${esc(formatDate(u.createdAt))}</td>
          <td class="muted">${u.cardLast4 ? "•••• " + esc(u.cardLast4) : ""}</td>
        </tr>`).join("") || `<tr><td colspan="5" class="muted">No users match these filters.</td></tr>`;
      $("#summary").innerHTML = res.total != null ? `<b style="color:var(--ink)">${formatNumber(res.total)}</b> results${q ? " for “" + esc(q) + "”" : ""}` : "";
      $("#pageNo").textContent = "Page " + (state.pageIndex + 1);
      $("#prev").disabled = state.pageIndex === 0;
      $("#next").disabled = !state.nextCursor;
    } catch (e) {
      toast(e.message, true);
    }
  }

  function reset() { state.cursors = [null]; state.pageIndex = 0; load(); }

  $("#q").addEventListener("input", debounce(reset, 300));
  ["#role", "#status", "#joined"].forEach((s) => $(s).addEventListener("change", reset));
  $("#next").addEventListener("click", () => { if (!state.nextCursor) return; state.cursors[++state.pageIndex] = state.nextCursor; load(); });
  $("#prev").addEventListener("click", () => { if (state.pageIndex === 0) return; state.pageIndex--; load(); });
  load();
}
