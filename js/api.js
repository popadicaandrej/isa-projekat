// Svi pozivi ka backend-u prolaze kroz ovaj fajl.
// Ugovor (putanje, telo zahteva, odgovori) je opisan u docs/API.md.
import { CONFIG } from "./config.js";
import { getToken, clearSession } from "./auth.js";
import { mockRequest } from "./mock.js";

export class ApiError extends Error {
  constructor(status, body) {
    super((body && body.message) || "Request failed (" + status + ")");
    this.status = status;
    this.body = body;
  }
}

export async function request(method, path, body) {
  if (CONFIG.MOCK) {
    const res = await mockRequest(method, path, body, getToken());
    if (res.status >= 400) throw new ApiError(res.status, res.body);
    return res.body;
  }

  const headers = { Accept: "application/json" };
  const token = getToken();
  if (token) headers.Authorization = "Bearer " + token;
  if (body !== undefined) headers["Content-Type"] = "application/json";

  const res = await fetch(CONFIG.API_BASE + path, {
    method,
    headers,
    body: body !== undefined ? JSON.stringify(body) : undefined,
  });

  let data = null;
  const text = await res.text();
  if (text) {
    try { data = JSON.parse(text); } catch { data = { message: text }; }
  }
  if (res.status === 401 && token) clearSession();
  if (!res.ok) throw new ApiError(res.status, data);
  return data;
}

export const api = {
  get: (path) => request("GET", path),
  post: (path, body) => request("POST", path, body ?? {}),
  put: (path, body) => request("PUT", path, body ?? {}),
  del: (path) => request("DELETE", path),
};

export function qs(params) {
  const p = new URLSearchParams();
  for (const [k, v] of Object.entries(params)) {
    if (v !== undefined && v !== null && v !== "" && v !== false) p.set(k, v);
  }
  const s = p.toString();
  return s ? "?" + s : "";
}

// Upload fajla direktno u BLOB skladište (MinIO/S3) preko presigned URL-a.
// Fajl NE prolazi kroz backend; backend samo izda URL i ključ.
export async function uploadFile(file, purpose, onProgress) {
  const { key, uploadUrl, previewUrl } = await api.post("/storage/upload-url", {
    purpose,
    contentType: file.type,
    fileName: file.name,
    size: file.size,
  });

  if (CONFIG.MOCK) {
    if (onProgress) onProgress(100);
    return { key, previewUrl: URL.createObjectURL(file) };
  }

  await new Promise((resolve, reject) => {
    const xhr = new XMLHttpRequest();
    xhr.open("PUT", uploadUrl);
    xhr.setRequestHeader("Content-Type", file.type);
    xhr.upload.onprogress = (e) => {
      if (onProgress && e.lengthComputable) onProgress(Math.round((e.loaded / e.total) * 100));
    };
    xhr.onload = () => (xhr.status < 300 ? resolve() : reject(new ApiError(xhr.status, { message: "Upload failed" })));
    xhr.onerror = () => reject(new ApiError(0, { message: "Upload failed" }));
    xhr.send(file);
  });
  return { key, previewUrl: previewUrl || URL.createObjectURL(file) };
}
