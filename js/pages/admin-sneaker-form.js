import { api, uploadFile } from "../api.js";
import { requireAdmin } from "../auth.js";
import { renderAdminSide, $, esc, toast } from "../ui.js";

if (requireAdmin()) {
  renderAdminSide("sneakers");

  const id = new URLSearchParams(location.search).get("id");
  const form = $("#form");
  const state = {
    version: null,
    sizes: [{ size: 40, quantity: 5 }, { size: 41, quantity: 5 }, { size: 42, quantity: 5 }, { size: 43, quantity: 5 }, { size: 44, quantity: 5 }],
    images: [], // { key, url, uploading, progress }
    conflict: null,
  };

  function sizeOptions(selected) {
    let html = "";
    for (let n = 33; n <= 47; n++) html += `<option value="${n}" ${n === Number(selected) ? "selected" : ""}>EU ${n}</option>`;
    return html;
  }

  function renderSizes() {
    $("#sizeRows").innerHTML = state.sizes.map((s, i) => `
      <div style="display:flex;gap:24px;align-items:center" data-row="${i}">
        <label class="field" style="flex:1"><span hidden>Size</span><select data-k="size" aria-label="Size">${sizeOptions(s.size)}</select></label>
        <label class="field" style="flex:1"><span hidden>Quantity</span><input data-k="quantity" type="number" min="0" step="1" value="${esc(s.quantity)}" aria-label="Quantity"></label>
        <button type="button" class="icon-btn" style="border:0" data-remove="${i}" aria-label="Remove size"><svg width="16" height="16" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.5" aria-hidden="true"><path d="M6 6l12 12M18 6 6 18"/></svg></button>
      </div>`).join("");
  }

  function renderImages() {
    $("#imgGrid").innerHTML = state.images.map((img, i) => `
      <div class="it">
        ${img.url ? `<img src="${esc(img.url)}" alt="Image ${i + 1}">` : ""}
        ${i === 0 ? `<span class="cover">Cover</span>` : ""}
        <button type="button" class="rm" data-rm="${i}" aria-label="Remove image">×</button>
        ${img.uploading ? `<span class="bar"><span style="width:${img.progress}%"></span></span>` : ""}
      </div>`).join("");
    const done = state.images.filter((i) => !i.uploading).length;
    $("#imgCount").textContent = done + " of min. 2";
    $("#imgCount").style.color = done >= 2 ? "var(--success)" : "";
  }

  $("#sizeRows").addEventListener("input", (e) => {
    const row = e.target.closest("[data-row]");
    if (!row) return;
    const k = e.target.dataset.k;
    state.sizes[Number(row.dataset.row)][k] = Number(e.target.value);
  });
  $("#sizeRows").addEventListener("click", (e) => {
    const b = e.target.closest("[data-remove]");
    if (!b) return;
    state.sizes.splice(Number(b.dataset.remove), 1);
    renderSizes();
  });
  $("#addSize").addEventListener("click", () => {
    const used = new Set(state.sizes.map((s) => s.size));
    let n = 33;
    while (used.has(n) && n < 47) n++;
    state.sizes.push({ size: n, quantity: 5 });
    renderSizes();
  });

  async function addFiles(files) {
    for (const file of files) {
      if (!/^image\/(jpeg|png|webp)$/.test(file.type)) { toast(file.name + " is not a JPG, PNG or WebP image.", true); continue; }
      if (file.size > 10 * 1024 * 1024) { toast(file.name + " is larger than 10 MB.", true); continue; }
      const img = { key: null, url: URL.createObjectURL(file), uploading: true, progress: 0 };
      state.images.push(img);
      renderImages();
      try {
        const res = await uploadFile(file, "sneaker", (p) => { img.progress = p; renderImages(); });
        img.key = res.key;
        img.uploading = false;
      } catch (e) {
        state.images.splice(state.images.indexOf(img), 1);
        toast("Upload failed: " + file.name, true);
      }
      renderImages();
    }
  }

  $("#files").addEventListener("change", (e) => { addFiles([...e.target.files]); e.target.value = ""; });
  const drop = $("#drop");
  drop.addEventListener("dragover", (e) => { e.preventDefault(); drop.classList.add("over"); });
  drop.addEventListener("dragleave", () => drop.classList.remove("over"));
  drop.addEventListener("drop", (e) => { e.preventDefault(); drop.classList.remove("over"); addFiles([...e.dataTransfer.files]); });
  $("#imgGrid").addEventListener("click", (e) => {
    const b = e.target.closest("[data-rm]");
    if (!b) return;
    state.images.splice(Number(b.dataset.rm), 1);
    renderImages();
  });

  function payload() {
    return {
      name: form.elements.name.value.trim(),
      brandId: Number(form.elements.brandId.value),
      sizes: state.sizes.map((s) => ({ size: Number(s.size), quantity: Number(s.quantity) })),
      imageKeys: state.images.filter((i) => i.key).map((i) => i.key),
    };
  }

  function validate(p) {
    if (!p.name) return "Enter a name.";
    if (!p.brandId) return "Choose a brand.";
    if (!p.sizes.length) return "Add at least one size.";
    if (new Set(p.sizes.map((s) => s.size)).size !== p.sizes.length) return "Each size can be listed only once.";
    if (p.sizes.some((s) => !Number.isInteger(s.quantity) || s.quantity < 0)) return "Quantities must be whole numbers, 0 or more.";
    if (state.images.some((i) => i.uploading)) return "Wait for the images to finish uploading.";
    if (p.imageKeys.length < 2) return "Add at least two images.";
    return null;
  }

  async function save(version) {
    const p = payload();
    const err = validate(p);
    $("#formError").hidden = !err;
    if (err) { $("#formError").textContent = err; return; }
    $("#saveBtn").disabled = true;
    try {
      if (id) {
        const saved = await api.put("/admin/sneakers/" + encodeURIComponent(id), { ...p, version });
        state.version = saved.version;
        toast("Sneaker saved");
        location.href = "/sneaker.html?id=" + encodeURIComponent(id);
      } else {
        const created = await api.post("/admin/sneakers", p);
        location.href = "/sneaker.html?id=" + encodeURIComponent(created.id);
      }
    } catch (e) {
      if (e.status === 409 && e.body && e.body.current) {
        state.conflict = e.body.current;
        $("#conflict").hidden = false;
      } else if (e.status === 404) {
        $("#formError").hidden = false;
        $("#formError").textContent = "This sneaker no longer exists.";
      } else {
        $("#formError").hidden = false;
        $("#formError").textContent = e.message;
      }
    } finally {
      $("#saveBtn").disabled = false;
    }
  }

  function fillFrom(s) {
    state.version = s.version;
    form.elements.name.value = s.name;
    form.elements.brandId.value = s.brand ? s.brand.id : "";
    state.sizes = s.sizes.map((x) => ({ size: x.size, quantity: x.quantity }));
    state.images = (s.images || []).map((i) => ({ key: i.key, url: i.url, uploading: false, progress: 100 }));
    renderSizes();
    renderImages();
  }

  form.addEventListener("submit", (e) => { e.preventDefault(); save(state.version); });
  $("#loadLatest").addEventListener("click", () => { fillFrom(state.conflict); $("#conflict").hidden = true; });
  $("#keepMine").addEventListener("click", () => { $("#conflict").hidden = true; save(state.conflict.version); });

  async function init() {
    try {
      const brands = await api.get("/brands");
      form.elements.brandId.innerHTML = `<option value="">Choose a brand</option>` + brands.map((b) => `<option value="${b.id}">${esc(b.name)}</option>`).join("");
    } catch (e) {
      toast(e.message, true);
    }
    if (id) {
      $("#crumb").textContent = "Sneakers / Edit";
      $("#title").textContent = "Edit sneaker";
      $("#cancel").href = "/sneaker.html?id=" + encodeURIComponent(id);
      try {
        fillFrom(await api.get("/sneakers/" + encodeURIComponent(id)));
      } catch (e) {
        $("#formError").hidden = false;
        $("#formError").textContent = e.status === 404 ? "This sneaker no longer exists." : e.message;
      }
    } else {
      renderSizes();
      renderImages();
    }
  }
  init();
}
