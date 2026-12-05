// Everything stays in this browser, in IndexedDB: nothing goes to a server of ours (there is none).
// Writes are gathered and saved together, a moment later, in one transaction.

const NAME = "monolith";
const VERSION = 1;
export const STORES = ["kv", "friends", "groups", "meta", "messages", "reactions", "votes", "conv", "processed", "chunks", "media", "seen"];

let dbp = null;

function open() {
  if (dbp) return dbp;
  dbp = new Promise((resolve, reject) => {
    const r = indexedDB.open(NAME, VERSION);
    r.onupgradeneeded = () => {
      const db = r.result;
      for (const s of STORES) if (!db.objectStoreNames.contains(s)) db.createObjectStore(s);
    };
    r.onsuccess = () => resolve(r.result);
    r.onerror = () => reject(r.error);
  });
  return dbp;
}

const pending = new Map(); // store -> Map(key -> value | undefined for delete)
let flushTimer = null;
let flushing = Promise.resolve();

function schedule() {
  if (flushTimer) return;
  flushTimer = setTimeout(() => {
    flushTimer = null;
    flushing = flushing.then(flush, flush);
  }, 60);
}

async function flush() {
  if (!pending.size) return;
  const work = new Map(pending);
  pending.clear();
  const db = await open();
  await new Promise((resolve) => {
    const tx = db.transaction([...work.keys()], "readwrite");
    for (const [store, items] of work) {
      const os = tx.objectStore(store);
      for (const [k, v] of items) {
        if (v === undefined) os.delete(k);
        else os.put(v, k);
      }
    }
    tx.oncomplete = resolve;
    tx.onerror = resolve;
    tx.onabort = resolve;
  });
}

export function put(store, key, value) {
  let m = pending.get(store);
  if (!m) pending.set(store, (m = new Map()));
  m.set(key, value);
  schedule();
}

export function del(store, key) {
  put(store, key, undefined);
}

export async function flushNow() {
  clearTimeout(flushTimer);
  flushTimer = null;
  flushing = flushing.then(flush, flush);
  await flushing;
}

export async function get(store, key) {
  const db = await open();
  return new Promise((resolve) => {
    const r = db.transaction(store).objectStore(store).get(key);
    r.onsuccess = () => resolve(r.result);
    r.onerror = () => resolve(undefined);
  });
}

/** every (key, value) of a store */
export async function entries(store) {
  const db = await open();
  return new Promise((resolve) => {
    const out = [];
    const r = db.transaction(store).objectStore(store).openCursor();
    r.onsuccess = () => {
      const c = r.result;
      if (!c) return resolve(out);
      out.push([c.key, c.value]);
      c.continue();
    };
    r.onerror = () => resolve(out);
  });
}

/** logging out: the whole database goes */
export async function wipe() {
  pending.clear();
  clearTimeout(flushTimer);
  flushTimer = null;
  const db = await open();
  await new Promise((resolve) => {
    const tx = db.transaction(STORES, "readwrite");
    for (const s of STORES) tx.objectStore(s).clear();
    tx.oncomplete = resolve;
    tx.onerror = resolve;
  });
}
