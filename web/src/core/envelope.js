// The private envelope, the same as the phone's Envelope.kt:
//  - the payload goes in an inner event (kind 14059) signed by the real sender,
//  - the inner event is encrypted to the recipient with a throw-away key (NIP-44 v2),
//  - the outer event (1059 stored, 21059 live) is signed by the throw-away key.
import { finalizeEvent, generateSecretKey, verifyEvent, nip44 } from "nostr-tools";
import { hexToBytes, isHex64, nowSec } from "./util.js";

export const KIND_WRAP = 1059;
export const KIND_EPHEMERAL = 21059;
export const KIND_INNER = 14059;
export const KIND_PROFILE = 30078;

const ckCache = new Map();
function conversationKey(sk, pubHex, cacheKey) {
  if (cacheKey) {
    const c = ckCache.get(cacheKey);
    if (c) return c;
  }
  const k = nip44.v2.utils.getConversationKey(sk, pubHex);
  if (cacheKey) {
    if (ckCache.size > 500) ckCache.clear();
    ckCache.set(cacheKey, k);
  }
  return k;
}

export function wrap(sk, to, payload, ephemeral, ttlSec) {
  if (!isHex64(to)) throw new Error("bad recipient");
  const now = nowSec();
  const inner = finalizeEvent({ kind: KIND_INNER, created_at: now, tags: [["p", to]], content: JSON.stringify(payload) }, sk);
  const throwaway = generateSecretKey();
  const ck = conversationKey(throwaway, to);
  const content = nip44.v2.encrypt(JSON.stringify(inner), ck);
  const tags = [["p", to]];
  if (ttlSec != null) tags.push(["expiration", String(now + ttlSec)]);
  return finalizeEvent({ kind: ephemeral ? KIND_EPHEMERAL : KIND_WRAP, created_at: now, tags, content }, throwaway);
}

/** {from, id, createdAt, payload} or null */
export function unwrap(sk, myPub, ev) {
  try {
    const ck = conversationKey(sk, ev.pubkey);
    const json = nip44.v2.decrypt(ev.content, ck);
    const inner = JSON.parse(json);
    if (inner.kind !== KIND_INNER || !verifyEvent(inner)) return null;
    const p = (inner.tags || []).find((t) => t[0] === "p");
    if (!p || p[1] !== myPub) return null;
    return { from: inner.pubkey, id: inner.id, createdAt: inner.created_at, payload: JSON.parse(inner.content) };
  } catch {
    return null;
  }
}

export function signed(sk, kind, tags, content) {
  return finalizeEvent({ kind, created_at: nowSec(), tags, content }, sk);
}

export { verifyEvent, hexToBytes };
