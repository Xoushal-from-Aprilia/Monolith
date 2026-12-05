import { useEffect, useState } from "react";
import { S, useStore } from "./core/store.js";
import { restore } from "./core/account.js";
import { Welcome } from "./ui/Welcome.jsx";
import { Shell } from "./ui/Shell.jsx";
import { UiProvider } from "./ui/common.jsx";
import { Mark } from "./ui/icons.jsx";
import { applyTheme } from "./theme.js";
import { t } from "./core/i18n.js";

export function App() {
  useStore();
  const [ready, setReady] = useState(false);
  const [broken, setBroken] = useState(false);
  useEffect(() => {
    restore()
      .then(() => setReady(true))
      .catch(() => setBroken(true));
  }, []);
  useEffect(() => {
    if (!ready) return;
    const m = S.kv.theme || "system";
    try {
      localStorage.setItem("monolith_theme", JSON.stringify(m));
    } catch {}
    applyTheme(m);
  }, [ready, S.kv.theme]);
  if (broken)
    return (
      <div className="splash">
        <Mark size={48} />
        <p>{t("Questo browser non permette di salvare i dati (forse è una finestra privata).")}</p>
      </div>
    );
  if (!ready)
    return (
      <div className="splash">
        <Mark size={48} />
      </div>
    );
  return <UiProvider>{S.me ? <Shell /> : <Welcome />}</UiProvider>;
}
