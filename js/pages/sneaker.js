import { api, qs } from "../api.js";
import { currentUser, isAdmin } from "../auth.js";
import { renderHeader, $, esc, shoeSvg, toast, timeAgo, initials } from "../ui.js";

renderHeader("catalogue");

const id = new URLSearchParams(location.search).get("id");
const MAX_DEPTH = 4; // dubina 0–4 = 5 nivoa
const state = { sneaker: null, img: 0, size: null, commentCursor: null };

async function loadSneaker() {
  try {
    const s = await api.get("/sneakers/" + encodeURIComponent(id));
    state.sneaker = s;
    const firstInStock = s.sizes.find((x) => x.quantity > 0);
    state.size = firstInStock ? firstInStock.size : null;
    renderSneaker();
    $("#product").hidden = false;
    $("#commentsSection").hidden = false;
    loadComments(true);
  } catch (e) {
    if (e.status === 404) $("#notFound").hidden = false;
    else toast(e.message, true);
  }
}

function slides() {
  const s = state.sneaker;
  if (s.images && s.images.length) return s.images.map((i) => ({ url: i.url }));
  return [0, 1, 2, 3].map((k) => ({ url: null, k }));
}

function renderGallery() {
  const list = slides();
  const s = state.sneaker;
  const cur = list[state.img];
  const fallbackStyles = ["width:74%", "width:74%;transform:scaleX(-1)", "width:92%;transform:rotate(-8deg)", "width:60%;transform:translateY(10%)"];
  $("#stageImg").innerHTML = cur.url ? `<img src="${esc(cur.url)}" alt="${esc(s.name)}">` : shoeSvg(s.id, fallbackStyles[cur.k % 4]);
  $("#counter").textContent = String(state.img + 1).padStart(2, "0") + " / " + String(list.length).padStart(2, "0");
  $("#thumbs").innerHTML = list.map((it, i) => `
    <button type="button" class="${i === state.img ? "on" : ""}" data-i="${i}" aria-label="Image ${i + 1}">
      ${it.url ? `<img src="${esc(it.url)}" alt="">` : shoeSvg(s.id)}
    </button>`).join("");
}

function renderSizes() {
  const s = state.sneaker;
  const bySize = Object.fromEntries(s.sizes.map((x) => [x.size, x.quantity]));
  let html = "";
  for (let n = 33; n <= 47; n++) {
    const q = bySize[n] || 0;
    html += `<button type="button" data-size="${n}" class="${n === state.size ? "on" : ""}" ${q > 0 ? "" : "disabled"}>${n}</button>`;
  }
  $("#sizes").innerHTML = html;
  const q = bySize[state.size] || 0;
  $("#stockLine").textContent = !state.size ? "Out of stock" : q <= 3 ? "Only " + q + " pairs left" : q + " pairs in stock";
}

function renderSneaker() {
  const s = state.sneaker;
  document.title = "OnlyKicks – " + s.name;
  $("#crumbBrand").textContent = s.brand ? s.brand.name : "";
  $("#crumbName").textContent = s.name;
  $("#brand").textContent = s.brand ? s.brand.name : "";
  $("#name").textContent = s.name;
  $("#ref").textContent = s.reference ? "Ref. " + s.reference : "";
  $("#specBrand").textContent = s.brand ? s.brand.name : "";
  const avail = s.sizes.filter((x) => x.quantity > 0).map((x) => x.size);
  $("#specSizes").textContent = avail.length ? "EU " + avail.join(", ") : "None";
  $("#specTotal").textContent = s.sizes.reduce((t, x) => t + x.quantity, 0) + " pairs";
  renderGallery();
  renderSizes();
  if (isAdmin()) {
    $("#adminBox").hidden = false;
    $("#editLink").href = "/admin/sneaker-form.html?id=" + encodeURIComponent(s.id);
  }
}

$("#thumbs").addEventListener("click", (e) => {
  const b = e.target.closest("button[data-i]");
  if (!b) return;
  state.img = Number(b.dataset.i);
  renderGallery();
});
$("#prevImg").addEventListener("click", () => { const n = slides().length; state.img = (state.img + n - 1) % n; renderGallery(); });
$("#nextImg").addEventListener("click", () => { state.img = (state.img + 1) % slides().length; renderGallery(); });
$("#sizes").addEventListener("click", (e) => {
  const b = e.target.closest("button[data-size]");
  if (!b || b.disabled) return;
  state.size = Number(b.dataset.size);
  renderSizes();
});

$("#deleteBtn").addEventListener("click", async () => {
  if (!confirm("Delete this sneaker? Its images and comments will be removed too.")) return;
  try {
    await api.del("/admin/sneakers/" + encodeURIComponent(id));
    location.href = "/index.html";
  } catch (e) {
    toast(e.status === 404 ? "This sneaker was already deleted." : e.message, true);
  }
});

// ---------- Komentari ----------

function composerHtml(parentId = "", value = "", label = "Post") {
  const me = currentUser();
  return `
    <form class="composer" data-parent="${esc(parentId)}">
      <span class="who ${me && me.role === "ADMIN" ? "is-admin" : ""}" style="width:40px;height:40px;border-radius:999px;background:${me && me.role === "ADMIN" ? "var(--ink)" : "var(--line)"};color:${me && me.role === "ADMIN" ? "var(--bg)" : "var(--ink)"};display:flex;align-items:center;justify-content:center;font-size:12px;font-weight:600;flex:none">${me ? esc(initials(me.firstName, me.lastName)) : ""}</span>
      <div class="body">
        <textarea name="text" rows="2" required maxlength="2000" placeholder="Write a comment…" aria-label="Comment">${esc(value)}</textarea>
        <div class="actions">
          ${parentId ? `<button type="button" class="text-btn" data-cancel>Cancel</button>` : ""}
          <button type="submit" class="btn btn-primary" style="height:44px">${esc(label)}</button>
        </div>
      </div>
    </form>`;
}

function commentHtml(c) {
  const canReply = currentUser() && c.depth < MAX_DEPTH;
  return `
    <article class="comment" data-id="${c.id}" data-depth="${c.depth}">
      <span class="who ${c.author.admin ? "is-admin" : ""}">${c.author.avatarUrl ? `<img src="${esc(c.author.avatarUrl)}" alt="">` : esc(c.author.initials)}</span>
      <div class="content">
        <div class="meta">
          <b>${esc(c.author.name)}</b>
          ${c.author.admin ? `<span class="badge-admin">Admin</span>` : ""}
          <span class="muted">${esc(timeAgo(c.createdAt))}</span>
          ${c.editedAt ? `<span class="muted edited" style="font-style:italic">· edited ${esc(new Date(c.editedAt).toLocaleString("en-GB", { day: "numeric", month: "short", hour: "2-digit", minute: "2-digit" }))}</span>` : ""}
        </div>
        <p class="text">${esc(c.text)}</p>
        <div class="tools">
          ${canReply ? `<button class="text-btn" type="button" data-reply>Reply</button>` : ""}
          ${c.canEdit ? `<button class="text-btn" type="button" data-edit>Edit</button>` : ""}
          ${c.canDelete ? `<button class="text-btn" type="button" data-delete>Delete</button>` : ""}
          ${c.depth >= MAX_DEPTH ? `<span class="muted" style="font-size:12px">Maximum depth reached</span>` : ""}
        </div>
        <div class="slot"></div>
      </div>
    </article>
    ${c.replies && c.replies.length ? `<div class="replies">${c.replies.map(commentHtml).join("")}</div>` : ""}`;
}

async function loadComments(reset) {
  if (reset) {
    state.commentCursor = null;
    $("#commentList").innerHTML = "";
  }
  try {
    const res = await api.get("/sneakers/" + encodeURIComponent(id) + "/comments" + qs({ cursor: state.commentCursor, limit: 10 }));
    $("#commentList").insertAdjacentHTML("beforeend", res.items.map(commentHtml).join(""));
    state.commentCursor = res.nextCursor;
    $("#moreComments").hidden = !res.nextCursor;
    if (res.total != null) $("#commentCount").textContent = res.total.toLocaleString("en-US");
  } catch (e) {
    toast(e.message, true);
  }
}

function renderComposer() {
  $("#composerSlot").innerHTML = currentUser()
    ? composerHtml()
    : `<p class="muted"><a href="/auth.html?next=${encodeURIComponent(location.pathname + location.search)}" style="text-decoration:underline">Sign in</a> to leave a comment.</p>`;
}

document.addEventListener("submit", async (e) => {
  const form = e.target.closest("form.composer, form.edit-form");
  if (!form) return;
  e.preventDefault();
  const text = form.elements.text.value.trim();
  if (!text) return;
  const btn = form.querySelector("button[type=submit]");
  btn.disabled = true;
  try {
    if (form.classList.contains("edit-form")) {
      const updated = await api.put("/comments/" + form.dataset.id, { text });
      const article = form.closest("article.comment");
      article.querySelector(".text").textContent = updated.text;
      const meta = article.querySelector(".meta");
      meta.querySelectorAll(".edited").forEach((n) => n.remove());
      meta.insertAdjacentHTML("beforeend", `<span class="muted edited" style="font-style:italic">· edited just now</span>`);
      form.remove();
      article.querySelector(".text").hidden = false;
    } else {
      const parentId = form.dataset.parent ? Number(form.dataset.parent) : undefined;
      await api.post("/sneakers/" + encodeURIComponent(id) + "/comments", { text, parentId });
      await loadComments(true);
      renderComposer();
      toast(parentId ? "Reply posted" : "Comment posted");
    }
  } catch (err) {
    toast(err.message, true);
    btn.disabled = false;
  }
});

$("#commentList").addEventListener("click", async (e) => {
  const article = e.target.closest("article.comment");
  if (!article) return;
  const cid = article.dataset.id;
  const slot = article.querySelector(".slot");

  if (e.target.closest("[data-cancel]")) {
    const form = e.target.closest("form");
    if (form && form.classList.contains("edit-form")) article.querySelector(".text").hidden = false;
    if (form) form.remove();
    return;
  }
  if (e.target.closest("[data-reply]")) {
    slot.innerHTML = composerHtml(cid, "", "Reply");
    slot.querySelector("textarea").focus();
  }
  if (e.target.closest("[data-edit]")) {
    const p = article.querySelector(".text");
    p.hidden = true;
    slot.innerHTML = `
      <form class="edit-form" data-id="${esc(cid)}" style="display:flex;flex-direction:column;gap:12px">
        <label class="field"><span>Edit comment</span><textarea name="text" rows="2" maxlength="2000" required>${esc(p.textContent)}</textarea></label>
        <div style="display:flex;justify-content:flex-end;gap:12px">
          <button type="button" class="text-btn" data-cancel>Cancel</button>
          <button type="submit" class="btn btn-primary" style="height:44px">Save</button>
        </div>
      </form>`;
  }
  if (e.target.closest("[data-delete]")) {
    if (!confirm("Delete this comment and all replies under it?")) return;
    try {
      await api.del("/comments/" + cid);
      await loadComments(true);
      toast("Comment deleted");
    } catch (err) {
      toast(err.message, true);
    }
  }
});

$("#moreComments").addEventListener("click", () => loadComments(false));

if (!id) $("#notFound").hidden = false;
else {
  renderComposer();
  loadSneaker();
}
