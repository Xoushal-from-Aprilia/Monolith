import { createRoot } from "react-dom/client";
import { App } from "./App.jsx";
import { applyTheme } from "./theme.js";
import { getLang } from "./core/i18n.js";
import css from "./styles.css?inline";

const MARK = [
  ["M22 16l4-3h17l-4 3z", 0.55],
  ["M39 16l4-3v35l-4 3z", 0.78],
  ["M22 16h17v35H22z", 1],
];

function setMeta(name, content) {
  let m = document.head.querySelector(`meta[name="${name}"]`);
  if (!m) {
    m = document.createElement("meta");
    m.setAttribute("name", name);
    document.head.appendChild(m);
  }
  m.setAttribute("content", content);
}

function setLink(rel, href) {
  let l = document.head.querySelector(`link[rel="${rel}"]`);
  if (!l) {
    l = document.createElement("link");
    l.setAttribute("rel", rel);
    document.head.appendChild(l);
  }
  l.setAttribute("href", href);
}

/** the Home-screen icon (iPhone wants a picture: drawn here) */
function touchIcon() {
  try {
    const c = document.createElement("canvas");
    c.width = c.height = 180;
    const g = c.getContext("2d");
    g.fillStyle = "#050505";
    g.fillRect(0, 0, 180, 180);
    g.scale(180 / 64, 180 / 64);
    g.translate(-2, 4);
    g.fillStyle = "#f1f1ef";
    for (const [d, a] of MARK) {
      g.globalAlpha = a;
      g.fill(new Path2D(d));
    }
    return c.toDataURL("image/png");
  } catch {
    return null;
  }
}

/**
 * Monolith on the web, in this page: its own file (app.html) or inside the site
 * (monolith.support/#app, [inSite]). The page takes the app's look, title and Home-screen details.
 */
export function mountWebApp(root, { inSite = false } = {}) {
  window.__monolithSite = inSite;
  document.documentElement.lang = getLang();
  document.title = "Monolith";
  setMeta("viewport", "width=device-width, initial-scale=1, viewport-fit=cover, interactive-widget=resizes-content");
  setMeta("apple-mobile-web-app-capable", "yes");
  setMeta("mobile-web-app-capable", "yes");
  setMeta("apple-mobile-web-app-status-bar-style", "black-translucent");
  setMeta("apple-mobile-web-app-title", "Monolith");
  setMeta("description", "Monolith sul computer e su iPhone: le tue chat, i tuoi amici, i tuoi gruppi.");
  const icon = touchIcon();
  if (icon) {
    setLink("apple-touch-icon", icon);
    setLink("icon", icon);
  }
  const style = document.createElement("style");
  style.textContent = css;
  document.head.appendChild(style);

  let mode = "system";
  try {
    mode = JSON.parse(localStorage.getItem("monolith_theme") || '"system"');
  } catch {}
  applyTheme(mode);
  window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change", () => applyTheme(mode));
  createRoot(root).render(<App />);
}
