import { createRoot } from "react-dom/client";
import { App } from "./App.jsx";
import { applyTheme } from "./theme.js";
import "./styles.css";

// the icon for the Home screen (iPhone wants a picture, drawn here once)
try {
  const c = document.createElement("canvas");
  c.width = c.height = 180;
  const g = c.getContext("2d");
  g.fillStyle = "#050505";
  g.fillRect(0, 0, 180, 180);
  const k = 180 / 64;
  g.save();
  g.scale(k, k);
  g.translate(-2, 4);
  g.fillStyle = "#f1f1ef";
  g.globalAlpha = 0.55;
  g.fill(new Path2D("M22 16l4-3h17l-4 3z"));
  g.globalAlpha = 0.78;
  g.fill(new Path2D("M39 16l4-3v35l-4 3z"));
  g.globalAlpha = 1;
  g.fill(new Path2D("M22 16h17v35H22z"));
  g.restore();
  document.querySelector('link[rel="apple-touch-icon"]')?.setAttribute("href", c.toDataURL("image/png"));
} catch {}

let mode = "system";
try {
  mode = JSON.parse(localStorage.getItem("monolith_theme") || '"system"');
} catch {}
applyTheme(mode);
window.matchMedia("(prefers-color-scheme: dark)").addEventListener("change", () => applyTheme(mode));

createRoot(document.getElementById("root")).render(<App />);
