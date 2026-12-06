// Small helpers shared by the whole web app (same rules as the Android app's Core.kt)

export const now = () => Date.now();
export const nowSec = () => Math.floor(Date.now() / 1000);

/** a message or group id: a UUID without dashes, 24 characters (like newId() on the phone) */
export function newId() {
  const b = crypto.getRandomValues(new Uint8Array(16));
  b[6] = (b[6] & 0x0f) | 0x40;
  b[8] = (b[8] & 0x3f) | 0x80;
  return bytesToHex(b).slice(0, 24);
}

export const tagOf = (pk) => (pk || "").slice(0, 4);

export function bytesToHex(b) {
  let s = "";
  for (let i = 0; i < b.length; i++) s += b[i].toString(16).padStart(2, "0");
  return s;
}

export function hexToBytes(h) {
  if (h.length % 2) throw new Error("hex");
  const out = new Uint8Array(h.length / 2);
  for (let i = 0; i < out.length; i++) {
    const v = parseInt(h.substr(i * 2, 2), 16);
    if (Number.isNaN(v)) throw new Error("hex");
    out[i] = v;
  }
  return out;
}

export const isHex64 = (s) => typeof s === "string" && /^[0-9a-f]{64}$/.test(s);

export function b64encode(bytes) {
  let s = "";
  const step = 0x8000;
  for (let i = 0; i < bytes.length; i += step) s += String.fromCharCode.apply(null, bytes.subarray(i, i + step));
  return btoa(s);
}

export function b64decode(str) {
  const s = atob(str);
  const out = new Uint8Array(s.length);
  for (let i = 0; i < s.length; i++) out[i] = s.charCodeAt(i);
  return out;
}

const USERNAME = /^[a-z0-9_.]{3,20}$/;
export const normalizeUsername = (s) => (s || "").trim().toLowerCase().replace(/^@/, "");
export const isValidUsername = (s) => USERNAME.test(s);

/** a profile as the app sends it: {u, n, e, b} */
export function profileFrom(o) {
  o = o || {};
  const u = String(o.u || "");
  return { u, n: String(o.n || "") || u, e: String(o.e || "") || "🙂", b: String(o.b || "") };
}

export const clamp = (v, a, b) => Math.max(a, Math.min(b, v));

export function sleep(ms) {
  return new Promise((r) => setTimeout(r, ms));
}

/** -1, 0, 1 comparing dotted versions like 2.4.0 */
export function compareVersions(a, b) {
  const pa = String(a || "0").split(".").map((x) => parseInt(x, 10) || 0);
  const pb = String(b || "0").split(".").map((x) => parseInt(x, 10) || 0);
  for (let i = 0; i < Math.max(pa.length, pb.length); i++) {
    const d = (pa[i] || 0) - (pb[i] || 0);
    if (d) return d < 0 ? -1 : 1;
  }
  return 0;
}

export function humanSize(n) {
  if (n < 1024) return n + " B";
  if (n < 1024 * 1024) return (n / 1024).toFixed(0) + " KB";
  return (n / 1024 / 1024).toFixed(1).replace(".0", "") + " MB";
}

/** the device this page runs on, in a few words ("Chrome · Windows") */
export function deviceName() {
  const ua = navigator.userAgent;
  const os = /iPhone/.test(ua) ? "iPhone" : /iPad/.test(ua) ? "iPad" : /Android/.test(ua) ? "Android" : /Mac OS X|Macintosh/.test(ua) ? "Mac"
    : /Windows/.test(ua) ? "Windows" : /CrOS/.test(ua) ? "Chromebook" : /Linux/.test(ua) ? "Linux" : "Web";
  const br = /Edg\//.test(ua) ? "Edge" : /OPR\//.test(ua) ? "Opera" : /Firefox\//.test(ua) ? "Firefox" : /Chrome\//.test(ua) ? "Chrome"
    : /Safari\//.test(ua) ? "Safari" : "Browser";
  return br + " · " + os;
}

export const isIOS = () => /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === "MacIntel" && navigator.maxTouchPoints > 1);
export const isStandalone = () => window.matchMedia?.("(display-mode: standalone)").matches || navigator.standalone === true;

/** the Monolith site: the page itself when the app runs inside it (#app), otherwise monolith.support */
export const siteHref = () => (window.__monolithSite ? location.pathname + location.search : "https://monolith.support/");
