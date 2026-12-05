// What the page knows, in memory, saved to IndexedDB as it changes. The screens read it through
// useStore(); every change bumps a counter and redraws (at most once a frame).
import { useSyncExternalStore } from "react";
import * as db from "./db.js";

export const FriendStatus = { INCOMING: 0, OUTGOING: 1, FRIEND: 2, KNOWN: 3 };
export const MsgStatus = { FAILED: -1, PENDING: 0, SENT: 1, DELIVERED: 2, READ: 3 };

export const S = {
  loaded: false,
  me: null, // {sk: Uint8Array, pk}
  profile: null, // {u,n,e,b}
  kv: {}, // small settings and state
  friends: new Map(),
  groups: new Map(),
  meta: new Map(),
  messages: new Map(),
  reactions: new Map(), // msgId -> {pk: emoji}
  votes: new Map(), // msgId -> {pk: [options]}
  conv: new Map(), // conv -> {ttl, muted, pin, draft, unreadMark}
  processed: new Map(), // inner id -> ms
  seen: new Map(), // outer wrap id -> ms
  chunks: new Map(), // msgId -> {n, parts: {i: b64}, at}
  mediaUrls: new Map(), // msgId -> object URL (not saved)
  online: new Map(), // pk -> ms
  typing: new Map(), // conv -> {pk, until}
  statuses: new Map(), // pk -> {e, x, u}
  relayCount: 0,
  active: null, // the conversation on screen
};

// ------------------------------------------------------------------ change notification

let version = 0;
const listeners = new Set();
let raf = 0;
const convCache = new Map(); // conv -> sorted messages (cleared when that conversation changes)
let listCache = null;

export function changed(conv) {
  if (conv === undefined) convCache.clear();
  else if (conv) convCache.delete(conv);
  listCache = null;
  if (raf) return;
  raf = requestAnimationFrame(() => {
    raf = 0;
    version++;
    listeners.forEach((f) => f());
  });
}

function subscribe(f) {
  listeners.add(f);
  return () => listeners.delete(f);
}

/** redraws the component whenever something changes */
export function useStore() {
  return useSyncExternalStore(subscribe, () => version);
}

// ------------------------------------------------------------------ loading

export async function load() {
  const [kv, friends, groups, meta, messages, reactions, votes, conv, processed, seen, chunks] = await Promise.all(
    ["kv", "friends", "groups", "meta", "messages", "reactions", "votes", "conv", "processed", "seen", "chunks"].map((s) => db.entries(s)),
  );
  S.kv = Object.fromEntries(kv);
  S.friends = new Map(friends);
  S.groups = new Map(groups);
  S.meta = new Map(meta);
  S.messages = new Map(messages);
  S.reactions = new Map(reactions);
  S.votes = new Map(votes);
  S.conv = new Map(conv);
  S.processed = new Map(processed);
  S.seen = new Map(seen);
  S.chunks = new Map(chunks);
  S.profile = S.kv.profile || null;
  S.loaded = true;
  changed();
}

export function setKv(key, value) {
  S.kv[key] = value;
  db.put("kv", key, value);
  if (key === "profile") S.profile = value;
  changed();
}

// ------------------------------------------------------------------ friends and groups

export function putFriend(f) {
  S.friends.set(f.pk, f);
  db.put("friends", f.pk, f);
  changed(f.pk);
}

export function delFriend(pk) {
  S.friends.delete(pk);
  db.del("friends", pk);
  changed(pk);
}

export function putGroup(g) {
  S.groups.set(g.id, g);
  db.put("groups", g.id, g);
  changed("g:" + g.id);
}

export function delGroup(id) {
  S.groups.delete(id);
  db.del("groups", id);
  S.meta.delete(id);
  db.del("meta", id);
  changed("g:" + id);
}

export function metaOf(id) {
  return S.meta.get(id) || { id, ds: "", ad: [], ea: false, aa: false, sa: false, ap: false, lk: "", cl: "", cv: "", rx: [], tt: {}, u: 0 };
}

export function putMeta(m) {
  S.meta.set(m.id, m);
  db.put("meta", m.id, m);
  changed("g:" + m.id);
}

export const memberList = (g) => (g?.members || []).filter(Boolean);
export const isAdmin = (g, pk) => !!g && !!pk && (g.admin === pk || (metaOf(g.id).ad.includes(pk) && memberList(g).includes(pk)));

// ------------------------------------------------------------------ messages

export function getMsg(id) {
  return S.messages.get(id);
}

/** false if a message with that id is already there */
export function insertMsg(m) {
  if (S.messages.has(m.id)) return false;
  S.messages.set(m.id, m);
  db.put("messages", m.id, m);
  changed(m.conv);
  return true;
}

export function updateMsg(id, change) {
  const m = S.messages.get(id);
  if (!m) return null;
  const n = { ...m, ...(typeof change === "function" ? change(m) : change) };
  S.messages.set(id, n);
  db.put("messages", id, n);
  changed(n.conv);
  return n;
}

export function deleteMsg(id) {
  const m = S.messages.get(id);
  if (!m) return;
  S.messages.delete(id);
  db.del("messages", id);
  dropMedia(id);
  changed(m.conv);
}

export function clearConv(conv) {
  for (const m of [...S.messages.values()]) if (m.conv === conv) deleteMsg(m.id);
  S.conv.delete(conv);
  db.del("conv", conv);
  changed(conv);
}

/** a conversation's messages, oldest first */
export function convMessages(conv) {
  let l = convCache.get(conv);
  if (l) return l;
  l = [];
  for (const m of S.messages.values()) if (m.conv === conv) l.push(m);
  l.sort((a, b) => a.ts - b.ts || (a.id < b.id ? -1 : 1));
  convCache.set(conv, l);
  return l;
}

/** every conversation with its last message and unread count, newest first */
export function conversations() {
  if (listCache) return listCache;
  const by = new Map();
  for (const m of S.messages.values()) {
    let c = by.get(m.conv);
    if (!c) by.set(m.conv, (c = { conv: m.conv, last: null, unread: 0, lastReal: 0 }));
    if (!c.last || m.ts > c.last.ts) c.last = m;
    if (!m.out && m.status < MsgStatus.READ && m.kind !== "system") c.unread++;
    if (m.kind !== "system" && m.ts > c.lastReal) c.lastReal = m.ts;
  }
  // groups and friends without messages still have a place
  for (const g of S.groups.values()) if (!by.has("g:" + g.id)) by.set("g:" + g.id, { conv: "g:" + g.id, last: null, unread: 0, lastReal: g.createdAt || 0 });
  listCache = [...by.values()]
    .filter((c) => (c.conv.startsWith("g:") ? S.groups.has(c.conv.slice(2)) : S.friends.get(c.conv)?.st === FriendStatus.FRIEND || c.conv === "self"))
    .sort((a, b) => (b.last?.ts || b.lastReal) - (a.last?.ts || a.lastReal));
  return listCache;
}

// ------------------------------------------------------------------ reactions, votes, conversation settings

export function setReaction(msgId, pk, emoji) {
  const r = { ...(S.reactions.get(msgId) || {}) };
  if (emoji) r[pk] = emoji;
  else delete r[pk];
  S.reactions.set(msgId, r);
  db.put("reactions", msgId, r);
  changed(S.messages.get(msgId)?.conv);
}

export function setVote(msgId, pk, options) {
  const v = { ...(S.votes.get(msgId) || {}) };
  v[pk] = options;
  S.votes.set(msgId, v);
  db.put("votes", msgId, v);
  changed(S.messages.get(msgId)?.conv);
}

export function convSetting(conv) {
  return S.conv.get(conv) || {};
}

export function setConv(conv, change) {
  const n = { ...convSetting(conv), ...change };
  S.conv.set(conv, n);
  db.put("conv", conv, n);
  changed(conv);
}

// ------------------------------------------------------------------ dedupe

export function markProcessed(id) {
  if (S.processed.has(id)) return false;
  S.processed.set(id, Date.now());
  db.put("processed", id, Date.now());
  return true;
}

export function markSeen(id) {
  S.seen.set(id, Date.now());
  db.put("seen", id, Date.now());
}

export function prune() {
  const old = Date.now() - 45 * 86400000;
  for (const [k, v] of S.processed) if (v < old) {
    S.processed.delete(k);
    db.del("processed", k);
  }
  for (const [k, v] of S.seen) if (v < old) {
    S.seen.delete(k);
    db.del("seen", k);
  }
  const oldChunks = Date.now() - 15 * 86400000;
  for (const [k, v] of S.chunks) if ((v.at || 0) < oldChunks) {
    S.chunks.delete(k);
    db.del("chunks", k);
  }
}

// ------------------------------------------------------------------ media

export async function saveMedia(id, blob) {
  db.put("media", id, blob);
  const old = S.mediaUrls.get(id);
  if (old) URL.revokeObjectURL(old);
  S.mediaUrls.set(id, URL.createObjectURL(blob));
}

const loading = new Map();
/** an object URL for a message's media, or null while it loads / when there is none */
export function mediaUrl(id) {
  const u = S.mediaUrls.get(id);
  if (u) return u;
  if (!loading.has(id)) {
    loading.set(
      id,
      db.get("media", id).then((b) => {
        loading.delete(id);
        if (b) {
          S.mediaUrls.set(id, URL.createObjectURL(b));
          changed(S.messages.get(id)?.conv);
        }
      }),
    );
  }
  return null;
}

export async function mediaBlob(id) {
  return db.get("media", id);
}

export function dropMedia(id) {
  db.del("media", id);
  const u = S.mediaUrls.get(id);
  if (u) URL.revokeObjectURL(u);
  S.mediaUrls.delete(id);
}

export function putChunks(id, c) {
  if (c) {
    S.chunks.set(id, c);
    db.put("chunks", id, c);
  } else {
    S.chunks.delete(id);
    db.del("chunks", id);
  }
}

// ------------------------------------------------------------------ the end

export async function wipeAll() {
  await db.wipe();
  for (const u of S.mediaUrls.values()) URL.revokeObjectURL(u);
}

export { db };
