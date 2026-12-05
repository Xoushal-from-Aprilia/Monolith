// The account on this page: a new one, one opened with the recovery code, or the phone's
// (linked with a QR code). The secret key is kept encrypted with a key the browser cannot export.
import { generateSecretKey, getPublicKey } from "nostr-tools";
import { S, setKv, changed, wipeAll, load } from "./store.js";
import * as db from "./db.js";
import { bytesToHex, hexToBytes, newId, nowSec, deviceName, profileFrom } from "./util.js";
import { encodeRecovery } from "./recovery.js";
import * as M from "./messenger.js";
import { wrap, unwrap, KIND_WRAP, KIND_EPHEMERAL, KIND_PROFILE, verifyEvent } from "./envelope.js";
import { RelayPool, relayList } from "./relays.js";

async function vaultKey() {
  let k = await db.get("kv", "vault");
  if (k) return k;
  k = await crypto.subtle.generateKey({ name: "AES-GCM", length: 256 }, false, ["encrypt", "decrypt"]);
  db.put("kv", "vault", k);
  await db.flushNow();
  return k;
}

async function seal(sk) {
  try {
    const key = await vaultKey();
    const iv = crypto.getRandomValues(new Uint8Array(12));
    const ct = new Uint8Array(await crypto.subtle.encrypt({ name: "AES-GCM", iv }, key, sk));
    return { iv: bytesToHex(iv), ct: bytesToHex(ct) };
  } catch {
    // browsers that cannot keep a key in the database: the key as it is
    return { raw: bytesToHex(sk) };
  }
}

async function unseal(o) {
  if (!o) return null;
  if (o.raw) return hexToBytes(o.raw);
  const key = await db.get("kv", "vault");
  if (!key) return null;
  const pt = await crypto.subtle.decrypt({ name: "AES-GCM", iv: hexToBytes(o.iv) }, key, hexToBytes(o.ct));
  return new Uint8Array(pt);
}

/** at start: the account saved on this page, if any */
export async function restore() {
  await load();
  try {
    const sk = await unseal(S.kv.sk);
    if (sk && S.profile) {
      S.me = { sk, pk: getPublicKey(sk) };
      const st = S.kv.statuses;
      if (st) for (const [k, v] of Object.entries(st)) S.statuses.set(k, v);
      changed();
      M.start();
      return true;
    }
  } catch (e) {
    console.warn("restore", e);
  }
  return false;
}

async function begin(sk, profile, origin, joined) {
  if (!S.kv.device) setKv("device", newId().slice(0, 16));
  setKv("deviceName", deviceName());
  setKv("sk", await seal(sk));
  setKv("origin", origin);
  if (joined) setKv("joined", joined);
  setKv("profile", profile);
  S.me = { sk, pk: getPublicKey(sk) };
  await db.flushNow();
  changed();
  M.start();
}

export async function createAccount(profile) {
  const sk = generateSecretKey();
  await begin(sk, profile, "web", nowSec());
  setKv("showCode", true);
}

/** the recovery code: the profile comes from the directory (or is asked when it isn't there) */
export async function findProfile(sk) {
  const pk = getPublicKey(sk);
  const pool = M.relays.relays.size ? M.relays : tempPool();
  const evs = await pool.query([{ kinds: [KIND_PROFILE], authors: [pk], "#d": ["monolith-profile"], limit: 5 }], 6000);
  if (pool !== M.relays) setTimeout(() => pool.stop(), 100);
  const best = evs.filter((e) => verifyEvent(e)).sort((a, b) => b.created_at - a.created_at)[0];
  if (!best) return null;
  try {
    const o = JSON.parse(best.content);
    if (!o.u) return null;
    return { profile: profileFrom(o), joined: Number(o.j) || 0 };
  } catch {
    return null;
  }
}

export async function recoverAccount(sk, profile, joined) {
  await begin(sk, profile, "recovery", joined || 0);
  // the phone (if it has the account) sends friends, groups and recent chats
  setTimeout(() => M.askPhoneForData(), 4000);
}

export const recoveryCode = () => (S.me ? encodeRecovery(S.me.sk) : "");

export async function logout(tellPhone = true) {
  try {
    if (tellPhone && S.me) {
      // a last word for the phone: this page is gone
      M.relays.publish(wrap(S.me.sk, S.me.pk, { t: "mine", dv: S.kv.device, k: "bye", av: M.WEB_VERSION, ae: "web" }, false, 30 * 86400));
      await new Promise((r) => setTimeout(r, 900));
    }
  } catch {}
  M.stop();
  await wipeAll();
  location.reload();
}

// ------------------------------------------------------------------ linking with the phone

function tempPool() {
  const p = new RelayPool();
  p.start(relayList());
  return p;
}

/**
 * Shows a code for the phone to scan: "monolith-link:<one-time public key>:<this device>".
 * The phone sends the account to that one-time key; [onProgress](got, total); resolves when done.
 */
export function startLink(onCode, onProgress) {
  const eph = generateSecretKey();
  const ephPub = getPublicKey(eph);
  const pool = tempPool();
  const name = deviceName();
  onCode("monolith-link:" + ephPub + ":" + name);
  let cancelled = false;
  const promise = new Promise((resolve, reject) => {
    pool.subscribe("link", () => [{ kinds: [KIND_WRAP, KIND_EPHEMERAL], "#p": [ephPub], since: nowSec() - 120 }]);
    let busy = Promise.resolve();
    pool.onEvent((ev) => {
      busy = busy.then(async () => {
        if (cancelled) return;
        const inner = unwrap(eph, ephPub, ev);
        if (!inner || inner.payload?.t !== "linkpart") return;
        try {
          const st = await M.collectStatePart(inner.payload, onProgress);
          if (!st) return;
          const sk = hexToBytes(st.sk || "");
          // the account sent must be the one that signed the envelope
          if (getPublicKey(sk) !== inner.from) throw new Error("mismatch");
          cancelled = true;
          pool.stop();
          // the phone knows this page by the start of the one-time key
          setKv("device", ephPub.slice(0, 16));
          await begin(sk, profileFrom(st.p), "link", Number(st.j) || 0);
          M.applyState(st, true);
          setKv("helloAt", Date.now());
          resolve(true);
        } catch (e) {
          reject(e);
        }
      });
    });
  });
  return {
    promise,
    cancel() {
      cancelled = true;
      pool.stop();
    },
  };
}
