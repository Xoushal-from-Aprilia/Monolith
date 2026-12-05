// The heart of the web app: the Monolith protocol, ported from the phone's Messenger.kt.
// Payloads, ids and rules are the same, so phones and this page talk as equals.
// Everything this page sends is also copied to the account itself ("mine"), so the phone
// with the same account sees it too; the phone does the same for this page.
import { RelayPool, relayList } from "./relays.js";
import { wrap, unwrap, signed, verifyEvent, KIND_WRAP, KIND_EPHEMERAL, KIND_PROFILE } from "./envelope.js";
import {
  S, FriendStatus, MsgStatus, changed, setKv, putFriend, delFriend, putGroup, delGroup, metaOf, putMeta, memberList, isAdmin,
  getMsg, insertMsg, updateMsg, deleteMsg, clearConv, setReaction, setVote, convSetting, setConv, markProcessed, markSeen, prune,
  saveMedia, dropMedia, putChunks, mediaBlob,
} from "./store.js";
import { now, nowSec, newId, isHex64, b64encode, b64decode, profileFrom, normalizeUsername, compareVersions, sleep, hexToBytes } from "./util.js";
import { t } from "./i18n.js";
import { strip } from "./rich.js";
import { nip19 } from "nostr-tools";
import { notify } from "./notify.js";

export const CHUNK_BYTES = 20 * 1024;
export const TTL_MESSAGE = 30 * 86400;
export const TTL_CHUNK = 14 * 86400;
export const TTL_LIVE = 120;
export const PRESENCE_WINDOW = 100_000;
export const QUICK_REACTIONS = ["❤️", "👍", "😂", "😮", "😢", "🔥", "🙏"];
/** the version this page was made with; the official one is read from the site's list when possible */
export const WEB_VERSION = "2.11.0";
const OFFICIAL_URL = "https://raw.githubusercontent.com/Xoushal-from-Aprilia/Monolith/main/site/data/builds.json";

export const relays = new RelayPool();
const wrapToMsg = new Map();
const liveSeen = new Set();
const liveOrder = [];
const lastTypingSent = new Map();
const lastPresenceReply = new Map();
let started = false;
let queue = Promise.resolve();
const timers = [];

export const me = () => S.me;
export const myPub = () => S.me?.pk || "";
export const deviceId = () => S.kv.device || "";
export const isOnline = (pk) => now() - (S.online.get(pk) || 0) < PRESENCE_WINDOW;
const visible = () => document.visibilityState === "visible";
const appVersion = () => {
  const o = S.kv.official;
  return o && compareVersions(o, WEB_VERSION) > 0 ? o : WEB_VERSION;
};

// ================================================================== lifecycle

export function start() {
  if (started || !S.me) return;
  started = true;
  const k = S.me;
  relays.start(relayList());
  relays.onState((n) => {
    S.relayCount = n;
    changed(null);
  });
  relays.subscribe("inbox", () => {
    const last = S.kv.lastWrapSec || 0;
    const since = (last > 0 ? last : nowSec() - 30 * 86400) - 900;
    return [{ kinds: [KIND_WRAP], "#p": [k.pk], since }];
  });
  relays.subscribe("live", () => [{ kinds: [KIND_EPHEMERAL], "#p": [k.pk], since: nowSec() - 20 }]);
  relays.onEvent((ev) => {
    queue = queue.then(() => handleWrap(ev)).catch((e) => console.warn("wrap", e));
  });
  relays.onOk((id, ok) => {
    const msgId = wrapToMsg.get(id);
    if (!msgId || !ok) return;
    wrapToMsg.delete(id);
    raiseStatus(msgId, MsgStatus.SENT);
  });
  publishProfile();
  timers.push(
    setTimeout(async () => {
      hello();
      resendPending();
      prune();
      const before = appVersion();
      await refreshOfficial();
      if (appVersion() !== before) publishProfile();
    }, 2500),
  );
  timers.push(setInterval(() => visible() && sendPresenceToAll(), 45_000));
  timers.push(setInterval(sweepExpired, 30_000));
  timers.push(setInterval(() => {
    let ch = false;
    for (const [c, v] of S.typing) if (v.until < now()) {
      S.typing.delete(c);
      ch = true;
    }
    if (ch) changed(null);
  }, 1500));
  document.addEventListener("visibilitychange", onVisible);
  window.addEventListener("online", () => relays.reconnectNow());
  setTimeout(() => visible() && sendPresenceToAll(), 4000);
}

export function stop() {
  started = false;
  timers.forEach((x) => {
    clearTimeout(x);
    clearInterval(x);
  });
  timers.length = 0;
  relays.stop();
  document.removeEventListener("visibilitychange", onVisible);
}

function onVisible() {
  if (!visible()) return;
  relays.reconnectNow();
  sendPresenceToAll();
  if (S.active) markRead(S.active);
}

/** the official version, from the download site's list (so phones always recognise this page) */
async function refreshOfficial() {
  try {
    const ctl = new AbortController();
    setTimeout(() => ctl.abort(), 8000);
    const r = await fetch(OFFICIAL_URL, { cache: "no-store", signal: ctl.signal });
    if (!r.ok) return;
    const o = await r.json();
    const best = Object.keys(o).filter((v) => o[v] > 0).sort(compareVersions).pop();
    if (best) setKv("official", best);
  } catch {}
}

// ================================================================== transport

function publishWrapped(to, payload, ephemeral, ttl, msgId) {
  const k = S.me;
  if (!k || !isHex64(to)) return null;
  // which app and version sent it: phones only recognise the official version
  payload.av = appVersion();
  payload.ae = "web";
  const ev = wrap(k.sk, to, payload, ephemeral, ttl);
  if (msgId) wrapToMsg.set(ev.id, msgId);
  relays.publish(ev);
  return ev;
}

export function sendStored(to, payload, ttl = TTL_MESSAGE, msgId) {
  const ev = publishWrapped(to, payload, false, ttl, msgId);
  mirror(to, payload, ttl);
  return ev;
}

export function sendLive(to, payload) {
  publishWrapped(to, payload, true, TTL_LIVE);
}

// ------------------------------------------------------------------ copies for my other devices

const MIRROR = new Set(["msg", "chunk", "react", "edit", "del", "vote", "pin", "ttl", "ack", "freq", "facc", "frem", "grp", "gleave", "prof", "status", "once"]);
const mirrored = new Map();

function hash(s) {
  let h = 0x811c9dc5;
  for (let i = 0; i < s.length; i++) {
    h ^= s.charCodeAt(i);
    h = Math.imul(h, 0x01000193);
  }
  return (h >>> 0).toString(36) + s.length;
}

/** the same payload, once, to the account itself: the phone (and other pages) apply it as mine */
function mirror(to, payload, ttl, extra) {
  const t0 = payload.t;
  if (!MIRROR.has(t0) || !S.me) return;
  if (t0 === "ack" && payload.s !== MsgStatus.READ) return;
  const { av, ae, ...p } = payload;
  void av;
  void ae;
  const wide = t0 === "prof" || t0 === "status";
  const key = hash((wide ? t0 : p.g ? "g" : to) + "|" + JSON.stringify(p));
  const nowMs = now();
  if ((mirrored.get(key) || 0) > nowMs - 120_000) return;
  mirrored.set(key, nowMs);
  if (mirrored.size > 400) for (const [k] of mirrored) {
    mirrored.delete(k);
    if (mirrored.size < 300) break;
  }
  const box = { t: "mine", dv: deviceId(), to, p, ...(extra || {}) };
  publishWrapped(S.me.pk, box, false, ttl);
}

/** something only for my other devices (hello, bye, need) */
function toMine(payload, ttl = 7 * 86400) {
  if (!S.me) return;
  publishWrapped(S.me.pk, { t: "mine", dv: deviceId(), ...payload }, false, ttl);
}

function hello() {
  const last = S.kv.helloAt || 0;
  if (now() - last < 6 * 3_600_000) return;
  setKv("helloAt", now());
  toMine({ k: "hello", n: S.kv.deviceName || "Web" }, 30 * 86400);
}

/** the phone sends back friends, groups and recent chats (an account opened with the recovery code) */
export function askPhoneForData() {
  toMine({ k: "need" }, 3600);
}

// ================================================================== incoming

function rememberLive(id) {
  if (liveSeen.has(id)) return false;
  liveSeen.add(id);
  liveOrder.push(id);
  if (liveOrder.length > 2000) liveSeen.delete(liveOrder.shift());
  return true;
}

async function handleWrap(ev) {
  const k = S.me;
  if (!k) return;
  if (ev.kind !== KIND_WRAP && ev.kind !== KIND_EPHEMERAL) return;
  if (ev.kind === KIND_WRAP && S.seen.has(ev.id)) return;
  // a moment to breathe while hundreds of old envelopes arrive at once
  await new Promise((r) => setTimeout(r, 0));
  const inner = unwrap(k.sk, k.pk, ev);
  if (ev.kind === KIND_WRAP) markSeen(ev.id);
  if (!inner) return;
  if (!rememberLive(inner.id)) return;
  if (ev.kind === KIND_WRAP) {
    if (!markProcessed(inner.id)) return;
    if (ev.created_at > (S.kv.lastWrapSec || 0) && ev.created_at <= nowSec() + 60) setKv("lastWrapSec", ev.created_at);
  } else if (nowSec() - inner.createdAt > 90) return;
  const p = inner.payload;
  if (!p || typeof p !== "object") return;
  if (inner.from === k.pk) return handleSelf(p, inner.createdAt * 1000);
  return handlePayload(inner.from, p, inner.createdAt * 1000);
}

export async function handlePayload(from, p, sentAt) {
  const friend = S.friends.get(from);
  const isFriend = friend?.st === FriendStatus.FRIEND;
  switch (p.t) {
    case "freq": return onFriendRequest(from, p, friend);
    case "facc": return onFriendAccept(from, p, friend);
    case "frem": if (friend && friend.st !== FriendStatus.KNOWN) delFriend(from); return;
    case "prof": if (friend) onProfile(friend, p); return;
    case "msg": return onMessage(from, p, sentAt, friend);
    case "chunk": return onChunk(from, p, false);
    case "ack": return onAck(from, p);
    case "react": return onReact(from, p, friend);
    case "pin": return onPin(from, p, friend);
    case "status":
      if (isFriend) {
        const u = Number(p.u) || 0;
        if (u > now()) S.statuses.set(from, { e: String(p.e || "").slice(0, 8), x: String(p.x || "").slice(0, 80), u: Math.min(u, now() + 86_400_000) });
        else S.statuses.delete(from);
        setKv("statuses", Object.fromEntries(S.statuses));
      }
      return;
    case "edit": return onEdit(from, p);
    case "del": return onDelete(from, p);
    case "vote": return onVote(from, p, friend);
    case "once": return onOnceOpened(from, p, friend);
    case "noshot": return onNoShot(from, p, friend);
    case "shot": return onShot(from, p, friend);
    case "ttl": return onTtl(from, p, friend);
    case "grp": return onGroup(from, p, isFriend);
    case "gleave": return onGroupLeave(from, p);
    case "pres": if (isFriend) onPresence(from, p); return;
    case "typing": return onTyping(from, p, isFriend);
    default:
  }
}

function markOnline(pk) {
  S.online.set(pk, now());
  const f = S.friends.get(pk);
  if (f) {
    f.ls = now();
    putFriend(f);
  } else changed(null);
}

function onPresence(from, p) {
  markOnline(from);
  if (p.q && visible()) {
    const last = lastPresenceReply.get(from) || 0;
    if (now() - last > 20_000) {
      lastPresenceReply.set(from, now());
      sendLive(from, { t: "pres", q: false });
    }
  }
}

function sendPresenceToAll() {
  if (!S.me) return;
  for (const f of S.friends.values()) if (f.st === FriendStatus.FRIEND) sendLive(f.pk, { t: "pres", q: true });
}

function onTyping(from, p, isFriend) {
  const g = p.g || "";
  const conv = g ? "g:" + g : isFriend ? from : null;
  if (!conv) return;
  S.typing.set(conv, { pk: from, until: now() + 4500 });
  if (isFriend) markOnline(from);
  else changed(null);
}

// ------------------------------------------------------------------ friends

function friendFrom(pk, prof, st, old) {
  return { ...(old || {}), pk, u: prof.u, n: prof.n, e: prof.e, b: prof.b, st, c: old?.c || now(), v: old?.v || false };
}

function readExtras(pk, p) {
  const f = S.friends.get(pk);
  if (!f) return;
  const n = { ...f };
  if ("bd" in p) n.bd = String(p.bd || "");
  if ("cv" in p) n.cv = String(p.cv || "");
  if ("bg" in p) n.bg = p.bg;
  if ("bf" in p) n.bf = String(p.bf || "");
  putFriend(n);
}

function onFriendRequest(from, p, existing) {
  const prof = profileFrom(p);
  if (existing?.st === FriendStatus.FRIEND) return sendStored(from, profilePayload("facc"));
  if (existing?.st === FriendStatus.OUTGOING) {
    putFriend(friendFrom(from, prof, FriendStatus.FRIEND, existing));
    sendStored(from, profilePayload("facc"));
    notify({ tag: "f" + from, title: prof.n, body: t("Ha accettato la tua richiesta di amicizia"), icon: prof.e });
    return;
  }
  putFriend(friendFrom(from, prof, FriendStatus.INCOMING, existing));
  notify({ tag: "f" + from, title: t("Richiesta di amicizia"), body: prof.e + " " + prof.n + " @" + prof.u, icon: prof.e, open: "friends" });
}

function onFriendAccept(from, p, existing) {
  if (!existing || existing.st === FriendStatus.INCOMING || existing.st === FriendStatus.KNOWN) return;
  const prof = profileFrom(p);
  const was = existing.st === FriendStatus.FRIEND;
  putFriend(friendFrom(from, prof, FriendStatus.FRIEND, existing));
  readExtras(from, p);
  if (!was) {
    notify({ tag: "f" + from, title: prof.n, body: t("Ha accettato la tua richiesta di amicizia"), icon: prof.e });
    sendStored(from, profilePayload("prof"));
  }
}

function onProfile(friend, p) {
  const prof = profileFrom(p);
  putFriend({ ...friend, u: prof.u, n: prof.n, e: prof.e, b: prof.b });
  readExtras(friend.pk, p);
}

// ------------------------------------------------------------------ conversations

function convFor(from, p, friend) {
  const g = p.g || "";
  if (g) return inGroup(g, from) ? "g:" + g : null;
  return friend?.st === FriendStatus.FRIEND ? from : null;
}

function inGroup(gid, pk) {
  const g = S.groups.get(gid);
  return !!g && memberList(g).includes(pk);
}

const canWrite = (gid, pk) => !metaOf(gid).sa || isAdmin(S.groups.get(gid), pk);

function onMessage(from, p, sentAt, friend) {
  const conv = convFor(from, p, friend);
  if (!conv) return;
  const id = String(p.id || "");
  if (!id) return;
  const kind = p.k || "text";
  if (conv.startsWith("g:") && !canWrite(conv.slice(2), from)) return;
  const isActive = S.active === conv && visible();
  const ex = p.ex && typeof p.ex === "object" ? p.ex : null;
  const ts = Math.min(Number(p.ts) || sentAt, now());
  const exp = Number(p.exp) || 0;
  const n = Number(ex?.n) || 0;
  const msg = {
    id, conv, sender: from, out: false, ts, kind, text: String(p.x || ""), ex,
    status: isActive ? MsgStatus.READ : MsgStatus.PENDING, progress: n > 0 ? 0 : 1,
    exp: exp > 0 ? Math.min(ts + exp * 1000, now() + exp * 1000) : 0, edited: false, media: false,
  };
  if (!insertMsg(msg)) return;
  S.typing.delete(conv);
  if (n > 0) tryAssemble(id);
  sendStored(from, { t: "ack", ids: [id], s: isActive ? MsgStatus.READ : MsgStatus.DELIVERED }, 7 * 86400);
  const stale = kind === "place" && now() - ts > 2 * 3_600_000;
  const mine = myPub();
  const mentioned = !!ex && (ex.all === true || (Array.isArray(ex.mn) && ex.mn.includes(mine)));
  if (mentioned && !isActive) setConv(conv, { mention: true });
  const muted = convSetting(conv).muted && !mentioned && kind !== "sos";
  if (!isActive && !stale && !muted) {
    const group = conv.startsWith("g:") ? S.groups.get(conv.slice(2)) : null;
    const sender = friend || S.friends.get(from);
    const who = sender?.n || t("Qualcuno");
    const title = mentioned && group ? t("{0} ti ha menzionato in {1}", who, group.name) : group?.name || sender?.n || "Monolith";
    notify({ tag: conv, title, body: (group ? who + ": " : "") + previewText(msg), icon: group?.emoji || sender?.e || "🙂", open: conv, nudge: kind === "nudge" });
  }
}

export function previewText(m) {
  const ex = m.ex || {};
  switch (m.kind) {
    case "photo": return ex.once ? "📷 " + t("Foto a vista unica") : m.text ? "📷 " + m.text : "📷 " + t("Foto");
    case "voice": return "🎤 " + t("Messaggio vocale");
    case "file": return "📎 " + (ex.name || t("File"));
    case "video": return "🎬 " + (m.text || t("Video"));
    case "event": return "📅 " + (ex.title || t("Evento"));
    case "loc": return "📍 " + t("Posizione");
    case "nudge": return "📳 " + t("Trillo!");
    case "poll": return "📊 " + (ex.q || t("Sondaggio"));
    case "call": return "📞 " + m.text;
    case "deleted": return "🚫 " + t("Messaggio eliminato");
    case "scratch": return "✨ " + t("Messaggio da grattare");
    case "game": return "🎮 " + t("Gioco");
    case "dice": return (ex.d === "coin" ? "🪙 " : "🎲 ") + m.text;
    case "board": return "🎨 " + t("Lavagna condivisa");
    case "sticker": return "🖼️ " + t("Sticker");
    case "sos": return "🆘 " + (m.out ? t("Hai chiesto aiuto") : t("Ha bisogno di aiuto"));
    case "place": return "📍 " + (m.out ? t("Hai raggiunto {0}", ex.n || m.text) : t("Ha raggiunto {0}", ex.n || m.text));
    case "text": return ex.tt ? "📌 " + ex.tt : strip(m.text);
    default: return m.text;
  }
}

// ------------------------------------------------------------------ media in pieces

function onChunk(from, p, mineTo) {
  const id = String(p.id || "");
  if (!id) return;
  const g = p.g || "";
  if (mineTo !== false) {
    // a piece of something I sent from another device
    if (g ? !S.groups.has(g) : S.friends.get(mineTo)?.st !== FriendStatus.FRIEND) return;
  } else if (g) {
    if (!inGroup(g, from)) return;
  } else if (S.friends.get(from)?.st !== FriendStatus.FRIEND) return;
  const i = Number(p.i);
  const n = Number(p.n);
  if (!(n > 0) || i < 0 || i >= n || n > 400 || typeof p.d !== "string") return;
  const c = S.chunks.get(id) || { n, parts: {}, at: now() };
  c.parts[i] = p.d;
  c.at = now();
  putChunks(id, c);
  tryAssemble(id);
}

function sniffType(kind, bytes, ex) {
  if (kind === "voice") return bytes[0] === 0x1a && bytes[1] === 0x45 ? "audio/webm" : bytes[0] === 0x4f && bytes[1] === 0x67 ? "audio/ogg" : "audio/mp4";
  if (kind === "photo") return "image/jpeg";
  if (kind === "video") return "video/mp4";
  if (kind === "sticker") return "image/webp";
  return ex?.mime || "application/octet-stream";
}

const assembling = new Set();
async function tryAssemble(id) {
  const m = getMsg(id);
  if (!m || m.media || assembling.has(id)) return;
  const n = Number(m.ex?.n) || 0;
  if (n <= 0) return;
  const c = S.chunks.get(id);
  const count = c ? Object.keys(c.parts).length : 0;
  if (count < n) {
    updateMsg(id, { progress: count / n });
    return;
  }
  assembling.add(id);
  try {
    const parts = [];
    let size = 0;
    for (let i = 0; i < n; i++) {
      const b = b64decode(c.parts[i]);
      parts.push(b);
      size += b.length;
    }
    const all = new Uint8Array(size);
    let o = 0;
    for (const b of parts) {
      all.set(b, o);
      o += b.length;
    }
    await saveMedia(id, new Blob([all], { type: sniffType(m.kind, all, m.ex) }));
    updateMsg(id, { progress: 1, media: true });
    putChunks(id, null);
  } finally {
    assembling.delete(id);
  }
}

// ------------------------------------------------------------------ receipts, reactions, edits

function raiseStatus(id, s) {
  const m = getMsg(id);
  if (m && m.status < s) updateMsg(id, { status: s });
}

function onAck(from, p) {
  const ids = Array.isArray(p.ids) ? p.ids : [];
  const s = Math.max(MsgStatus.DELIVERED, Math.min(MsgStatus.READ, Number(p.s) || MsgStatus.DELIVERED));
  for (const id of ids) {
    const m = getMsg(id);
    if (!m) continue;
    raiseStatus(id, s);
    if (m.out && m.conv.startsWith("g:")) updateMsg(id, (x) => ({ rc: { ...(x.rc || {}), [from]: Math.max(s, x.rc?.[from] || 0) } }));
  }
}

function onReact(from, p, friend) {
  const conv = convFor(from, p, friend);
  const m = getMsg(p.id);
  if (!conv || !m || m.conv !== conv) return;
  setReaction(m.id, from, String(p.e || ""));
}

function onEdit(from, p) {
  const m = getMsg(p.id);
  if (!m || m.sender !== from || m.kind === "deleted") return;
  updateMsg(m.id, { text: String(p.x || ""), edited: true });
}

const canModerate = (conv, pk) => conv.startsWith("g:") && isAdmin(S.groups.get(conv.slice(2)), pk);

function markDeleted(id) {
  dropMedia(id);
  updateMsg(id, { kind: "deleted", text: "", ex: null, media: false, progress: 1 });
}

function onDelete(from, p) {
  const m = getMsg(p.id);
  if (!m) return;
  if (m.sender !== from && !canModerate(m.conv, from)) return;
  markDeleted(m.id);
}

function onVote(from, p, friend) {
  const conv = convFor(from, p, friend);
  const m = getMsg(p.id);
  if (!conv || !m || m.conv !== conv || m.kind !== "poll") return;
  setVote(m.id, from, (Array.isArray(p.o) ? p.o : []).map((x) => Number(x) || 0));
}

function onPin(from, p, friend) {
  const conv = convFor(from, p, friend);
  if (!conv) return;
  const id = String(p.id || "");
  if (id) {
    const m = getMsg(id);
    if (!m || m.conv !== conv) return;
  }
  setConv(conv, { pin: id || null });
}

export function ttlLabel(sec) {
  if (sec <= 0) return t("Disattivati");
  if (sec <= 3600) return t("1 ora");
  if (sec <= 86400) return t("24 ore");
  return t("7 giorni");
}

const ttlSystemText = (who, sec) =>
  sec <= 0 ? t("{0} ha disattivato i messaggi effimeri", who) : t("{0} ha attivato i messaggi effimeri: {1}", who, ttlLabel(sec));

function systemNote(conv, from, out, text) {
  insertMsg({ id: newId(), conv, sender: from, out, ts: now(), kind: "system", text, ex: null, status: MsgStatus.READ, progress: 1, exp: 0 });
}

function onTtl(from, p, friend) {
  const conv = convFor(from, p, friend);
  if (!conv) return;
  const sec = Math.max(0, Number(p.s) || 0);
  setConv(conv, { ttl: sec });
  systemNote(conv, from, false, ttlSystemText((friend || S.friends.get(from))?.n || t("Qualcuno"), sec));
}

function onOnceOpened(from, p, friend) {
  const conv = convFor(from, p, friend);
  const m = getMsg(p.id);
  if (!conv || !m || m.conv !== conv || m.kind !== "photo") return;
  const by = Array.isArray(m.ex?.ob) ? m.ex.ob : [];
  if (by.includes(from)) return;
  updateMsg(m.id, { ex: { ...(m.ex || {}), ob: [...by, from] } });
  if (m.out && !conv.startsWith("g:")) {
    dropMedia(m.id);
    updateMsg(m.id, { media: false, gone: true });
  }
}

function onNoShot(from, p, friend) {
  const conv = convFor(from, p, friend);
  if (!conv) return;
  const who = (friend || S.friends.get(from))?.n || t("Qualcuno");
  setConv(conv, { noshot: !!p.on });
  systemNote(conv, from, false, p.on ? t("{0} ha bloccato gli screenshot in questa chat", who) : t("{0} ha riattivato gli screenshot in questa chat", who));
}

function onShot(from, p, friend) {
  const conv = convFor(from, p, friend);
  if (!conv) return;
  const who = (friend || S.friends.get(from))?.n || t("Qualcuno");
  systemNote(conv, from, false, "📸 " + t("{0} ha fatto uno screenshot della chat", who));
}

// ------------------------------------------------------------------ groups

// shards, albums and stories are groups too, but they stay on the phone for now
const phoneOnly = (gid) => /^(shard\.|album\.|story\.)/.test(gid);

function onGroup(from, p, isFriend) {
  const gid = String(p.g || "");
  const k = S.me;
  if (!gid || !k || phoneOnly(gid)) return;
  const existing = S.groups.get(gid);
  if (!existing && !isFriend) return;
  const meta = metaOf(gid);
  const members = [...new Set((Array.isArray(p.m) ? p.m : []).filter(isHex64))];
  const incomingMeta = p.meta && typeof p.meta === "object" ? normMeta(gid, p.meta) : null;
  const fromAdmin = !existing || isAdmin(existing, from);
  if (existing && !memberList(existing).includes(from) && !fromAdmin) return;
  learnPeople(members, p.mp);
  const who = S.friends.get(from)?.n || t("Qualcuno");

  if (existing && !fromAdmin) {
    const old = memberList(existing);
    const added = meta.aa ? members.filter((x) => !old.includes(x)) : [];
    const info = meta.ea;
    const g2 = {
      ...existing,
      members: [...old, ...added],
      name: info ? String(p.name ?? existing.name).slice(0, 60) : existing.name,
      emoji: info ? String(p.e ?? existing.emoji).slice(0, 8) : existing.emoji,
    };
    putGroup(g2);
    if (info && incomingMeta && incomingMeta.u > meta.u) putMeta({ ...meta, ds: incomingMeta.ds, cv: incomingMeta.cv, cl: incomingMeta.cl, u: incomingMeta.u });
    changeNotes(existing, g2, from, who, meta, info ? incomingMeta : null, p.jl || "");
    return;
  }
  if (!members.includes(k.pk)) {
    if (existing) {
      delGroup(gid);
      if (p.del) clearConv("g:" + gid);
    }
    return;
  }
  const creator = isHex64(p.cr) && members.includes(p.cr) ? p.cr : existing?.admin || from;
  const group = {
    id: gid, name: String(p.name || t("Gruppo")).slice(0, 60), emoji: String(p.e || "💬").slice(0, 8), members,
    admin: existing?.admin || creator, createdAt: existing?.createdAt || now(),
  };
  putGroup(group);
  if (incomingMeta && incomingMeta.u >= meta.u) putMeta(incomingMeta);
  if (!existing) {
    const creatorF = S.friends.get(from);
    const name = creatorF?.n || t("Qualcuno");
    systemNote("g:" + gid, from, false, t("{0} ti ha aggiunto al gruppo", name));
    notify({ tag: "g:" + gid, title: group.name, body: name + ": " + t("Ti ha aggiunto al gruppo"), icon: group.emoji, open: "g:" + gid });
  } else changeNotes(existing, group, from, who, meta, incomingMeta, p.jl || "");
}

/** a group's settings as the phone sends them (GroupMeta.toJson) */
function normMeta(id, o) {
  const arr = (x) => (Array.isArray(x) ? x : []);
  return {
    id, ds: String(o.ds || "").slice(0, 500), ad: [...new Set(arr(o.ad).filter(isHex64))], ea: !!o.ea, aa: !!o.aa, sa: !!o.sa, ap: !!o.ap,
    lk: String(o.lk || "").replace(/[^A-Za-z0-9]/g, "").slice(0, 32), cl: String(o.cl || "").slice(0, 16), cv: String(o.cv || "").slice(0, 16),
    rx: arr(o.rx).map(String).slice(0, 12), tt: o.tt && typeof o.tt === "object" ? o.tt : {}, u: Number(o.u) || 0,
  };
}

function learnPeople(members, mp) {
  if (!mp || typeof mp !== "object") return;
  for (const pk of members) {
    if (pk === myPub() || S.friends.has(pk)) continue;
    const o = mp[pk];
    if (!o) continue;
    putFriend(friendFrom(pk, profileFrom(o), FriendStatus.KNOWN));
  }
}

function changeNotes(old, n, from, who, meta, newMeta, joinedLink) {
  const conv = "g:" + old.id;
  const k = myPub();
  const nameOf = (pk) => (pk === k ? t("te") : S.friends.get(pk)?.n || t("Qualcuno"));
  const om = memberList(old);
  const nm = memberList(n);
  const added = nm.filter((x) => !om.includes(x));
  const removed = om.filter((x) => !nm.includes(x));
  const notes = [];
  if (added.length) {
    if (joinedLink && added.length === 1 && added[0] === joinedLink) notes.push(t("{0} è entrato con il link", nameOf(joinedLink)));
    else notes.push(t("{0} ha aggiunto {1}", who, added.map(nameOf).join(", ")));
  }
  if (removed.length) notes.push(t("{0} ha rimosso {1}", who, removed.map(nameOf).join(", ")));
  if (n.name !== old.name) notes.push(t("{0} ha cambiato il nome del gruppo in {1}", who, n.name));
  if (newMeta && newMeta.ds !== meta.ds) notes.push(t("{0} ha cambiato la descrizione", who));
  if (newMeta) newMeta.ad.filter((x) => !meta.ad.includes(x)).forEach((x) => notes.push(t("{0} ha reso {1} amministratore", who, nameOf(x))));
  notes.forEach((x) => systemNote(conv, from, false, x));
}

function onGroupLeave(from, p) {
  const gid = String(p.g || "");
  const g = S.groups.get(gid);
  if (!g || !memberList(g).includes(from)) return;
  putGroup({ ...g, members: memberList(g).filter((x) => x !== from) });
  systemNote("g:" + gid, from, false, t("{0} ha lasciato il gruppo", S.friends.get(from)?.n || t("Qualcuno")));
}

// ================================================================== from myself (my phone, my other pages)

async function handleSelf(p, sentAt) {
  if (p.t === "linkpart") return onStatePart(p);
  if (p.t !== "mine") return;
  if (p.dv && p.dv === deviceId()) return;
  if (p.k) {
    if (p.k === "logout" && (p.d === deviceId() || p.d === "*")) {
      const { logout } = await import("./account.js");
      logout(false);
    }
    return;
  }
  // something that came to my phone directly (not through the mailbox), passed on to me
  if (p.fr && isHex64(p.fr) && p.p?.t === "chunk") return onChunk(p.fr, p.p, false);
  const to = p.to;
  const q = p.p;
  if (!q || typeof q !== "object") return;
  const k = myPub();
  const g = q.g || "";
  const convOf = () => (g ? (S.groups.has(g) ? "g:" + g : null) : isHex64(to) ? to : null);
  switch (q.t) {
    case "msg": {
      const conv = convOf();
      const id = String(q.id || "");
      if (!conv || !id || getMsg(id)) return;
      const ex = q.ex && typeof q.ex === "object" ? q.ex : null;
      const ts = Math.min(Number(q.ts) || sentAt, now());
      const exp = Number(q.exp) || 0;
      const n = Number(ex?.n) || 0;
      insertMsg({
        id, conv, sender: k, out: true, ts, kind: q.k || "text", text: String(q.x || ""), ex, status: MsgStatus.SENT,
        progress: n > 0 ? 0 : 1, exp: exp > 0 ? ts + exp * 1000 : 0, edited: false, media: false,
      });
      if (n > 0) tryAssemble(id);
      return;
    }
    case "chunk": return onChunk(k, q, to);
    case "react": {
      const m = getMsg(q.id);
      if (m) setReaction(m.id, k, String(q.e || ""));
      return;
    }
    case "edit": {
      const m = getMsg(q.id);
      if (m && m.sender === k && m.kind !== "deleted") updateMsg(m.id, { text: String(q.x || ""), edited: true });
      return;
    }
    case "del": {
      const m = getMsg(q.id);
      if (m) markDeleted(m.id);
      return;
    }
    case "vote": {
      const m = getMsg(q.id);
      if (m && m.kind === "poll") setVote(m.id, k, (Array.isArray(q.o) ? q.o : []).map((x) => Number(x) || 0));
      return;
    }
    case "pin": {
      const conv = convOf();
      if (conv) setConv(conv, { pin: q.id || null });
      return;
    }
    case "ttl": {
      const conv = convOf();
      if (!conv) return;
      const sec = Math.max(0, Number(q.s) || 0);
      setConv(conv, { ttl: sec });
      systemNote(conv, k, true, ttlSystemText(t("Tu"), sec));
      return;
    }
    case "ack": {
      // I read these on another device
      if (Number(q.s) !== MsgStatus.READ) return;
      const convs = new Set();
      for (const id of Array.isArray(q.ids) ? q.ids : []) {
        const m = getMsg(id);
        if (m && !m.out) {
          raiseStatus(id, MsgStatus.READ);
          convs.add(m.conv);
        }
      }
      convs.forEach((c) => setConv(c, { mention: false }));
      return;
    }
    case "once": {
      const m = getMsg(q.id);
      if (m && !m.out) {
        dropMedia(m.id);
        updateMsg(m.id, { media: false, gone: true, ex: { ...(m.ex || {}), ob: [...(m.ex?.ob || []), k] } });
      }
      return;
    }
    case "freq": {
      if (!isHex64(to)) return;
      const f = S.friends.get(to);
      if (f?.st === FriendStatus.FRIEND) return;
      if (f?.st === FriendStatus.INCOMING) return putFriend({ ...f, st: FriendStatus.FRIEND });
      if (p.tp) putFriend(friendFrom(to, profileFrom(p.tp), FriendStatus.OUTGOING, f));
      return;
    }
    case "facc": {
      if (!isHex64(to)) return;
      const f = S.friends.get(to);
      if (f) putFriend({ ...f, st: FriendStatus.FRIEND });
      else if (p.tp) putFriend(friendFrom(to, profileFrom(p.tp), FriendStatus.FRIEND));
      return;
    }
    case "frem": if (isHex64(to)) delFriend(to); return;
    case "grp": return onMyGroup(q);
    case "gleave": {
      if (S.groups.has(g)) {
        delGroup(g);
        clearConv("g:" + g);
      }
      return;
    }
    case "prof": setKv("profile", profileFrom(q)); return;
    case "status": {
      const u = Number(q.u) || 0;
      setKv("myStatus", u > now() ? { e: String(q.e || ""), x: String(q.x || ""), u } : null);
      return;
    }
    default:
  }
}

/** a group as I changed it on another device */
function onMyGroup(q) {
  const gid = String(q.g || "");
  if (!gid || phoneOnly(gid)) return;
  const existing = S.groups.get(gid);
  const members = [...new Set((Array.isArray(q.m) ? q.m : []).filter(isHex64))];
  if (!members.includes(myPub())) {
    if (existing) {
      delGroup(gid);
      if (q.del) clearConv("g:" + gid);
    }
    return;
  }
  learnPeople(members, q.mp);
  const creator = isHex64(q.cr) && members.includes(q.cr) ? q.cr : existing?.admin || myPub();
  putGroup({
    id: gid, name: String(q.name || t("Gruppo")).slice(0, 60), emoji: String(q.e || "💬").slice(0, 8), members,
    admin: existing?.admin || creator, createdAt: existing?.createdAt || now(),
  });
  if (q.meta && typeof q.meta === "object") {
    const m = normMeta(gid, q.meta);
    if (m.u >= metaOf(gid).u) putMeta(m);
  }
  if (!existing) systemNote("g:" + gid, myPub(), true, t("Hai creato il gruppo"));
}

// ------------------------------------------------------------------ the phone's data, in pieces

const stateParts = new Map();
let stateWaiter = null;

/** the link screen waits for the phone: resolves with the account's data */
export function expectState(cb) {
  stateWaiter = cb;
}

export async function collectStatePart(p, onProgress) {
  const id = String(p.id || "");
  const i = Number(p.i);
  const n = Number(p.n);
  if (!id || !(n > 0) || n > 2000 || i < 0 || i >= n || typeof p.d !== "string") return null;
  let c = stateParts.get(id);
  if (!c) stateParts.set(id, (c = { n, parts: new Map() }));
  c.parts.set(i, p.d);
  onProgress?.(c.parts.size, n);
  if (c.parts.size < n) return null;
  stateParts.delete(id);
  const chunks = [];
  for (let k = 0; k < n; k++) chunks.push(b64decode(c.parts.get(k)));
  const blob = new Blob(chunks);
  const text = await new Response(blob.stream().pipeThrough(new DecompressionStream("gzip"))).text();
  return JSON.parse(text);
}

async function onStatePart(p) {
  const st = await collectStatePart(p, stateWaiter?.progress);
  if (!st) return;
  applyState(st, false);
  stateWaiter?.done?.();
}

/** friends, groups, recent messages and settings sent by the phone */
export function applyState(st, fresh) {
  const k = myPub();
  for (const f of Array.isArray(st.f) ? st.f : []) {
    if (!isHex64(f.pk) || f.pk === k) continue;
    const old = S.friends.get(f.pk);
    if (old && !fresh && old.st === FriendStatus.FRIEND) continue;
    putFriend({ ...(old || {}), pk: f.pk, u: f.u || "", n: f.n || f.u || "", e: f.e || "🙂", b: f.b || "", st: Number(f.st) || 0, c: Number(f.c) || now(), v: !!f.v, ls: Number(f.ls) || 0 });
  }
  for (const g of Array.isArray(st.g) ? st.g : []) {
    if (!g.id) continue;
    const members = (Array.isArray(g.m) ? g.m : String(g.m || "").split(",")).filter(isHex64);
    if (!members.includes(k)) continue;
    putGroup({ id: g.id, name: g.n || t("Gruppo"), emoji: g.e || "💬", members, admin: g.a || "", createdAt: Number(g.c) || now() });
    if (g.meta) putMeta(normMeta(g.id, g.meta));
  }
  for (const m of Array.isArray(st.m) ? st.m : []) {
    if (!m.id || !m.cv || getMsg(m.id)) continue;
    const ex = m.ex && typeof m.ex === "object" ? m.ex : null;
    const hasMedia = ["photo", "voice", "video", "file", "sticker"].includes(m.k);
    insertMsg({
      id: m.id, conv: m.cv, sender: m.s, out: !!m.o, ts: Number(m.ts) || now(), kind: m.k || "text", text: m.x || "", ex,
      status: Number(m.st) || 0, progress: 1, exp: Number(m.exp) || 0, edited: !!m.ed, media: false, gone: hasMedia,
    });
  }
  for (const r of Array.isArray(st.r) ? st.r : []) if (r.id && r.s && getMsg(r.id)) setReaction(r.id, r.s, r.e || "");
  for (const v of Array.isArray(st.v) ? st.v : []) if (v.id && v.s && getMsg(v.id)) setVote(v.id, v.s, String(v.o || "").split(",").filter(Boolean).map(Number));
  for (const c of Array.isArray(st.cs) ? st.cs : []) if (c.c) setConv(c.c, { ttl: Number(c.ttl) || 0, muted: !!c.mu });
  if (st.pins && typeof st.pins === "object") for (const [c, id] of Object.entries(st.pins)) setConv(c, { pin: id || null });
  if (st.ms && Number(st.ms.u) > now()) setKv("myStatus", { e: st.ms.e || "", x: st.ms.x || "", u: Number(st.ms.u) });
  if (st.p && fresh) setKv("profile", profileFrom(st.p));
  changed();
}

// ================================================================== profile and directory

export function profilePayload(type) {
  const p = S.profile || { u: "", n: "", e: "🙂", b: "" };
  const j = { u: p.u, n: p.n, e: p.e, b: p.b, t: type };
  if (type !== "freq") j.bd = S.kv.birthday || "";
  j.cv = S.kv.cover || "";
  j.bg = S.kv.badges || [];
  j.bf = S.kv.featured || "";
  return j;
}

export function publishProfile() {
  const k = S.me;
  const p = S.profile;
  if (!k || !p) return;
  const content = { u: p.u, n: p.n, e: p.e, b: p.b, v: appVersion() };
  if (S.kv.joined > 0) content.j = S.kv.joined;
  relays.publish(signed(k.sk, KIND_PROFILE, [["d", "monolith-profile"], ["u", p.u], ["t", "monolith"]], JSON.stringify(content)));
}

export function unpublishProfile() {
  const k = S.me;
  if (!k) return;
  relays.publish(signed(k.sk, KIND_PROFILE, [["d", "monolith-profile"]], "{}"));
}

export function updateProfile(p) {
  setKv("profile", p);
  publishProfile();
  const payload = profilePayload("prof");
  for (const f of S.friends.values()) if (f.st === FriendStatus.FRIEND) sendStored(f.pk, { ...payload });
}

/** people in the directory: by username (mario or mario#3bf0), npub or public key */
export async function searchUsers(query) {
  const q = query.trim();
  const filter = { kinds: [KIND_PROFILE], "#d": ["monolith-profile"], limit: 30 };
  if (q.startsWith("npub1")) {
    try {
      const d = nip19.decode(q);
      if (d.type !== "npub") return [];
      filter.authors = [d.data];
    } catch {
      return [];
    }
  } else if (/^[0-9a-fA-F]{64}$/.test(q)) filter.authors = [q.toLowerCase()];
  else {
    const u = normalizeUsername(q).split("#")[0];
    if (u.length < 3) return [];
    filter["#u"] = [u];
  }
  const tagFilter = q.length === 64 ? "" : normalizeUsername(q).split("#")[1] || "";
  const events = await relays.query([filter]);
  const latest = new Map();
  for (const ev of events) {
    if (ev.kind !== KIND_PROFILE) continue;
    const cur = latest.get(ev.pubkey);
    if (cur && cur.created_at >= ev.created_at) continue;
    if (!verifyEvent(ev)) continue;
    latest.set(ev.pubkey, ev);
  }
  const out = [];
  for (const [pk, ev] of latest) {
    let o;
    try {
      o = JSON.parse(ev.content);
    } catch {
      continue;
    }
    if (!o || !o.u) continue;
    if (pk === myPub()) continue;
    if (tagFilter && !pk.startsWith(tagFilter)) continue;
    const off = S.kv.official;
    if (off && (!o.v || compareVersions(o.v, off) < 0)) continue;
    out.push({ pk, profile: profileFrom(o), createdAt: ev.created_at, v: o.v || "" });
  }
  return out.sort((a, b) => a.createdAt - b.createdAt);
}

/** is this username free? (someone else in the directory already has it) */
export async function usernameTaken(u) {
  const events = await relays.query([{ kinds: [KIND_PROFILE], "#d": ["monolith-profile"], "#u": [u], limit: 10 }], 5000);
  return events.some((ev) => {
    if (ev.pubkey === myPub()) return false;
    try {
      return JSON.parse(ev.content).u === u && verifyEvent(ev);
    } catch {
      return false;
    }
  });
}

// ================================================================== friends (outgoing)

export function sendFriendRequest(u) {
  const existing = S.friends.get(u.pk);
  if (existing?.st === FriendStatus.FRIEND) return;
  if (existing?.st === FriendStatus.INCOMING) return acceptFriend(u.pk);
  putFriend(friendFrom(u.pk, u.profile, FriendStatus.OUTGOING, existing));
  const payload = profilePayload("freq");
  publishWrapped(u.pk, payload, false, TTL_MESSAGE);
  mirror(u.pk, payload, TTL_MESSAGE, { tp: u.profile });
}

export function acceptFriend(pk) {
  const f = S.friends.get(pk);
  if (!f) return;
  putFriend({ ...f, st: FriendStatus.FRIEND });
  const payload = profilePayload("facc");
  publishWrapped(pk, payload, false, TTL_MESSAGE);
  mirror(pk, payload, TTL_MESSAGE, { tp: { u: f.u, n: f.n, e: f.e, b: f.b } });
}

export function declineFriend(pk) {
  delFriend(pk);
}

export function removeFriend(pk) {
  delFriend(pk);
  sendStored(pk, { t: "frem" });
}

export function setVerified(pk, v) {
  const f = S.friends.get(pk);
  if (f) putFriend({ ...f, v });
}

// ================================================================== sending

function recipients(conv) {
  const k = myPub();
  if (conv === "self") return [[], null];
  if (conv.startsWith("g:")) {
    const gid = conv.slice(2);
    const g = S.groups.get(gid);
    return [g ? memberList(g).filter((x) => x !== k) : [], gid];
  }
  return [[conv], null];
}

function deliver(m) {
  const [targets, gid] = recipients(m.conv);
  const payload = { t: "msg", id: m.id, k: m.kind, x: m.text, ts: m.ts };
  if (m.ex) payload.ex = m.ex;
  if (gid) payload.g = gid;
  if (m.exp > 0) payload.exp = Math.max(1, Math.round((m.exp - m.ts) / 1000));
  if (!targets.length) {
    // a group where I'm alone, or my notes: it still goes to my other devices
    if (m.conv !== "self") mirror(m.conv.startsWith("g:") ? "" : m.conv, payload, TTL_MESSAGE);
    raiseStatus(m.id, MsgStatus.SENT);
    return;
  }
  for (const to of targets) sendStored(to, payload, TTL_MESSAGE, m.id);
}

function newOutgoing(conv, kind, text = "", ex = null, reply = null, progress = 1) {
  const k = S.me;
  if (!k) return null;
  let e = ex;
  if (reply) e = { ...(e || {}), re: { id: reply.id, s: reply.sender, x: String(reply.preview || "").slice(0, 140) } };
  const ts = now();
  const ttl = convSetting(conv).ttl || 0;
  const m = {
    id: newId(), conv, sender: k.pk, out: true, ts, kind, text, ex: e, progress, media: false,
    exp: ttl > 0 ? ts + ttl * 1000 : 0, status: conv === "self" ? MsgStatus.READ : MsgStatus.PENDING, edited: false,
  };
  insertMsg(m);
  setConv(conv, { draft: "" });
  return m;
}

export function replyRef(m) {
  return { id: m.id, sender: m.sender, preview: previewText(m) };
}

function mentionsIn(conv, tx) {
  if (!tx.includes("@")) return null;
  const k = myPub();
  const g = S.groups.get(conv.slice(2));
  if (!g) return null;
  const low = tx.toLowerCase();
  const all = /@(tutti|all|everyone|tous|alle|все|wszyscy|všichni)(?![\p{L}\p{N}_])/u.test(low);
  const esc = (s) => s.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
  const pks = memberList(g).filter((pk) => {
    if (pk === k) return false;
    const name = S.friends.get(pk)?.n;
    if (!name) return false;
    const first = name.split(" ")[0];
    return low.includes("@" + name.toLowerCase()) || new RegExp("@" + esc(first.toLowerCase()) + "(?![\\p{L}\\p{N}_])", "u").test(low);
  });
  if (!all && !pks.length) return null;
  return { mn: pks, all };
}

export function sendText(conv, text, reply, thread) {
  const tx = text.trim();
  if (!tx) return;
  let ex = conv.startsWith("g:") ? mentionsIn(conv, tx) : null;
  if (thread) ex = { ...(ex || {}), th: thread };
  const m = newOutgoing(conv, "text", tx, ex, reply);
  if (m) deliver(m);
}

export function sendNudge(conv) {
  const m = newOutgoing(conv, "nudge");
  if (m) deliver(m);
}

export function sendPoll(conv, question, options, multi) {
  const ex = { q: question.trim(), o: options.map((o) => o.trim()).filter(Boolean), m: !!multi };
  const m = newOutgoing(conv, "poll", question.trim(), ex);
  if (m) deliver(m);
}

export function sendLocationPin(conv, lat, lon) {
  const m = newOutgoing(conv, "loc", "", { lat, lon });
  if (m) deliver(m);
}

/** photos, voice, files, videos: the message first, then the pieces */
async function sendMedia(conv, kind, blob, ex, caption, reply) {
  const bytes = new Uint8Array(await blob.arrayBuffer());
  const n = Math.max(1, Math.ceil(bytes.length / CHUNK_BYTES));
  const m = newOutgoing(conv, kind, (caption || "").trim(), { ...ex, n }, reply, 0);
  if (!m) return null;
  await saveMedia(m.id, blob);
  updateMsg(m.id, { media: true });
  deliver(m);
  sendChunks(m.id, bytes);
  return m.id;
}

async function sendChunks(id, bytes) {
  const m = getMsg(id);
  if (!m) return;
  const n = Math.max(1, Math.ceil(bytes.length / CHUNK_BYTES));
  const [targets, gid] = recipients(m.conv);
  for (let i = 0; i < n; i++) {
    const part = bytes.subarray(i * CHUNK_BYTES, Math.min(bytes.length, (i + 1) * CHUNK_BYTES));
    const payload = { t: "chunk", id, i, n, d: b64encode(part) };
    if (gid) payload.g = gid;
    if (!targets.length && m.conv !== "self") mirror(m.conv.startsWith("g:") ? "" : m.conv, payload, TTL_CHUNK);
    for (const to of targets) {
      sendStored(to, { ...payload }, TTL_CHUNK);
      await sleep(150);
    }
    if (!getMsg(id)) return;
    updateMsg(id, { progress: (i + 1) / n });
  }
}

export async function sendPhoto(conv, file, caption, reply, once) {
  const { compressImage } = await import("./media.js");
  const c = await compressImage(file);
  const ex = { w: c.w, h: c.h };
  if (once) ex.once = true;
  return sendMedia(conv, "photo", c.blob, ex, caption, reply);
}

export function sendVoice(conv, blob, dur, reply) {
  return sendMedia(conv, "voice", blob, { dur }, "", reply);
}

export async function sendFile(conv, file) {
  const { MAX_FILE, guessMime } = await import("./media.js");
  if (!file.size || file.size > MAX_FILE) return false;
  const mime = (file.type || guessMime(file.name)).slice(0, 80);
  await sendMedia(conv, "file", file, { name: (file.name || "file").slice(0, 120), size: file.size, mime }, "", null);
  return true;
}

export async function sendVideo(conv, file, caption) {
  const { MAX_FILE, videoInfo } = await import("./media.js");
  if (!file.size || file.size > MAX_FILE) return false;
  const info = await videoInfo(file);
  const ex = { size: file.size, dur: info.dur, w: info.w, h: info.h };
  if (info.tb) ex.tb = info.tb;
  await sendMedia(conv, "video", file, ex, caption, null);
  return true;
}

export async function forward(m, conv) {
  const ex = m.ex || {};
  if (m.kind === "text" || m.kind === "scratch") {
    const n = newOutgoing(conv, "text", m.text, { fw: true });
    if (n) deliver(n);
    return;
  }
  if (["photo", "voice", "sticker", "file", "video"].includes(m.kind)) {
    const blob = await mediaBlob(m.id);
    if (!blob) return;
    const keep = { fw: true };
    ["name", "size", "mime", "w", "h", "dur", "tb"].forEach((k) => ex[k] != null && (keep[k] = ex[k]));
    await sendMedia(conv, m.kind, blob, keep, m.kind === "voice" || m.kind === "sticker" ? "" : m.text, null);
    return;
  }
  if (m.kind === "poll" || m.kind === "loc") {
    const n = newOutgoing(conv, m.kind, m.text, { ...ex, fw: true });
    if (n) deliver(n);
  }
}

function resendPending() {
  for (const m of S.messages.values()) {
    if (!m.out || m.status !== MsgStatus.PENDING || m.ts > now() - 20_000 || m.conv === "self") continue;
    deliver(m);
    if (m.media && ["photo", "voice"].includes(m.kind)) mediaBlob(m.id).then(async (b) => b && sendChunks(m.id, new Uint8Array(await b.arrayBuffer())));
  }
}

function toConv(conv, payload, ttl = TTL_MESSAGE) {
  const [targets, gid] = recipients(conv);
  if (gid) payload.g = gid;
  if (!targets.length && conv !== "self") mirror(conv.startsWith("g:") ? "" : conv, payload, ttl);
  for (const to of targets) sendStored(to, { ...payload }, ttl);
}

export function react(m, emoji) {
  const k = myPub();
  const cur = S.reactions.get(m.id)?.[k] || "";
  const e = cur === emoji ? "" : emoji;
  setReaction(m.id, k, e);
  toConv(m.conv, { t: "react", id: m.id, e });
}

export function editMessage(m, text) {
  const tx = text.trim();
  if (!m.out || !tx) return;
  updateMsg(m.id, { text: tx, edited: true });
  toConv(m.conv, { t: "edit", id: m.id, x: tx });
}

export function deleteForEveryone(m) {
  if (!m.out && !canModerate(m.conv, myPub())) return;
  markDeleted(m.id);
  toConv(m.conv, { t: "del", id: m.id });
}

export function deleteForMe(m) {
  deleteMsg(m.id);
}

export function vote(m, options) {
  setVote(m.id, myPub(), options);
  toConv(m.conv, { t: "vote", id: m.id, o: options });
}

export function pin(conv, msgId) {
  setConv(conv, { pin: msgId || null });
  toConv(conv, { t: "pin", id: msgId || "" });
}

export function setDisappearing(conv, sec) {
  setConv(conv, { ttl: sec });
  systemNote(conv, myPub(), true, ttlSystemText(t("Tu"), sec));
  toConv(conv, { t: "ttl", s: sec });
}

export function setMuted(conv, muted) {
  setConv(conv, { muted });
}

export function openedOnce(m) {
  dropMedia(m.id);
  const by = Array.isArray(m.ex?.ob) ? m.ex.ob : [];
  updateMsg(m.id, { media: false, gone: true, ex: { ...(m.ex || {}), ob: [...by, myPub()] } });
  toConv(m.conv, { t: "once", id: m.id });
}

export function setStatus(emoji, text) {
  const st = !emoji && !text ? null : { e: emoji || "💬", x: (text || "").trim().slice(0, 80), u: now() + 86_400_000 };
  setKv("myStatus", st);
  const payload = { t: "status", e: st?.e || "", x: st?.x || "", u: st?.u || 0 };
  for (const f of S.friends.values()) if (f.st === FriendStatus.FRIEND) sendStored(f.pk, { ...payload }, 86400);
}

function sweepExpired() {
  const n = now();
  for (const m of [...S.messages.values()]) if (m.exp > 0 && m.exp < n) deleteMsg(m.id);
}

export function markRead(conv) {
  const unread = [];
  for (const m of S.messages.values()) if (m.conv === conv && !m.out && m.status < MsgStatus.READ && m.kind !== "system") unread.push(m);
  if (convSetting(conv).mention) setConv(conv, { mention: false });
  if (!unread.length) return;
  for (const m of unread) updateMsg(m.id, { status: MsgStatus.READ });
  const by = new Map();
  for (const m of unread) {
    if (!by.has(m.sender)) by.set(m.sender, []);
    by.get(m.sender).push(m.id);
  }
  for (const [sender, ids] of by) sendStored(sender, { t: "ack", ids, s: MsgStatus.READ }, 7 * 86400);
}

export function typing(conv) {
  const last = lastTypingSent.get(conv) || 0;
  if (now() - last < 3000) return;
  lastTypingSent.set(conv, now());
  const [targets, gid] = recipients(conv);
  const payload = { t: "typing" };
  if (gid) payload.g = gid;
  for (const to of targets) sendLive(to, { ...payload });
}

// ================================================================== groups (outgoing)

export function createGroup(name, emoji, members, desc = "") {
  const k = S.me;
  if (!k) return null;
  const gid = newId();
  const all = [...new Set([...members, k.pk])];
  const g = { id: gid, name: name.trim() || t("Gruppo"), emoji: emoji || "💬", members: all, admin: k.pk, createdAt: now() };
  putGroup(g);
  if (desc.trim()) putMeta({ ...metaOf(gid), ds: desc.trim().slice(0, 500), u: now() });
  systemNote("g:" + gid, k.pk, true, t("Hai creato il gruppo"));
  broadcastGroup(g);
  return gid;
}

export function broadcastGroup(g, extra = [], joinedLink = null, deleted = false) {
  const k = S.me;
  if (!k) return;
  const mp = { [k.pk]: { ...(S.profile || {}) } };
  for (const pk of memberList(g)) {
    const f = S.friends.get(pk);
    if (f) mp[pk] = { u: f.u, n: f.n, e: f.e, b: f.b };
  }
  const meta = metaOf(g.id);
  const payload = { t: "grp", g: g.id, name: g.name, e: g.emoji, m: memberList(g), mp, cr: g.admin, meta };
  if (joinedLink) payload.jl = joinedLink;
  if (deleted) payload.del = true;
  const to = [...new Set([...memberList(g), ...extra])].filter((x) => x !== k.pk);
  if (!to.length) mirror("", payload, TTL_MESSAGE);
  for (const pk of to) sendStored(pk, JSON.parse(JSON.stringify(payload)));
}

export function leaveGroup(gid) {
  const k = myPub();
  const g = S.groups.get(gid);
  if (!g) return;
  const others = memberList(g).filter((x) => x !== k);
  if (!others.length) mirror("", { t: "gleave", g: gid }, TTL_MESSAGE);
  for (const pk of others) sendStored(pk, { t: "gleave", g: gid });
  delGroup(gid);
  clearConv("g:" + gid);
}

function mine(conv, text) {
  systemNote(conv, myPub(), true, text);
}

export function addToGroup(gid, pks) {
  const k = myPub();
  const g = S.groups.get(gid);
  if (!g) return;
  if (!isAdmin(g, k) && !metaOf(gid).aa) return;
  const add = [...new Set(pks.filter((x) => isHex64(x) && !memberList(g).includes(x)))];
  if (!add.length) return;
  const n = { ...g, members: [...memberList(g), ...add] };
  putGroup(n);
  mine("g:" + gid, t("Hai aggiunto {0}", add.map((x) => S.friends.get(x)?.n || t("Qualcuno")).join(", ")));
  broadcastGroup(n);
}

export function removeFromGroup(gid, pk) {
  const k = myPub();
  const g = S.groups.get(gid);
  if (!g || !isAdmin(g, k) || pk === g.admin || pk === k) return;
  const meta = metaOf(gid);
  const n = { ...g, members: memberList(g).filter((x) => x !== pk) };
  putGroup(n);
  const tt = { ...meta.tt };
  delete tt[pk];
  putMeta({ ...meta, ad: meta.ad.filter((x) => x !== pk), tt, u: now() });
  mine("g:" + gid, t("Hai rimosso {0}", S.friends.get(pk)?.n || t("Qualcuno")));
  broadcastGroup(n, [pk]);
}

export function editGroup(gid, name, emoji, desc) {
  const k = myPub();
  const g = S.groups.get(gid);
  if (!g) return;
  const meta = metaOf(gid);
  if (!isAdmin(g, k) && !meta.ea) return;
  const n = { ...g, name: (name.trim() || g.name).slice(0, 60), emoji: emoji || g.emoji };
  putGroup(n);
  putMeta({ ...meta, ds: desc.trim().slice(0, 500), u: now() });
  if (n.name !== g.name) mine("g:" + gid, t("Hai cambiato il nome del gruppo in {0}", n.name));
  broadcastGroup(n);
}

export function setGroupMeta(gid, change) {
  const k = myPub();
  const g = S.groups.get(gid);
  if (!g || !isAdmin(g, k)) return;
  const old = metaOf(gid);
  const n = { ...change(old), id: gid, u: now() };
  n.ad = [...new Set(n.ad.filter((x) => x !== g.admin && memberList(g).includes(x)))];
  putMeta(n);
  n.ad.filter((x) => !old.ad.includes(x)).forEach((x) => mine("g:" + gid, t("Hai reso {0} amministratore", S.friends.get(x)?.n || t("Qualcuno"))));
  broadcastGroup(g);
}

export function deleteGroup(gid) {
  const k = myPub();
  const g = S.groups.get(gid);
  if (!g || g.admin !== k) return;
  const everyone = memberList(g);
  broadcastGroup({ ...g, members: [] }, everyone, null, true);
  delGroup(gid);
  clearConv("g:" + gid);
}

export { hexToBytes };
