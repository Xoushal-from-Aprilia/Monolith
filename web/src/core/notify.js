// Notifications while the page is open (in another tab, minimised, or on another chat):
// the system's notification, a short sound, and the count in the tab's title.
import { S, MsgStatus } from "./store.js";

let openHandler = null;
export const onNotificationOpen = (f) => (openHandler = f);

export const canNotify = () => "Notification" in window;
export const notifyPermission = () => (canNotify() ? Notification.permission : "denied");

export async function askNotifications() {
  if (!canNotify()) return "denied";
  try {
    return await Notification.requestPermission();
  } catch {
    return "denied";
  }
}

let ac = null;
function beep(nudge) {
  try {
    if (S.kv.sound === false) return;
    ac = ac || new (window.AudioContext || window.webkitAudioContext)();
    const tones = nudge ? [660, 880, 660, 880] : [740, 988];
    tones.forEach((f, i) => {
      const o = ac.createOscillator();
      const g = ac.createGain();
      o.type = "sine";
      o.frequency.value = f;
      const t0 = ac.currentTime + i * 0.11;
      g.gain.setValueAtTime(0.0001, t0);
      g.gain.exponentialRampToValueAtTime(0.12, t0 + 0.015);
      g.gain.exponentialRampToValueAtTime(0.0001, t0 + 0.16);
      o.connect(g).connect(ac.destination);
      o.start(t0);
      o.stop(t0 + 0.18);
    });
  } catch {}
}

const live = new Map();

/** {tag, title, body, icon (emoji), open (conversation or screen), nudge} */
export function notify(n) {
  if (S.kv.notifyOff) return;
  beep(n.nudge);
  if (n.nudge) navigator.vibrate?.([120, 60, 120, 60, 200]);
  if (document.visibilityState === "visible" && document.hasFocus()) return;
  if (!canNotify() || Notification.permission !== "granted") return;
  try {
    live.get(n.tag)?.close();
    const x = new Notification(n.title, { body: n.body, tag: n.tag, icon: emojiIcon(n.icon), silent: true });
    x.onclick = () => {
      window.focus();
      if (n.open && openHandler) openHandler(n.open);
      x.close();
    };
    live.set(n.tag, x);
  } catch {}
}

export function closeNotification(tag) {
  live.get(tag)?.close();
  live.delete(tag);
}

const icons = new Map();
function emojiIcon(e) {
  if (!e) return undefined;
  if (icons.has(e)) return icons.get(e);
  try {
    const c = document.createElement("canvas");
    c.width = c.height = 96;
    const g = c.getContext("2d");
    g.fillStyle = "#1c1c1a";
    g.beginPath();
    g.arc(48, 48, 48, 0, Math.PI * 2);
    g.fill();
    g.font = "56px system-ui, 'Apple Color Emoji', 'Segoe UI Emoji', 'Noto Color Emoji'";
    g.textAlign = "center";
    g.textBaseline = "middle";
    g.fillText(e, 48, 52);
    const u = c.toDataURL("image/png");
    icons.set(e, u);
    return u;
  } catch {
    return undefined;
  }
}

/** "(3) Monolith" in the tab while messages wait */
export function updateTitle() {
  let n = 0;
  for (const m of S.messages.values()) if (!m.out && m.status < MsgStatus.READ && m.kind !== "system" && !S.conv.get(m.conv)?.muted) n++;
  const t = n > 0 ? `(${n > 99 ? "99+" : n}) Monolith` : "Monolith";
  if (document.title !== t) document.title = t;
  try {
    if (navigator.setAppBadge) n > 0 ? navigator.setAppBadge(n) : navigator.clearAppBadge();
  } catch {}
}
