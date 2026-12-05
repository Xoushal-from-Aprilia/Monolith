import { useEffect, useRef, useState, useCallback, createContext, useContext } from "react";
import qrcode from "qrcode-generator";
import jsQR from "jsqr";
import { Icon } from "./icons.jsx";
import { t, locale } from "../core/i18n.js";

// ------------------------------------------------------------------ formatting

const fmtCache = new Map();
function fmt(opts) {
  const key = locale() + JSON.stringify(opts);
  let f = fmtCache.get(key);
  if (!f) fmtCache.set(key, (f = new Intl.DateTimeFormat(locale(), opts)));
  return f;
}
const cap = (s) => (s ? s[0].toUpperCase() + s.slice(1) : s);
export const timeOf = (ms) => fmt({ hour: "2-digit", minute: "2-digit" }).format(ms);
export const dayLong = (ms) => cap(fmt({ weekday: "long", day: "numeric", month: "long" }).format(ms));
export const dateShort = (ms) => fmt({ day: "numeric", month: "short", year: "numeric" }).format(ms);
export function sameDay(a, b) {
  const x = new Date(a);
  const y = new Date(b);
  return x.getFullYear() === y.getFullYear() && x.getMonth() === y.getMonth() && x.getDate() === y.getDate();
}
/** the time on the chat list: hour today, "Ieri", weekday this week, date before */
export function chatStamp(ms) {
  if (!ms) return "";
  const n = Date.now();
  if (sameDay(ms, n)) return timeOf(ms);
  if (sameDay(ms, n - 86400000)) return t("Ieri");
  if (n - ms < 6 * 86400000) return cap(fmt({ weekday: "short" }).format(ms));
  return fmt({ day: "numeric", month: "short" }).format(ms);
}
export function dayHeader(ms) {
  const n = Date.now();
  if (sameDay(ms, n)) return t("Oggi");
  if (sameDay(ms, n - 86400000)) return t("Ieri");
  return dayLong(ms);
}
export function ago(ms) {
  const d = Date.now() - ms;
  if (d < 60000) return t("adesso");
  if (d < 3600000) return t("{0} min fa", Math.floor(d / 60000));
  if (sameDay(ms, Date.now())) return t("oggi alle {0}", timeOf(ms));
  if (sameDay(ms, Date.now() - 86400000)) return t("ieri alle {0}", timeOf(ms));
  return dateShort(ms);
}
export function duration(ms) {
  const s = Math.max(0, Math.round(ms / 1000));
  return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0");
}

// ------------------------------------------------------------------ hooks

export function useMedia(q) {
  const [m, setM] = useState(() => window.matchMedia(q).matches);
  useEffect(() => {
    const mq = window.matchMedia(q);
    const f = () => setM(mq.matches);
    mq.addEventListener("change", f);
    return () => mq.removeEventListener("change", f);
  }, [q]);
  return m;
}

export function useTick(ms) {
  const [, set] = useState(0);
  useEffect(() => {
    const i = setInterval(() => set((x) => x + 1), ms);
    return () => clearInterval(i);
  }, [ms]);
}

// ------------------------------------------------------------------ small pieces

export function Avatar({ emoji, size = 44, online, ring, onClick, square }) {
  return (
    <span className={"av" + (square ? " sq" : "") + (onClick ? " tap" : "")} style={{ width: size, height: size, fontSize: size * 0.5 }} onClick={onClick}>
      <span className="av-e">{emoji || "🙂"}</span>
      {ring && <i className="av-ring" />}
      {online && <i className="av-dot" />}
    </span>
  );
}

export function Switch({ on, onChange, label, sub, disabled }) {
  return (
    <button className={"row switch" + (disabled ? " off" : "")} onClick={() => !disabled && onChange(!on)} role="switch" aria-checked={on}>
      <span className="row-text">
        <span className="row-title">{label}</span>
        {sub && <span className="row-sub">{sub}</span>}
      </span>
      <span className={"sw" + (on ? " on" : "")}><i /></span>
    </button>
  );
}

export function Row({ icon, title, sub, onClick, right, danger, children }) {
  return (
    <button className={"row" + (danger ? " danger" : "")} onClick={onClick} disabled={!onClick}>
      {icon && <span className="row-icon">{typeof icon === "string" ? <Icon name={icon} /> : icon}</span>}
      <span className="row-text">
        <span className="row-title">{title}</span>
        {sub && <span className="row-sub">{sub}</span>}
        {children}
      </span>
      {right}
    </button>
  );
}

export function Spinner({ size = 20 }) {
  return <span className="spin" style={{ width: size, height: size }} />;
}

export function Empty({ icon, title, text, children }) {
  return (
    <div className="empty">
      {icon && <div className="empty-icon">{typeof icon === "string" ? <Icon name={icon} size={30} stroke={1.5} /> : icon}</div>}
      <div className="empty-title">{title}</div>
      {text && <div className="empty-text">{text}</div>}
      {children}
    </div>
  );
}

// ------------------------------------------------------------------ dialogs and menus

const UiCtx = createContext(null);
export const useUi = () => useContext(UiCtx);

/** toasts, confirmations and menus for the whole app */
export function UiProvider({ children }) {
  const [toast, setToast] = useState(null);
  const [dialog, setDialog] = useState(null);
  const [menu, setMenu] = useState(null);
  const timer = useRef(0);
  const api = useRef({});
  api.current.toast = useCallback((text) => {
    setToast(text);
    clearTimeout(timer.current);
    timer.current = setTimeout(() => setToast(null), 2600);
  }, []);
  api.current.confirm = useCallback(
    (o) => new Promise((resolve) => setDialog({ ...o, resolve })),
    [],
  );
  api.current.menu = useCallback((o) => setMenu(o), []);
  api.current.closeMenu = useCallback(() => setMenu(null), []);
  return (
    <UiCtx.Provider value={api.current}>
      {children}
      {menu && <Menu {...menu} onClose={() => setMenu(null)} />}
      {dialog && (
        <Modal onClose={() => (dialog.resolve(false), setDialog(null))} small>
          <div className="dlg">
            {dialog.title && <h3>{dialog.title}</h3>}
            {dialog.text && <p>{dialog.text}</p>}
            <div className="dlg-actions">
              {!dialog.alert && <button className="btn ghost" onClick={() => (dialog.resolve(false), setDialog(null))}>{dialog.cancel || t("Annulla")}</button>}
              <button className={"btn" + (dialog.danger ? " danger" : "")} onClick={() => (dialog.resolve(true), setDialog(null))} autoFocus>
                {dialog.ok || t("OK")}
              </button>
            </div>
          </div>
        </Modal>
      )}
      {toast && <div className="toast" role="status">{toast}</div>}
    </UiCtx.Provider>
  );
}

export function Modal({ children, onClose, small, wide, title, full }) {
  useEffect(() => {
    const f = (e) => e.key === "Escape" && onClose?.();
    window.addEventListener("keydown", f);
    return () => window.removeEventListener("keydown", f);
  }, [onClose]);
  return (
    <div className="scrim" onMouseDown={(e) => e.target === e.currentTarget && onClose?.()}>
      <div className={"modal" + (small ? " small" : "") + (wide ? " wide" : "") + (full ? " full" : "")} role="dialog" aria-modal="true">
        {title && (
          <div className="modal-head">
            <h3>{title}</h3>
            <button className="icon-btn" onClick={onClose} aria-label={t("Chiudi")}><Icon name="close" /></button>
          </div>
        )}
        {children}
      </div>
    </div>
  );
}

/** a list of actions: [{icon, label, onClick, danger}] (+ a row of reactions on top) */
function Menu({ items, top, onClose, x, y }) {
  const ref = useRef(null);
  const [pos, setPos] = useState(null);
  useEffect(() => {
    const el = ref.current;
    if (!el || x == null || window.innerWidth < 700) return setPos(null);
    const r = el.getBoundingClientRect();
    setPos({ left: Math.min(x, window.innerWidth - r.width - 10), top: Math.min(y, window.innerHeight - r.height - 10) });
  }, [x, y]);
  return (
    <div className="scrim clear" onMouseDown={(e) => e.target === e.currentTarget && onClose()}>
      <div ref={ref} className={"menu" + (pos ? " at" : "")} style={pos || undefined}>
        {top}
        {items.filter(Boolean).map((it, i) => (
          <button key={i} className={"menu-item" + (it.danger ? " danger" : "")} onClick={() => (onClose(), it.onClick())}>
            {it.icon && <Icon name={it.icon} size={20} />}
            <span>{it.label}</span>
          </button>
        ))}
      </div>
    </div>
  );
}

// ------------------------------------------------------------------ emoji

export const EMOJI = {
  [t("Faccine")]: "😀 😃 😄 😁 😆 😅 🤣 😂 🙂 🙃 😉 😊 😇 🥰 😍 🤩 😘 😗 😚 😙 😋 😛 😜 🤪 😝 🤑 🤗 🤭 🤫 🤔 🤐 🤨 😐 😑 😶 😏 😒 🙄 😬 😌 😔 😪 🤤 😴 😷 🤒 🤕 🤢 🤮 🥵 🥶 🥴 😵 🤯 🤠 🥳 😎 🤓 🧐 😕 😟 🙁 😮 😯 😲 😳 🥺 😦 😧 😨 😰 😥 😢 😭 😱 😖 😣 😞 😓 😩 😫 🥱 😤 😡 😠 🤬 😈 👿 💀 💩 🤡 👻 👽 🤖".split(" "),
  [t("Gesti")]: "👍 👎 👌 🤌 🤏 ✌️ 🤞 🤟 🤘 🤙 👈 👉 👆 👇 ☝️ ✋ 🤚 🖐️ 🖖 👋 👏 🙌 👐 🤲 🤝 🙏 💪 🫶 ❤️ 🧡 💛 💚 💙 💜 🖤 🤍 🤎 💔 ❣️ 💕 💞 💓 💗 💖 💘 💝 🔥 ✨ ⭐ 🌟 💫 💥 💯 ✅ ❌ ❗ ❓ 💤 🎉 🎊 🎁 🎈".split(" "),
  [t("Natura")]: "🐶 🐱 🐭 🐹 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🐤 🦆 🦉 🐺 🐴 🦄 🐝 🦋 🐌 🐞 🐢 🐍 🐙 🐬 🐳 🦈 🌵 🌲 🌴 🌱 🌿 🍀 🍁 🍂 🌷 🌹 🌻 🌼 🌸 🌍 🌙 ☀️ ⛅ 🌧️ ⛈️ ❄️ 🌈 🌊".split(" "),
  [t("Cibo")]: "🍏 🍎 🍐 🍊 🍋 🍌 🍉 🍇 🍓 🍒 🍑 🥭 🍍 🥥 🥝 🍅 🥑 🥦 🌽 🥕 🥐 🍞 🧀 🥚 🍳 🥓 🍔 🍟 🍕 🌭 🥪 🌮 🌯 🍝 🍜 🍣 🍤 🍙 🍰 🎂 🍩 🍪 🍫 🍬 🍭 🍦 ☕ 🍵 🧃 🥤 🍺 🍻 🥂 🍷 🍹".split(" "),
  [t("Attività")]: "⚽ 🏀 🏈 ⚾ 🎾 🏐 🏉 🎱 🏓 🏸 🥊 🎯 ⛳ 🎣 🎿 🏂 🏄 🚴 🏊 🧘 🎮 🎲 🧩 🎨 🎬 🎤 🎧 🎸 🎹 🥁 🎺 🎻 📚 ✏️ 📷 💻 📱 ⌚ 💡 🔑 🏠 🚗 🚲 ✈️ 🚀 ⛵ 🗺️ 🏖️ 🏔️ 🎓 💼 💰 🛒 🎄".split(" "),
};

export function EmojiPicker({ onPick, compact }) {
  const cats = Object.keys(EMOJI);
  const [cat, setCat] = useState(cats[0]);
  return (
    <div className={"emoji-picker" + (compact ? " compact" : "")}>
      <div className="emoji-tabs">
        {cats.map((c) => (
          <button key={c} className={c === cat ? "on" : ""} onClick={() => setCat(c)}>{EMOJI[c][0]}</button>
        ))}
      </div>
      <div className="emoji-grid">
        {EMOJI[cat].map((e) => (
          <button key={e} onClick={() => onPick(e)}>{e}</button>
        ))}
      </div>
    </div>
  );
}

// ------------------------------------------------------------------ QR codes

export function QrCode({ text, size = 240, className = "" }) {
  const q = qrcode(0, "M");
  q.addData(text);
  q.make();
  const n = q.getModuleCount();
  let d = "";
  for (let y = 0; y < n; y++) for (let x = 0; x < n; x++) if (q.isDark(y, x)) d += `M${x} ${y}h1v1h-1z`;
  return (
    <svg className={"qr " + className} width={size} height={size} viewBox={`-2 -2 ${n + 4} ${n + 4}`} shapeRendering="crispEdges" role="img" aria-label={t("Codice QR")}>
      <rect x="-2" y="-2" width={n + 4} height={n + 4} fill="#fff" />
      <path d={d} fill="#050505" />
    </svg>
  );
}

/** the camera, looking for a QR code; [onResult](text) once */
export function QrScanner({ onResult, onClose, hint }) {
  const video = useRef(null);
  const [err, setErr] = useState(null);
  useEffect(() => {
    let stream;
    let raf;
    let stopped = false;
    const canvas = document.createElement("canvas");
    const g = canvas.getContext("2d", { willReadFrequently: true });
    (async () => {
      try {
        stream = await navigator.mediaDevices.getUserMedia({ video: { facingMode: "environment", width: { ideal: 1280 } }, audio: false });
        if (stopped) return stream.getTracks().forEach((x) => x.stop());
        const v = video.current;
        v.srcObject = stream;
        await v.play();
        const tick = () => {
          if (stopped) return;
          if (v.readyState >= 2 && v.videoWidth) {
            const k = Math.min(1, 640 / Math.max(v.videoWidth, v.videoHeight));
            canvas.width = Math.round(v.videoWidth * k);
            canvas.height = Math.round(v.videoHeight * k);
            g.drawImage(v, 0, 0, canvas.width, canvas.height);
            const img = g.getImageData(0, 0, canvas.width, canvas.height);
            const code = jsQR(img.data, img.width, img.height, { inversionAttempts: "dontInvert" });
            if (code?.data) {
              stopped = true;
              stream.getTracks().forEach((x) => x.stop());
              onResult(code.data);
              return;
            }
          }
          raf = requestAnimationFrame(tick);
        };
        tick();
      } catch {
        setErr(t("Non riesco ad aprire la fotocamera: controlla i permessi del browser."));
      }
    })();
    return () => {
      stopped = true;
      cancelAnimationFrame(raf);
      stream?.getTracks().forEach((x) => x.stop());
    };
  }, [onResult]);
  return (
    <Modal onClose={onClose} title={t("Scansiona")}>
      <div className="scanner">
        {err ? <p className="muted pad">{err}</p> : <video ref={video} playsInline muted />}
        {!err && <div className="scan-frame" />}
      </div>
      {hint && <p className="muted center pad">{hint}</p>}
    </Modal>
  );
}

export function copyText(text) {
  try {
    navigator.clipboard.writeText(text);
    return true;
  } catch {
    return false;
  }
}
