// Lažni backend za demo režim (CONFIG.MOCK = true).
// Ponaša se po ugovoru iz docs/API.md, tako da se frontend ne menja kada se
// uključi pravi backend. Podaci se čuvaju u sessionStorage tokom sesije.
//
// Prijava u demo režimu: bilo koji email i lozinka od 8+ znakova.
// Email koji sadrži "admin" se prijavljuje kao ADMIN.

const STORE_KEY = "ok_mock_db_v1";
const BRANDS = ["Maison Aurel", "Atelier Nord", "Verano", "Halden", "Koda"];
const MODELS = ["Court Low Nappa", "Runner 02 Suede", "Achille Leather", "Trail Mid Waxed", "Field Trainer", "Retro Low Calf",
  "Archive Hi", "Linea Knit", "Daily Low Canvas", "Strada Suede", "Tennis 77", "Sample Runner"];
const FIRST = ["Marko", "Jelena", "Petar", "Ana", "Nikola", "Milica", "Stefan", "Jovana", "Luka", "Ivana"];
const LAST = ["Petrović", "Petković", "Savić", "Petrov", "Stojanović", "Nikolić", "Marić", "Lukić", "Jovanović", "Ilić"];
const PLACES = [["Novi Sad", "Serbia"], ["Niš", "Serbia"], ["Porto", "Portugal"], ["Ho Chi Minh City", "Vietnam"], ["Milan", "Italy"], ["Beograd", "Serbia"]];

function rng(seed) {
  let s = seed;
  return () => { s = (s * 1664525 + 1013904223) % 4294967296; return s / 4294967296; };
}

function seedDb() {
  const r = rng(42);
  const now = Date.now();
  const db = { nextId: 100000, brands: BRANDS.map((name, i) => ({ id: i + 1, name })), sneakers: [], users: [], factories: [], comments: [], tokens: {} };

  for (let i = 1; i <= 60; i++) {
    const sizes = [];
    const pool = Array.from({ length: 15 }, (_, k) => 33 + k).sort(() => r() - 0.5).slice(0, 5).sort((a, b) => a - b);
    pool.forEach((size) => sizes.push({ size, quantity: Math.floor(r() * 20) + (i % 7 === 0 ? 0 : 1) }));
    db.sneakers.push({ id: i, name: MODELS[(i - 1) % MODELS.length] + (i > 12 ? " " + (Math.floor((i - 1) / 12) + 1) : ""),
      brandId: (i % 5) + 1, reference: "OK-" + String(41800 + i).padStart(7, "0"), images: [], sizes, version: 0,
      createdAt: new Date(now - i * 3600e3).toISOString() });
  }

  for (let i = 1; i <= 45; i++) {
    const f = FIRST[i % 10], l = LAST[(i * 3) % 10];
    db.users.push({ id: i, firstName: f, lastName: l, email: (f + "." + l).toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "") + i + "@example.com",
      role: i % 9 === 0 ? "ADMIN" : "CUSTOMER", active: i % 4 !== 0, createdAt: new Date(now - i * 86400e3 * 2).toISOString(),
      cardLast4: String(1000 + Math.floor(r() * 8999)), avatarUrl: null });
  }

  for (let i = 1; i <= 30; i++) {
    const [city, country] = PLACES[i % PLACES.length];
    db.factories.push({ id: i, name: ["Fabrika Dunav", "Nišava Atelier", "Porto Leatherworks", "Saigon Sole Works", "Fruška Stitch", "Lombardia Calzature"][i % 6] + (i > 6 ? " " + i : ""),
      address: "Industrijska " + i, city, country, version: 0 });
  }

  // Patika 1 ima niz odgovora do 5. nivoa i dosta komentara.
  let cid = 1;
  const add = (sneakerId, parentId, depth, authorId, text, minsAgo, edited) => {
    const c = { id: cid++, sneakerId, parentId, depth, authorId, text, createdAt: new Date(now - minsAgo * 60e3).toISOString(), editedAt: edited ? new Date(now - (minsAgo - 5) * 60e3).toISOString() : null };
    db.comments.push(c);
    return c.id;
  };
  const a = add(1, null, 0, 2, "I wear them every day. The leather softened after the first week and they stay comfortable all day.", 2, false);
  const b = add(1, a, 1, 9, "Thank you. This model is also available in EU 44.", 1, false);
  const c = add(1, b, 2, 2, "Perfect, ordering a second pair for my brother.", 1, true);
  const d = add(1, c, 3, 7, "How does it compare to the first edition?", 1, false);
  add(1, d, 4, 9, "New sole and a lighter upper.", 0.5, false);
  for (let i = 0; i < 25; i++) add(1, null, 0, (i % 10) + 1, ["True to size.", "Beautiful finish, slightly narrow at the toe.", "Great everyday pair.", "The suede needs care in rain."][i % 4], 60 * (i + 1), i % 5 === 0);
  for (let s = 2; s <= 60; s++) for (let k = 0; k < 5; k++) add(s, null, 0, ((s + k) % 10) + 1, ["Love these.", "Runs a bit small.", "Fast delivery.", "Very comfortable.", "Worth it."][k], 120 * (k + 1), false);
  db.nextCommentId = cid;
  return db;
}

function load() {
  try {
    const raw = sessionStorage.getItem(STORE_KEY);
    if (raw) return JSON.parse(raw);
  } catch { /* ignore */ }
  const db = seedDb();
  save(db);
  return db;
}

function save(db) {
  try { sessionStorage.setItem(STORE_KEY, JSON.stringify(db)); } catch { /* ignore */ }
}

function ok(body, status = 200) { return { status, body }; }
function fail(status, message, extra) { return { status, body: { message, ...extra } }; }

function fakeJwt(user) {
  const b64 = (o) => btoa(unescape(encodeURIComponent(JSON.stringify(o)))).replace(/=+$/, "");
  return b64({ alg: "none" }) + "." + b64({ sub: String(user.id), role: user.role, exp: Math.floor(Date.now() / 1000) + 8 * 3600 }) + ".mock";
}

function whoAmI(db, token) {
  if (!token) return null;
  try {
    const p = JSON.parse(decodeURIComponent(escape(atob(token.split(".")[1]))));
    return db.users.find((u) => String(u.id) === p.sub) || null;
  } catch { return null; }
}

function page(list, cursor, limit) {
  const start = Number(cursor || 0);
  const items = list.slice(start, start + limit);
  const next = start + limit < list.length ? String(start + limit) : null;
  return { items, nextCursor: next, total: list.length };
}

function sneakerCard(db, s) {
  const brand = db.brands.find((b) => b.id === s.brandId);
  const top = s.sizes.filter((x) => x.quantity > 0).sort((a, b) => b.quantity - a.quantity).slice(0, 5).map((x) => x.size).sort((a, b) => a - b);
  return { id: s.id, name: s.name, brand: brand ? brand.name : "", coverImageUrl: s.images[0] ? s.images[0].url : null, sizes: top,
    lowStock: s.sizes.some((x) => x.quantity > 0 && x.quantity <= 3) };
}

function sneakerDetails(db, s) {
  const brand = db.brands.find((b) => b.id === s.brandId);
  return { id: s.id, name: s.name, reference: s.reference, brand: brand ? { id: brand.id, name: brand.name } : null,
    images: s.images, sizes: s.sizes.slice().sort((a, b) => a.size - b.size), version: s.version };
}

function commentDto(db, c, me) {
  const u = db.users.find((x) => x.id === c.authorId) || { firstName: "Deleted", lastName: "user", role: "CUSTOMER" };
  return { id: c.id, text: c.text, createdAt: c.createdAt, editedAt: c.editedAt, depth: c.depth,
    author: { id: u.id, name: u.firstName + " " + u.lastName, initials: (u.firstName[0] + u.lastName[0]).toUpperCase(), avatarUrl: u.avatarUrl || null, admin: u.role === "ADMIN" },
    canEdit: !!me && me.id === c.authorId, canDelete: !!me && (me.id === c.authorId || me.role === "ADMIN"),
    replies: db.comments.filter((x) => x.parentId === c.id).sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id).map((x) => commentDto(db, x, me)) };
}

function removeCommentTree(db, id) {
  const kids = db.comments.filter((c) => c.parentId === id).map((c) => c.id);
  kids.forEach((k) => removeCommentTree(db, k));
  db.comments = db.comments.filter((c) => c.id !== id);
}

export async function mockRequest(method, fullPath, body, token) {
  await new Promise((r) => setTimeout(r, 150));
  const db = load();
  const me = whoAmI(db, token);
  const [path, query = ""] = fullPath.split("?");
  const q = Object.fromEntries(new URLSearchParams(query));
  const limit = Number(q.limit || 12);
  const seg = path.split("/").filter(Boolean);
  let m;

  // --- storage ---
  if (method === "POST" && path === "/storage/upload-url") {
    const key = "tmp/" + Date.now() + "-" + Math.random().toString(36).slice(2) + "-" + (body.fileName || "file");
    return ok({ key, uploadUrl: "mock://upload/" + key, previewUrl: null });
  }

  // --- auth ---
  if (method === "POST" && path === "/auth/register") {
    const email = (body.email || "").trim().toLowerCase();
    const existing = db.users.find((u) => u.email === email);
    if (existing && existing.active) return fail(409, "An account with this email already exists.");
    if (!body.profileImageKey) return fail(400, "Profile photo is required.");
    if (existing) db.users = db.users.filter((u) => u !== existing);
    const user = { id: db.nextId++, firstName: body.firstName, lastName: body.lastName, email, role: email.includes("admin") ? "ADMIN" : "CUSTOMER",
      active: false, createdAt: new Date().toISOString(), cardLast4: String(body.card?.number || "").replace(/\D/g, "").slice(-4), avatarUrl: null };
    db.users.push(user);
    const t = "mock-" + user.id;
    db.tokens[t] = { userId: user.id, expiresAt: Date.now() + 24 * 3600e3 };
    save(db);
    console.info("[mock] Activation link:", location.origin + "/activate.html?token=" + t);
    return ok({ message: "Check your inbox to activate your account.", mockActivationToken: t }, 201);
  }
  if (method === "GET" && path === "/auth/activate") {
    const rec = db.tokens[q.token];
    if (!rec) return fail(404, "This activation link is not valid.");
    if (rec.expiresAt < Date.now()) return fail(410, "This activation link has expired.");
    const u = db.users.find((x) => x.id === rec.userId);
    if (u) u.active = true;
    delete db.tokens[q.token];
    save(db);
    return ok({ message: "Account activated." });
  }
  if (method === "POST" && path === "/auth/resend-activation") return ok({ message: "If the account exists and is not active, a new link was sent." }, 202);
  if (method === "POST" && path === "/auth/login") {
    const email = (body.email || "").trim().toLowerCase();
    if (!email || (body.password || "").length < 8) return fail(401, "Wrong email or password.");
    let u = db.users.find((x) => x.email === email);
    if (!u) {
      u = { id: db.nextId++, firstName: email.includes("admin") ? "Admin" : "Demo", lastName: "User", email, role: email.includes("admin") ? "ADMIN" : "CUSTOMER",
        active: true, createdAt: new Date().toISOString(), cardLast4: "4242", avatarUrl: null };
      db.users.push(u);
      save(db);
    }
    if (!u.active) return fail(403, "Your account is not activated yet. Check your inbox.");
    return ok({ token: fakeJwt(u), user: { id: u.id, firstName: u.firstName, lastName: u.lastName, email: u.email, role: u.role, avatarUrl: u.avatarUrl } });
  }

  // --- brands ---
  if (method === "GET" && path === "/brands") return ok(db.brands);

  // --- sneakers (public) ---
  if (method === "GET" && path === "/sneakers") {
    let list = db.sneakers.slice();
    if (q.q) list = list.filter((s) => (s.name + " " + db.brands.find((b) => b.id === s.brandId).name).toLowerCase().includes(q.q.toLowerCase()));
    if (q.brandId) list = list.filter((s) => s.brandId === Number(q.brandId));
    if (q.size) list = list.filter((s) => s.sizes.some((x) => x.size === Number(q.size) && x.quantity > 0));
    if (q.inStock === "true") list = list.filter((s) => s.sizes.some((x) => x.quantity > 0));
    if (q.sort === "name") list.sort((a, b) => a.name.localeCompare(b.name));
    else if (q.sort === "stock") list.sort((a, b) => b.sizes.reduce((t, x) => t + x.quantity, 0) - a.sizes.reduce((t, x) => t + x.quantity, 0));
    else list.sort((a, b) => b.createdAt.localeCompare(a.createdAt));
    const p = page(list, q.cursor, limit);
    return ok({ ...p, items: p.items.map((s) => sneakerCard(db, s)) });
  }
  if (method === "GET" && (m = path.match(/^\/sneakers\/(\d+)$/))) {
    const s = db.sneakers.find((x) => x.id === Number(m[1]));
    return s ? ok(sneakerDetails(db, s)) : fail(404, "Sneaker not found.");
  }

  // --- comments ---
  if ((m = path.match(/^\/sneakers\/(\d+)\/comments$/))) {
    const sid = Number(m[1]);
    if (!db.sneakers.some((s) => s.id === sid)) return fail(404, "Sneaker not found.");
    if (method === "GET") {
      const roots = db.comments.filter((c) => c.sneakerId === sid && c.parentId === null).sort((a, b) => b.createdAt.localeCompare(a.createdAt) || b.id - a.id);
      const p = page(roots, q.cursor, Number(q.limit || 10));
      return ok({ ...p, total: db.comments.filter((c) => c.sneakerId === sid).length, items: p.items.map((c) => commentDto(db, c, me)) });
    }
    if (method === "POST") {
      if (!me) return fail(401, "Sign in to comment.");
      const text = (body.text || "").trim();
      if (!text) return fail(400, "Write something first.");
      let depth = 0;
      if (body.parentId) {
        const parent = db.comments.find((c) => c.id === Number(body.parentId));
        if (!parent) return fail(404, "The comment you replied to no longer exists.");
        if (parent.depth >= 4) return fail(400, "Replies can go at most 5 levels deep.");
        depth = parent.depth + 1;
      }
      const c = { id: db.nextCommentId++, sneakerId: sid, parentId: body.parentId ? Number(body.parentId) : null, depth, authorId: me.id, text, createdAt: new Date().toISOString(), editedAt: null };
      db.comments.push(c);
      save(db);
      return ok(commentDto(db, c, me), 201);
    }
  }
  if ((m = path.match(/^\/comments\/(\d+)$/))) {
    const c = db.comments.find((x) => x.id === Number(m[1]));
    if (!me) return fail(401, "Sign in first.");
    if (!c) return fail(404, "Comment not found.");
    if (method === "PUT") {
      if (c.authorId !== me.id) return fail(403, "You can only edit your own comments.");
      c.text = (body.text || "").trim();
      c.editedAt = new Date().toISOString();
      save(db);
      return ok(commentDto(db, c, me));
    }
    if (method === "DELETE") {
      if (c.authorId !== me.id && me.role !== "ADMIN") return fail(403, "You can't delete this comment.");
      removeCommentTree(db, c.id);
      save(db);
      return ok(null, 204);
    }
  }

  // --- admin ---
  if (seg[0] === "admin") {
    if (!me) return fail(401, "Sign in first.");
    if (me.role !== "ADMIN") return fail(403, "Admins only.");

    if (method === "GET" && path === "/admin/users") {
      let list = db.users.slice();
      if (q.q) list = list.filter((u) => (u.firstName + " " + u.lastName + " " + u.email).toLowerCase().includes(q.q.toLowerCase()));
      if (q.role) list = list.filter((u) => u.role === q.role);
      if (q.status) list = list.filter((u) => (q.status === "ACTIVE") === u.active);
      if (q.joinedWithinDays) list = list.filter((u) => Date.now() - new Date(u.createdAt).getTime() <= Number(q.joinedWithinDays) * 86400e3);
      list.sort((a, b) => b.id - a.id);
      return ok(page(list, q.cursor, limit));
    }

    if (path === "/admin/factories" && method === "GET") {
      let list = db.factories.slice();
      if (q.q) list = list.filter((f) => (f.name + " " + f.address).toLowerCase().includes(q.q.toLowerCase()));
      if (q.country) list = list.filter((f) => f.country.toLowerCase().includes(q.country.toLowerCase()));
      if (q.city) list = list.filter((f) => f.city.toLowerCase().includes(q.city.toLowerCase()));
      list.sort((a, b) => a.name.localeCompare(b.name));
      return ok(page(list, q.cursor, limit));
    }
    if (path === "/admin/factories" && method === "POST") {
      for (const k of ["name", "address", "city", "country"]) if (!(body[k] || "").trim()) return fail(400, "All fields are required.");
      const f = { id: db.nextId++, name: body.name.trim(), address: body.address.trim(), city: body.city.trim(), country: body.country.trim(), version: 0 };
      db.factories.push(f);
      save(db);
      return ok(f, 201);
    }
    if ((m = path.match(/^\/admin\/factories\/(\d+)$/))) {
      const f = db.factories.find((x) => x.id === Number(m[1]));
      if (!f) return fail(404, "This factory no longer exists.");
      if (method === "PUT") {
        if (Number(body.version) !== f.version) return fail(409, "Another admin changed this factory a moment ago.", { current: f });
        Object.assign(f, { name: body.name, address: body.address, city: body.city, country: body.country, version: f.version + 1 });
        save(db);
        return ok(f);
      }
      if (method === "DELETE") {
        db.factories = db.factories.filter((x) => x !== f);
        save(db);
        return ok(null, 204);
      }
    }

    if (path === "/admin/sneakers" && method === "POST") {
      if (!(body.name || "").trim() || !body.brandId) return fail(400, "Name and brand are required.");
      if (!body.sizes || !body.sizes.length) return fail(400, "Add at least one size.");
      if (!body.imageKeys || body.imageKeys.length < 2) return fail(400, "Add at least two images.");
      const s = { id: db.nextId++, name: body.name.trim(), brandId: Number(body.brandId), reference: "OK-" + String(db.nextId).padStart(7, "0"),
        images: body.imageKeys.map((key) => ({ key, url: null })), sizes: body.sizes, version: 0, createdAt: new Date().toISOString() };
      db.sneakers.push(s);
      save(db);
      return ok({ id: s.id }, 201);
    }
    if ((m = path.match(/^\/admin\/sneakers\/(\d+)$/))) {
      const s = db.sneakers.find((x) => x.id === Number(m[1]));
      if (!s) return fail(404, "This sneaker no longer exists.");
      if (method === "PUT") {
        if (Number(body.version) !== s.version) return fail(409, "Another admin changed this sneaker a moment ago.", { current: sneakerDetails(db, s) });
        if (!body.imageKeys || body.imageKeys.length < 2) return fail(400, "Keep at least two images.");
        const known = Object.fromEntries(s.images.map((i) => [i.key, i.url]));
        Object.assign(s, { name: body.name, brandId: Number(body.brandId), sizes: body.sizes, images: body.imageKeys.map((key) => ({ key, url: known[key] || null })), version: s.version + 1 });
        save(db);
        return ok(sneakerDetails(db, s));
      }
      if (method === "DELETE") {
        db.sneakers = db.sneakers.filter((x) => x !== s);
        db.comments = db.comments.filter((c) => c.sneakerId !== s.id);
        save(db);
        return ok(null, 204);
      }
    }
  }

  return fail(404, "No mock for " + method + " " + path);
}
