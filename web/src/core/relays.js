// The mailbox: a few public relays, the same ones the phone uses. Every relay gets every
// subscription; events are published to all of them. Reconnects by itself.

export const DEFAULT_RELAYS = [
  "wss://relay.damus.io",
  "wss://nos.lol",
  "wss://relay.primal.net",
  "wss://nostr.mom",
  "wss://offchain.pub",
];

/** the relays to use (a different list can be set for tests: localStorage "monolith_relays") */
export function relayList() {
  try {
    const o = JSON.parse(localStorage.getItem("monolith_relays") || "null");
    if (Array.isArray(o) && o.length) return o;
  } catch {}
  return DEFAULT_RELAYS;
}

class Relay {
  constructor(pool, url) {
    this.pool = pool;
    this.url = url;
    this.ws = null;
    this.open = false;
    this.backoff = 1000;
    this.closed = false;
    this.queue = [];
    this.timer = null;
    this.connect();
  }

  connect() {
    if (this.closed) return;
    clearTimeout(this.timer);
    let ws;
    try {
      ws = new WebSocket(this.url);
    } catch {
      this.retry();
      return;
    }
    this.ws = ws;
    ws.onopen = () => {
      this.open = true;
      this.backoff = 1000;
      for (const [id, filters] of this.pool.subs) this.send(["REQ", id, ...filters()]);
      for (const [id, q] of this.pool.queries) this.send(["REQ", id, ...q.filters]);
      const q = this.queue;
      this.queue = [];
      q.forEach((m) => this.send(m));
      this.pool.changed();
    };
    ws.onmessage = (e) => {
      let m;
      try {
        m = JSON.parse(e.data);
      } catch {
        return;
      }
      this.pool.onMessage(this, m);
    };
    ws.onclose = () => {
      const was = this.open;
      this.open = false;
      this.ws = null;
      if (was) this.pool.changed();
      this.retry();
    };
    ws.onerror = () => {
      try {
        ws.close();
      } catch {}
    };
  }

  retry() {
    if (this.closed) return;
    clearTimeout(this.timer);
    this.timer = setTimeout(() => this.connect(), this.backoff);
    this.backoff = Math.min(this.backoff * 2, 60000);
  }

  send(msg) {
    if (this.open && this.ws?.readyState === 1) {
      try {
        this.ws.send(JSON.stringify(msg));
        return true;
      } catch {}
    }
    return false;
  }

  /** an event to publish waits for the connection (a few, not forever) */
  publish(ev) {
    if (!this.send(["EVENT", ev])) {
      this.queue.push(["EVENT", ev]);
      if (this.queue.length > 400) this.queue.shift();
    }
  }

  reconnectNow() {
    if (this.open) return;
    this.backoff = 1000;
    this.connect();
  }

  close() {
    this.closed = true;
    clearTimeout(this.timer);
    try {
      this.ws?.close();
    } catch {}
  }
}

export class RelayPool {
  constructor() {
    this.relays = new Map();
    this.subs = new Map(); // id -> () => filters[]
    this.queries = new Map(); // id -> {filters, events, eose:Set, resolve}
    this.listeners = new Set();
    this.okListeners = new Set();
    this.stateListeners = new Set();
    this.seen = new Set();
    this.seenOrder = [];
  }

  start(urls) {
    for (const u of urls) if (!this.relays.has(u)) this.relays.set(u, new Relay(this, u));
    for (const [u, r] of this.relays) if (!urls.includes(u)) {
      r.close();
      this.relays.delete(u);
    }
  }

  stop() {
    for (const r of this.relays.values()) r.close();
    this.relays.clear();
    this.subs.clear();
  }

  connectedCount() {
    let n = 0;
    for (const r of this.relays.values()) if (r.open) n++;
    return n;
  }

  changed() {
    this.stateListeners.forEach((f) => f(this.connectedCount()));
  }

  onEvent(f) {
    this.listeners.add(f);
    return () => this.listeners.delete(f);
  }

  onOk(f) {
    this.okListeners.add(f);
    return () => this.okListeners.delete(f);
  }

  onState(f) {
    this.stateListeners.add(f);
    return () => this.stateListeners.delete(f);
  }

  subscribe(id, filters) {
    this.subs.set(id, filters);
    for (const r of this.relays.values()) {
      r.send(["CLOSE", id]);
      r.send(["REQ", id, ...filters()]);
    }
  }

  unsubscribe(id) {
    this.subs.delete(id);
    for (const r of this.relays.values()) r.send(["CLOSE", id]);
  }

  publish(ev) {
    for (const r of this.relays.values()) r.publish(ev);
  }

  reconnectNow() {
    for (const r of this.relays.values()) r.reconnectNow();
  }

  /** one-off question to every relay: the events they have, until all say "that's all" (or 6 s) */
  query(filters, timeout = 6000) {
    const id = "q" + Math.random().toString(36).slice(2, 10);
    return new Promise((resolve) => {
      const q = { filters, events: new Map(), eose: new Set(), resolve: null };
      const finish = () => {
        if (!this.queries.has(id)) return;
        this.queries.delete(id);
        for (const r of this.relays.values()) r.send(["CLOSE", id]);
        resolve([...q.events.values()]);
      };
      q.resolve = finish;
      this.queries.set(id, q);
      let sent = 0;
      for (const r of this.relays.values()) if (r.send(["REQ", id, ...filters])) sent++;
      setTimeout(finish, sent ? timeout : Math.min(timeout, 3000));
    });
  }

  onMessage(relay, m) {
    const [type, a, b, c] = m;
    if (type === "EVENT") {
      const q = this.queries.get(a);
      if (q) {
        if (b && b.id) q.events.set(b.id, b);
        return;
      }
      if (!this.subs.has(a) || !b || !b.id) return;
      if (this.seen.has(b.id)) return;
      this.seen.add(b.id);
      this.seenOrder.push(b.id);
      if (this.seenOrder.length > 5000) this.seen.delete(this.seenOrder.shift());
      this.listeners.forEach((f) => f(b, a));
    } else if (type === "EOSE") {
      const q = this.queries.get(a);
      if (q) {
        q.eose.add(relay.url);
        let open = 0;
        for (const r of this.relays.values()) if (r.open) open++;
        if (q.eose.size >= open) q.resolve();
      }
    } else if (type === "OK") {
      this.okListeners.forEach((f) => f(a, !!b, c));
    }
  }
}
