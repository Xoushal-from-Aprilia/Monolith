import { useEffect, useRef, useState } from "react";
import { Icon } from "./icons.jsx";
import { Avatar, Empty, Modal, QrCode, QrScanner, Spinner, useUi, ago } from "./common.jsx";
import { S, useStore, FriendStatus } from "../core/store.js";
import { t } from "../core/i18n.js";
import { useNav } from "./Shell.jsx";
import { isOnline } from "./conv.js";
import * as M from "../core/messenger.js";
import { tagOf, isHex64, profileFrom } from "../core/util.js";

export function Friends() {
  useStore();
  const nav = useNav();
  const ui = useUi();
  const [tab, setTab] = useState("friends");
  const [qr, setQr] = useState(false);
  const [scan, setScan] = useState(false);
  const all = [...S.friends.values()];
  const friends = all.filter((f) => f.st === FriendStatus.FRIEND).sort((a, b) => a.n.localeCompare(b.n));
  const incoming = all.filter((f) => f.st === FriendStatus.INCOMING);
  const outgoing = all.filter((f) => f.st === FriendStatus.OUTGOING);

  const onScan = async (text) => {
    setScan(false);
    const m = /^monolith:([0-9a-f]{64}):?(.*)$/i.exec((text || "").trim());
    if (!m) {
      if (text?.startsWith("monolith-link:")) return ui.toast(t("Questo codice serve per collegare un dispositivo, non per aggiungere un amico."));
      return ui.toast(t("Questo non è un codice di Monolith"));
    }
    const pk = m[1].toLowerCase();
    if (pk === M.myPub()) return ui.toast(t("È il tuo codice!"));
    ui.toast(t("Cerco {0}…", "@" + m[2]));
    const res = await M.searchUsers(pk);
    const u = res.find((x) => x.pk === pk) || (m[2] ? { pk, profile: profileFrom({ u: m[2] }) } : null);
    if (!u) return ui.toast(t("Non trovato"));
    M.sendFriendRequest(u);
    M.setVerified(pk, true);
    ui.toast(t("Richiesta inviata a {0}", u.profile.n));
  };

  return (
    <div className="list">
      <header className="list-head">
        <h1>{t("Amici")}</h1>
        <button className="icon-btn" onClick={() => setScan(true)} aria-label={t("Scansiona")}><Icon name="scan" /></button>
        <button className="icon-btn" onClick={() => setQr(true)} aria-label={t("Il mio codice QR")}><Icon name="qr" /></button>
      </header>
      <div className="seg">
        <button className={tab === "friends" ? "on" : ""} onClick={() => setTab("friends")}>{t("Amici")}</button>
        <button className={tab === "requests" ? "on" : ""} onClick={() => setTab("requests")}>
          {t("Richieste")}{incoming.length > 0 && <span className="badge">{incoming.length}</span>}
        </button>
        <button className={tab === "add" ? "on" : ""} onClick={() => setTab("add")}>{t("Aggiungi")}</button>
      </div>
      <div className="list-body">
        {tab === "friends" && (
          <>
            {friends.map((f) => (
              <button key={f.pk} className={"conv" + (nav.conv === f.pk ? " on" : "")} onClick={() => nav.open(f.pk)}>
                <Avatar emoji={f.e} size={46} online={isOnline(f.pk)} />
                <span className="conv-main">
                  <span className="conv-top"><b>{f.n}{f.v && <Icon name="shield" size={14} className="verified" />}</b></span>
                  <span className="conv-sub">
                    {S.statuses.get(f.pk) ? S.statuses.get(f.pk).e + " " + S.statuses.get(f.pk).x : isOnline(f.pk) ? t("online") : "@" + f.u}
                  </span>
                </span>
              </button>
            ))}
            {!friends.length && (
              <Empty icon="people" title={t("Ancora nessun amico")} text={t("Cerca un amico per username o scansiona il suo QR: dovrà accettare la richiesta.")}>
                <button className="btn" onClick={() => setTab("add")}><Icon name="user_plus" size={18} /> {t("Aggiungi un amico")}</button>
              </Empty>
            )}
          </>
        )}
        {tab === "requests" && (
          <>
            {incoming.length > 0 && <div className="list-label">{t("Ricevute")}</div>}
            {incoming.map((f) => (
              <div key={f.pk} className="conv static">
                <Avatar emoji={f.e} size={46} />
                <span className="conv-main">
                  <span className="conv-top"><b>{f.n}</b></span>
                  <span className="conv-sub">@{f.u} #{tagOf(f.pk)}</span>
                </span>
                <button className="btn sm" onClick={() => M.acceptFriend(f.pk)}>{t("Accetta")}</button>
                <button className="icon-btn" onClick={() => M.declineFriend(f.pk)} aria-label={t("Rifiuta")}><Icon name="close" /></button>
              </div>
            ))}
            {outgoing.length > 0 && <div className="list-label">{t("Inviate")}</div>}
            {outgoing.map((f) => (
              <div key={f.pk} className="conv static">
                <Avatar emoji={f.e} size={46} />
                <span className="conv-main">
                  <span className="conv-top"><b>{f.n}</b></span>
                  <span className="conv-sub">{t("In attesa")} · {ago(f.c || Date.now())}</span>
                </span>
                <button className="icon-btn" onClick={() => M.declineFriend(f.pk)} aria-label={t("Annulla")}><Icon name="close" /></button>
              </div>
            ))}
            {!incoming.length && !outgoing.length && <Empty icon="user_plus" title={t("Nessuna richiesta")} />}
          </>
        )}
        {tab === "add" && <AddFriend onScan={() => setScan(true)} onQr={() => setQr(true)} />}
      </div>
      {qr && <MyQr onClose={() => setQr(false)} />}
      {scan && <QrScanner onResult={onScan} onClose={() => setScan(false)} hint={t("Inquadra il codice QR del tuo amico")} />}
    </div>
  );
}

function AddFriend({ onScan, onQr }) {
  const ui = useUi();
  const [q, setQ] = useState("");
  const [busy, setBusy] = useState(false);
  const [res, setRes] = useState(null);
  const timer = useRef(0);
  useEffect(() => {
    clearTimeout(timer.current);
    const query = q.trim();
    if (query.replace(/^@/, "").split("#")[0].length < 3 && !isHex64(query)) {
      setRes(null);
      return;
    }
    timer.current = setTimeout(async () => {
      setBusy(true);
      const r = await M.searchUsers(query);
      setRes(r);
      setBusy(false);
    }, 450);
  }, [q]);
  return (
    <div className="add-friend">
      <div className="search">
        <Icon name="search" size={18} />
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder={t("Username, es. mario o mario#3bf0")} autoCapitalize="none" autoCorrect="off" spellCheck={false} autoFocus />
        {busy && <Spinner size={16} />}
      </div>
      {res && res.map((u) => {
        const f = S.friends.get(u.pk);
        const st = f?.st;
        return (
          <div key={u.pk} className="conv static">
            <Avatar emoji={u.profile.e} size={46} />
            <span className="conv-main">
              <span className="conv-top"><b>{u.profile.n}</b></span>
              <span className="conv-sub">@{u.profile.u} #{tagOf(u.pk)}</span>
            </span>
            {st === FriendStatus.FRIEND ? <span className="muted small">{t("Amici")}</span>
              : st === FriendStatus.OUTGOING ? <span className="muted small">{t("Inviata")}</span>
              : <button className="btn sm" onClick={() => (M.sendFriendRequest(u), ui.toast(t("Richiesta inviata a {0}", u.profile.n)))}>{st === FriendStatus.INCOMING ? t("Accetta") : t("Aggiungi")}</button>}
          </div>
        );
      })}
      {res && !res.length && !busy && <Empty icon="search" title={t("Nessuno con questo username")} text={t("Controlla di averlo scritto bene.")} />}
      {!res && (
        <div className="add-ways">
          <button className="choice" onClick={onScan}>
            <span className="choice-icon"><Icon name="scan" /></span>
            <span className="choice-text"><b>{t("Scansiona il QR di un amico")}</b><span>{t("Vi aggiungete e verificate le identità.")}</span></span>
          </button>
          <button className="choice" onClick={onQr}>
            <span className="choice-icon"><Icon name="qr" /></span>
            <span className="choice-text"><b>{t("Il mio codice QR")}</b><span>{t("Fallo scansionare a un amico.")}</span></span>
          </button>
        </div>
      )}
    </div>
  );
}

export function MyQr({ onClose }) {
  const p = S.profile;
  return (
    <Modal onClose={onClose} title={t("Il mio codice QR")} small>
      <div className="myqr">
        <QrCode text={"monolith:" + M.myPub() + ":" + (p?.u || "")} size={250} />
        <b>{p?.e} @{p?.u} #{tagOf(M.myPub())}</b>
        <p className="muted small">{t("Fallo scansionare a un amico: vi aggiungete e verificate le identità.")}</p>
      </div>
    </Modal>
  );
}
