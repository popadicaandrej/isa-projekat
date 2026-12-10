import { api, uploadFile } from "../api.js";
import { CONFIG } from "../config.js";
import { saveSession } from "../auth.js";
import { $, esc, toast } from "../ui.js";

const next = new URLSearchParams(location.search).get("next");
let photoKey = null;
let lastEmail = "";

function show(view) {
  $("#regForm").hidden = view !== "reg";
  $("#loginForm").hidden = view !== "login";
  $("#sent").hidden = view !== "sent";
  $("#tabReg").classList.toggle("on", view !== "login");
  $("#tabLogin").classList.toggle("on", view === "login");
}

$("#tabReg").addEventListener("click", () => show("reg"));
$("#tabLogin").addEventListener("click", () => show("login"));
$("#goLogin").addEventListener("click", () => show("login"));
if (location.hash === "#login") show("login");

// Formatiranje kartice: grupe po 4 cifre, datum MM/YY
$("[name=cardNumber]").addEventListener("input", (e) => {
  const d = e.target.value.replace(/\D/g, "").slice(0, 16);
  e.target.value = d.replace(/(.{4})/g, "$1 ").trim();
});
$("[name=cardExpiry]").addEventListener("input", (e) => {
  const d = e.target.value.replace(/\D/g, "").slice(0, 4);
  e.target.value = d.length > 2 ? d.slice(0, 2) + "/" + d.slice(2) : d;
});

$("#photo").addEventListener("change", async (e) => {
  const file = e.target.files[0];
  if (!file) return;
  if (!/^image\/(jpeg|png|webp)$/.test(file.type)) return toast("Use a JPG, PNG or WebP image.", true);
  if (file.size > 5 * 1024 * 1024) return toast("The image is larger than 5 MB.", true);
  $("#photoHint").textContent = "Uploading…";
  try {
    const res = await uploadFile(file, "avatar", (p) => { $("#photoHint").textContent = "Uploading… " + p + "%"; });
    photoKey = res.key;
    $("#photoPreview").innerHTML = `<img src="${esc(res.previewUrl)}" alt="Profile photo preview">`;
    $("#photoHint").textContent = "Photo added · " + file.name;
  } catch (err) {
    photoKey = null;
    $("#photoHint").textContent = "Upload failed. Try again.";
    toast(err.message, true);
  }
});

function validateRegistration(f) {
  const v = (n) => f.elements[n].value.trim();
  if (!photoKey) return "Add a profile photo.";
  if (!v("firstName") || !v("lastName")) return "Enter your first and last name.";
  if (!/^\S+@\S+\.\S+$/.test(v("email"))) return "Enter a valid email address.";
  if (f.elements.password.value.length < 8) return "Password needs at least 8 characters.";
  if (v("cardNumber").replace(/\D/g, "").length !== 16) return "Card number must have 16 digits.";
  if (!v("cardHolder")) return "Enter the name on the card.";
  const m = v("cardExpiry").match(/^(0[1-9]|1[0-2])\/(\d{2})$/);
  if (!m) return "Card expiry must be in MM/YY format.";
  const exp = new Date(2000 + Number(m[2]), Number(m[1]), 0, 23, 59);
  if (exp < new Date()) return "This card has expired.";
  return null;
}

$("#regForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const f = e.target;
  const err = validateRegistration(f);
  $("#regError").hidden = !err;
  if (err) { $("#regError").textContent = err; return; }
  const btn = f.querySelector("button[type=submit]");
  btn.disabled = true;
  try {
    lastEmail = f.elements.email.value.trim();
    const res = await api.post("/auth/register", {
      firstName: f.elements.firstName.value.trim(),
      lastName: f.elements.lastName.value.trim(),
      email: lastEmail,
      password: f.elements.password.value,
      profileImageKey: photoKey,
      card: {
        number: f.elements.cardNumber.value.replace(/\D/g, ""),
        holder: f.elements.cardHolder.value.trim(),
        expiry: f.elements.cardExpiry.value.trim(),
      },
    });
    $("#sentEmail").textContent = lastEmail;
    if (CONFIG.MOCK && res.mockActivationToken) {
      $("#mockLink").hidden = false;
      $("#mockLink").innerHTML = `Demo mode: <a href="/activate.html?token=${encodeURIComponent(res.mockActivationToken)}" style="text-decoration:underline">open the activation link</a>`;
    }
    show("sent");
  } catch (er) {
    $("#regError").hidden = false;
    $("#regError").textContent = er.message;
  } finally {
    btn.disabled = false;
  }
});

$("#loginForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const f = e.target;
  const btn = f.querySelector("button[type=submit]");
  btn.disabled = true;
  $("#loginError").hidden = true;
  try {
    lastEmail = f.elements.email.value.trim();
    const res = await api.post("/auth/login", { email: lastEmail, password: f.elements.password.value });
    saveSession(res.token, res.user);
    location.href = next && next.startsWith("/") && !next.startsWith("//") ? next : res.user.role === "ADMIN" ? "/admin/users.html" : "/index.html";
  } catch (er) {
    $("#loginError").hidden = false;
    $("#loginError").textContent = er.message;
  } finally {
    btn.disabled = false;
  }
});

async function resend() {
  const email = lastEmail || $("#loginForm").elements.email.value.trim();
  if (!email) return toast("Enter your email first.", true);
  try {
    await api.post("/auth/resend-activation", { email });
    toast("If the account isn't active yet, we sent a new link.");
  } catch (er) {
    toast(er.message, true);
  }
}
$("#resend").addEventListener("click", resend);
$("#resendSent").addEventListener("click", resend);
