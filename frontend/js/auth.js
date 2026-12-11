// Čuvanje JWT tokena i podataka o prijavljenom korisniku.
const TOKEN_KEY = "ok_token";
const USER_KEY = "ok_user";

export function saveSession(token, user) {
  localStorage.setItem(TOKEN_KEY, token);
  localStorage.setItem(USER_KEY, JSON.stringify(user));
}

export function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

export function getToken() {
  const token = localStorage.getItem(TOKEN_KEY);
  if (!token) return null;
  const payload = decodeJwt(token);
  if (payload && payload.exp && payload.exp * 1000 < Date.now()) {
    clearSession();
    return null;
  }
  return token;
}

export function currentUser() {
  if (!getToken()) return null;
  try {
    return JSON.parse(localStorage.getItem(USER_KEY));
  } catch {
    return null;
  }
}

export function isAdmin() {
  const u = currentUser();
  return !!u && u.role === "ADMIN";
}

// Klijentska zaštita stranica. Pravu zaštitu radi backend (JWT + uloga).
export function requireLogin() {
  if (!currentUser()) {
    location.href = "/auth.html?next=" + encodeURIComponent(location.pathname + location.search);
    return false;
  }
  return true;
}

export function requireAdmin() {
  if (!requireLogin()) return false;
  if (!isAdmin()) {
    location.href = "/index.html";
    return false;
  }
  return true;
}

export function decodeJwt(token) {
  try {
    const part = token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/");
    return JSON.parse(decodeURIComponent(escape(atob(part))));
  } catch {
    return null;
  }
}
