import { useState } from "react";
import { Icon, Mark } from "./icons.jsx";
import { Avatar, Row, Switch, Modal, useUi, EmojiPicker, copyText, ago } from "./common.jsx";
import { S, useStore, setKv } from "../core/store.js";
import { t, LANGS, getLang, setLang } from "../core/i18n.js";
import { tagOf, isIOS, isStandalone } from "../core/util.js";
import * as M from "../core/messenger.js";
import { recoveryCode, logout } from "../core/account.js";
import { askNotifications, notifyPermission, canNotify } from "../core/notify.js";
import { MyQr } from "./Friends.jsx";
import { applyTheme } from "../theme.js";

export function Me() {
  useStore();
  const ui = useUi();
  const p = S.profile || {};
  const [edit, setEdit] = useState(false);
  const [status, setStatus] = useState(false);
  const [qr, setQr] = useState(false);
  const [code, setCode] = useState(false);
  const st = S.kv.myStatus && S.kv.myStatus.u > Date.now() ? S.kv.myStatus : null;
  return (
    <div className="list">
      <header className="list-head"><h1>{t("Tu")}</h1></header>
      <div className="list-body">
        <div className="me-hero">
          <Avatar emoji={p.e} size={92} onClick={() => setEdit(true)} />
          <h2>{p.n}</h2>
          <p className="muted">@{p.u} #{tagOf(M.myPub())}</p>
          {p.b && <p className="bio">{p.b}</p>}
          <button className="btn ghost sm" onClick={() => setEdit(true)}><Icon name="edit" size={16} /> {t("Modifica il profilo")}</button>
        </div>
        <Row icon={<span className="row-emoji">{st ? st.e : "💬"}</span>} title={t("Stato")} sub={st ? st.x || t("Per 24 ore") : t("Fai sapere agli amici cosa stai facendo, per 24 ore")} onClick={() => setStatus(true)} />
        <Row icon="qr" title={t("Il mio codice QR")} sub={t("Fallo scansionare a un amico")} onClick={() => setQr(true)} />
        <Row icon="key" title={t("Codice di recupero")} sub={t("Serve per rientrare nell'account su un altro dispositivo")} onClick={() => ui.confirm({ title: t("Mostrare il codice di recupero?"), text: t("Chi ha questo codice ha il tuo account. Non mostrarlo a nessuno."), ok: t("Mostra") }).then((ok) => ok && setCode(true))} />
      </div>
      {edit && <EditProfile onClose={() => setEdit(false)} />}
      {status && <StatusDialog onClose={() => setStatus(false)} current={st} />}
      {qr && <MyQr onClose={() => setQr(false)} />}
      {code && (
        <Modal onClose={() => setCode(false)} title={t("Codice di recupero")} small>
          <div className="dlg">
            <div className="code-box">{recoveryCode()}</div>
            <div className="dlg-actions">
              <button className="btn ghost" onClick={() => copyText(recoveryCode()) && ui.toast(t("Copiato"))}><Icon name="copy" size={18} /> {t("Copia")}</button>
              <button className="btn" onClick={() => setCode(false)}>{t("Chiudi")}</button>
            </div>
          </div>
        </Modal>
      )}
    </div>
  );
}

function EditProfile({ onClose }) {
  const p = S.profile || {};
  const [n, setN] = useState(p.n || "");
  const [e, setE] = useState(p.e || "🙂");
  const [b, setB] = useState(p.b || "");
  const [pick, setPick] = useState(false);
  return (
    <Modal onClose={onClose} title={t("Modifica il profilo")} small>
      <div className="form pad">
        <div className="form-row">
          <button type="button" className="emoji-btn" onClick={() => setPick(true)}>{e}</button>
          <label className="field grow">
            <span>{t("Nome")}</span>
            <input value={n} onChange={(x) => setN(x.target.value)} maxLength={40} />
          </label>
        </div>
        <label className="field">
          <span>{t("Bio")}</span>
          <textarea value={b} onChange={(x) => setB(x.target.value)} maxLength={140} rows={2} />
        </label>
        <p className="muted small">{t("Lo username non si può cambiare: @{0}", p.u)}</p>
        <button className="btn big" onClick={() => (M.updateProfile({ ...p, n: n.trim() || p.u, e, b: b.trim() }), onClose())}>{t("Salva")}</button>
      </div>
      {pick && (
        <Modal onClose={() => setPick(false)} title={t("Scegli un'emoji")} small>
          <EmojiPicker onPick={(x) => (setE(x), setPick(false))} />
        </Modal>
      )}
    </Modal>
  );
}

const STATUS_IDEAS = [
  ["☕", "In pausa" /*i18n*/],
  ["💼", "Al lavoro" /*i18n*/],
  ["📚", "Sto studiando" /*i18n*/],
  ["🏃", "In palestra" /*i18n*/],
  ["✈️", "In viaggio" /*i18n*/],
  ["🎮", "Sto giocando" /*i18n*/],
  ["😴", "Sto dormendo" /*i18n*/],
  ["🎧", "Musica" /*i18n*/],
];

function StatusDialog({ onClose, current }) {
  const [e, setE] = useState(current?.e || "💬");
  const [x, setX] = useState(current?.x || "");
  const [pick, setPick] = useState(false);
  return (
    <Modal onClose={onClose} title={t("Stato")} small>
      <div className="form pad">
        <div className="form-row">
          <button type="button" className="emoji-btn" onClick={() => setPick(true)}>{e}</button>
          <label className="field grow">
            <span>{t("Cosa stai facendo?")}</span>
            <input value={x} onChange={(v) => setX(v.target.value)} maxLength={80} autoFocus />
          </label>
        </div>
        <div className="chips">
          {STATUS_IDEAS.map(([em, tx]) => (
            <button key={tx} className="chip" onClick={() => (setE(em), setX(t(tx)))}>{em} {t(tx)}</button>
          ))}
        </div>
        <p className="muted small">{t("Lo vedono i tuoi amici per 24 ore.")}</p>
        <div className="dlg-actions">
          {current && <button className="btn ghost" onClick={() => (M.setStatus(null, null), onClose())}>{t("Togli lo stato")}</button>}
          <button className="btn" onClick={() => (M.setStatus(e, x), onClose())}>{t("Pubblica")}</button>
        </div>
      </div>
      {pick && (
        <Modal onClose={() => setPick(false)} title={t("Scegli un'emoji")} small>
          <EmojiPicker onPick={(v) => (setE(v), setPick(false))} />
        </Modal>
      )}
    </Modal>
  );
}

export function Settings() {
  useStore();
  const ui = useUi();
  const [perm, setPerm] = useState(notifyPermission());
  const theme = S.kv.theme || "system";
  const origin = S.kv.origin;
  const langMenu = (e) =>
    ui.menu({
      x: e.clientX,
      y: e.clientY,
      items: LANGS.map(([code, name]) => ({ label: name + (getLang() === code ? "  ✓" : ""), onClick: () => (setLang(code), location.reload()) })),
    });
  const themeMenu = (e) =>
    ui.menu({
      x: e.clientX,
      y: e.clientY,
      items: [["system", t("Sistema")], ["light", t("Chiaro")], ["dark", t("Scuro")]].map(([k, l]) => ({ label: l + (theme === k ? "  ✓" : ""), onClick: () => (setKv("theme", k), applyTheme(k)) })),
    });
  const leave = async () => {
    const text = origin === "link"
      ? t("Questo dispositivo si scollega e cancella le chat salvate qui. Sul telefono resta tutto.")
      : t("Le chat salvate in questo browser vengono cancellate. Per rientrare ti serve il codice di recupero: l'hai salvato?");
    if (await ui.confirm({ title: t("Uscire da questo dispositivo?"), text, ok: t("Esci"), danger: true })) logout(true);
  };
  return (
    <div className="list">
      <header className="list-head"><h1>{t("Impostazioni")}</h1></header>
      <div className="list-body">
        <div className="list-label">{t("Aspetto")}</div>
        <Row icon="sun" title={t("Tema")} sub={theme === "light" ? t("Chiaro") : theme === "dark" ? t("Scuro") : t("Sistema")} onClick={themeMenu} />
        <Row icon="globe" title={t("Lingua")} sub={LANGS.find((l) => l[0] === getLang())?.[1]} onClick={langMenu} />

        <div className="list-label">{t("Notifiche")}</div>
        {canNotify() ? (
          perm === "granted" ? (
            <Switch label={t("Notifiche")} sub={t("Mentre questa pagina è aperta, anche in un'altra scheda")} on={!S.kv.notifyOff} onChange={(v) => setKv("notifyOff", !v)} />
          ) : (
            <Row icon="bell" title={t("Attiva le notifiche")} sub={perm === "denied" ? t("Bloccate dal browser: abilitale nelle impostazioni del sito") : t("Per sapere quando arriva un messaggio")} onClick={perm === "denied" ? null : async () => setPerm(await askNotifications())} />
          )
        ) : (
          <Row icon="bell" title={t("Notifiche")} sub={isIOS() && !isStandalone() ? t("Su iPhone funzionano dopo aver aggiunto Monolith alla schermata Home") : t("Questo browser non le supporta")} />
        )}
        <Switch label={t("Suoni")} on={S.kv.sound !== false} onChange={(v) => setKv("sound", v)} />

        <div className="list-label">{t("Questo dispositivo")}</div>
        <Row
          icon={origin === "link" ? "link" : "monitor"}
          title={S.kv.deviceName || "Web"}
          sub={origin === "link" ? t("Collegato al tuo telefono: messaggi sempre in pari") : origin === "recovery" ? t("Entrato con il codice di recupero") : t("Account creato qui")}
        />
        <Row icon="globe" title={S.relayCount > 0 ? t("Connesso") : t("Connessione…")} sub={S.kv.lastWrapSec ? t("Ultimo messaggio ricevuto {0}", ago(S.kv.lastWrapSec * 1000)) : ""} />
        {origin === "recovery" && <Row icon="phone" title={t("Prendi chat e amici dal telefono")} sub={t("Il telefono con questo account li manda qui (versione 2.11.0 o più recente)")} onClick={() => (M.askPhoneForData(), ui.toast(t("Richiesta inviata al telefono")))} />}
        {isIOS() && !isStandalone() && <Row icon="plus" title={t("Aggiungi alla schermata Home")} sub={t("Tocca Condividi e poi «Aggiungi alla schermata Home»")} />}

        <div className="list-label" />
        <Row icon="logout" title={t("Esci da questo dispositivo")} danger onClick={leave} />

        <div className="about">
          <Mark size={26} />
          <span>Monolith Web {M.WEB_VERSION}</span>
          <a href="https://monolith.support" target="_blank" rel="noopener">monolith.support</a>
        </div>
      </div>
    </div>
  );
}
