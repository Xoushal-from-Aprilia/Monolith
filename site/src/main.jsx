import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import App from "./App.jsx";
import "./styles.css";

// monolith.support/#app is Monolith on the web, inside this same page (web/src)
const isApp = () => /^#app(\/|$)/.test(location.hash);
const root = document.getElementById("root");

if (isApp()) {
  // the app has its own look: the site's styles go (the font stays)
  document.querySelectorAll('style, link[rel="stylesheet"]').forEach((e) => {
    if (!/fonts\.googleapis/.test(e.getAttribute("href") || "")) e.remove();
  });
  import("../../web/src/embed.jsx").then((m) => m.mountWebApp(root, { inSite: true }));
  // back to the site (a link or the back button)
  window.addEventListener("hashchange", () => !isApp() && location.reload());
} else {
  window.addEventListener("hashchange", () => isApp() && location.reload());
  createRoot(root).render(
    <StrictMode>
      <App />
    </StrictMode>,
  );
}
