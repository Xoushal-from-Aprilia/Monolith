import { useEffect, useState } from "react";
import { Icon, Mark } from "./icons.jsx";
import { QrCode, Spinner, EmojiPicker, Modal, copyText, useUi } from "./common.jsx";
import { t } from "../core/i18n.js";
import { createAccount, recoverAccount, findProfile, startLink, recoveryCode } from "../core/account.js";
import { parseSecret } from "../core/recovery.js";
import { normalizeUsername, isValidUsername, isIOS, isStandalone, siteHref } from "../core/util.js";
import * as M from "../core/messenger.js";
import { RelayPool, relayList } from "../core/relays.js";
import { KIND_PROFILE } from "../core/envelope.js";

export function Welcome() {
  const [step, setStep] = useState("home");
  return (
    <div className="welcome">
      {step === "home" && (
        <a className="to-site" href={siteHref()}>
          <Icon name="back" size={18} /> {t("Il sito di Monolith")}
        </a>
      )}
      <div className="welcome-card">
        {step === "home" && <Home go={setStep} />}
        {step === "link" && <LinkPhone back={() => setStep("home")} />}
        {step === "create" && <Create back={() => setStep("home")} />}
        {step === "recover" && <Recover back={() => setStep("home")} />}
      </div>
      {step === "home" && isIOS() && !isStandalone() && (
        <p className="welcome-ios">
          <Icon name="plus" size={16} /> {t("Su iPhone: tocca Condividi e poi «Aggiungi alla schermata Home», così Monolith si apre come un'app.")}
        </p>
      )}
    </div>
  );
}

function Home({ go }) {
  return (
    <>
      <div className="welcome-mark"><Mark size={54} /></div>
      <h1 className="welcome-title">Monolith</h1>
      <p className="welcome-sub">{t("Le tue chat, i tuoi amici e i tuoi gruppi, anche sul computer e su iPhone.")}</p>
      <div className="welcome-actions">
        <button className="choice" onClick={() => go("link")}>
          <span className="choice-icon"><Icon name="qr" /></span>
          <span className="choice-text">
            <b>{t("Collega il telefono")}</b>
            <span>{t("Usa qui il tuo account di Monolith, sempre in pari con il telefono.")}</span>
          </span>
        </button>
        <button className="choice" onClick={() => go("create")}>
          <span className="choice-icon"><Icon name="user_plus" /></span>
          <span className="choice-text">
            <b>{t("Crea un account")}</b>
            <span>{t("Non hai Android? Inizia da qui.")}</span>
          </span>
        </button>
        <button className="choice" onClick={() => go("recover")}>
          <span className="choice-icon"><Icon name="key" /></span>
          <span className="choice-text">
            <b>{t("Ho un codice di recupero")}</b>
            <span>{t("Rientra nel tuo account con il codice.")}</span>
          </span>
        </button>
      </div>
      <p className="welcome-foot">{t("Tutto resta cifrato tra te e i tuoi amici. Monolith non ha server: questa pagina conserva i dati solo in questo browser.")}</p>
      <a className="welcome-android" href={siteHref() + "#scarica"}>{t("Hai Android? Scarica l'app di Monolith")}</a>
    </>
  );
}

function LinkPhone({ back }) {
  const [code, setCode] = useState("");
  const [prog, setProg] = useState(null);
  const [err, setErr] = useState(null);
  const [round, setRound] = useState(0);
  useEffect(() => {
    setErr(null);
    setProg(null);
    const l = startLink(setCode, (got, n) => setProg([got, n]));
    l.promise.catch(() => setErr(t("Qualcosa non è andato: riprova a inquadrare il codice.")));
    return () => l.cancel();
  }, [round]);
  return (
    <>
      <button className="icon-btn back" onClick={back} aria-label={t("Indietro")}><Icon name="back" /></button>
      <h2 className="welcome-h2">{t("Collega il telefono")}</h2>
      <div className="link-grid">
        <div className="link-qr" data-code={code}>
          {code ? <QrCode text={code} size={232} /> : <Spinner size={32} />}
          {prog && (
            <div className="link-prog">
              <Spinner size={18} /> {t("Ricevo i tuoi dati… {0}/{1}", prog[0], prog[1])}
            </div>
          )}
        </div>
        <ol className="link-steps">
          <li>{t("Apri Monolith sul telefono (versione 2.11.0 o più recente)")}</li>
          <li>{t("Vai in Impostazioni → Dispositivi collegati")}</li>
          <li>{t("Tocca «Collega un dispositivo» e inquadra questo codice")}</li>
        </ol>
      </div>
      {err && (
        <p className="err">
          {err} <button className="link-btn" onClick={() => setRound((x) => x + 1)}>{t("Nuovo codice")}</button>
        </p>
      )}
      <p className="welcome-foot">{t("Il telefono ti chiede conferma prima di collegare. Puoi scollegare questo dispositivo quando vuoi dal telefono.")}</p>
    </>
  );
}

function ProfileForm({ initial, onSubmit, busyLabel, submitLabel, checkName = true }) {
  const [u, setU] = useState(initial?.u || "");
  const [n, setN] = useState(initial?.n || "");
  const [e, setE] = useState(initial?.e || "🙂");
  const [b, setB] = useState(initial?.b || "");
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState(null);
  const [pick, setPick] = useState(false);
  const user = normalizeUsername(u);
  const submit = async (ev) => {
    ev.preventDefault();
    if (!isValidUsername(user)) return setErr(t("Username: da 3 a 20 caratteri tra lettere minuscole, numeri, punto e trattino basso."));
    setBusy(true);
    setErr(null);
    try {
      if (checkName) {
        const pool = new RelayPool();
        pool.start(relayList());
        await new Promise((r) => setTimeout(r, 1200));
        const evs = await pool.query([{ kinds: [KIND_PROFILE], "#d": ["monolith-profile"], "#u": [user], limit: 5 }], 5000);
        pool.stop();
        if (evs.some((x) => { try { return JSON.parse(x.content).u === user; } catch { return false; } })) {
          setBusy(false);
          return setErr(t("Questo username è già preso: scegline un altro."));
        }
      }
      await onSubmit({ u: user, n: n.trim() || user, e, b: b.trim() });
    } catch {
      setErr(t("Qualcosa non è andato: riprova."));
      setBusy(false);
    }
  };
  return (
    <form className="form" onSubmit={submit}>
      <div className="form-row">
        <button type="button" className="emoji-btn" onClick={() => setPick(true)} aria-label={t("Scegli un'emoji")}>{e}</button>
        <label className="field grow">
          <span>{t("Nome")}</span>
          <input value={n} onChange={(x) => setN(x.target.value)} maxLength={40} placeholder={t("Come ti chiamano gli amici")} autoFocus />
        </label>
      </div>
      <label className="field">
        <span>{t("Username")}</span>
        <div className="at-input">
          <i>@</i>
          <input value={u} onChange={(x) => setU(x.target.value.toLowerCase())} maxLength={21} placeholder="mario.rossi" autoCapitalize="none" autoCorrect="off" spellCheck={false} />
        </div>
      </label>
      <label className="field">
        <span>{t("Bio")} <em>({t("facoltativa")})</em></span>
        <input value={b} onChange={(x) => setB(x.target.value)} maxLength={140} />
      </label>
      {err && <p className="err">{err}</p>}
      <button className="btn big" disabled={busy}>{busy ? <><Spinner size={18} /> {busyLabel}</> : submitLabel}</button>
      {pick && (
        <Modal onClose={() => setPick(false)} title={t("Scegli un'emoji")} small>
          <EmojiPicker onPick={(x) => (setE(x), setPick(false))} />
        </Modal>
      )}
    </form>
  );
}

function Create({ back }) {
  return (
    <>
      <button className="icon-btn back" onClick={back} aria-label={t("Indietro")}><Icon name="back" /></button>
      <h2 className="welcome-h2">{t("Crea un account")}</h2>
      <p className="muted">{t("Gli amici ti trovano con il tuo username.")}</p>
      <ProfileForm onSubmit={(p) => createAccount(p)} busyLabel={t("Controllo…")} submitLabel={t("Crea l'account")} />
    </>
  );
}

function Recover({ back }) {
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState(null);
  const [need, setNeed] = useState(null);
  const go = async (ev) => {
    ev.preventDefault();
    const sk = parseSecret(code);
    if (!sk) return setErr(t("Codice non valido: controlla di averlo scritto tutto."));
    setBusy(true);
    setErr(null);
    const found = await findProfile(sk);
    if (found) await recoverAccount(sk, found.profile, found.joined);
    else {
      setBusy(false);
      setNeed(sk);
    }
  };
  if (need)
    return (
      <>
        <button className="icon-btn back" onClick={() => setNeed(null)} aria-label={t("Indietro")}><Icon name="back" /></button>
        <h2 className="welcome-h2">{t("Il tuo profilo")}</h2>
        <p className="muted">{t("Non ho trovato il profilo di questo account: scegli nome e username.")}</p>
        <ProfileForm onSubmit={(p) => recoverAccount(need, p, 0)} busyLabel={t("Controllo…")} submitLabel={t("Entra")} />
      </>
    );
  return (
    <>
      <button className="icon-btn back" onClick={back} aria-label={t("Indietro")}><Icon name="back" /></button>
      <h2 className="welcome-h2">{t("Ho un codice di recupero")}</h2>
      <p className="muted">{t("Sul telefono è in Impostazioni → Privacy e sicurezza → Codice di recupero, oppure dove l'hai salvato quando hai creato l'account.")}</p>
      <form className="form" onSubmit={go}>
        <label className="field">
          <span>{t("Codice di recupero")}</span>
          <textarea className="code-input" value={code} onChange={(x) => setCode(x.target.value)} rows={3} placeholder="ABCDE-FGHJK-…" autoCapitalize="characters" autoCorrect="off" spellCheck={false} />
        </label>
        {err && <p className="err">{err}</p>}
        <button className="btn big" disabled={busy || !code.trim()}>{busy ? <><Spinner size={18} /> {t("Cerco il tuo profilo…")}</> : t("Entra")}</button>
      </form>
    </>
  );
}

/** right after creating the account: the code that brings it back */
export function SaveCode({ onDone }) {
  const ui = useUi();
  const code = recoveryCode();
  return (
    <Modal small>
      <div className="dlg">
        <div className="dlg-icon"><Icon name="key" size={28} /></div>
        <h3>{t("Salva il codice di recupero")}</h3>
        <p>{t("È l'unico modo per rientrare nel tuo account se cancelli i dati del browser o cambi dispositivo. Tienilo in un posto sicuro e non darlo a nessuno.")}</p>
        <div className="code-box">{code}</div>
        <div className="dlg-actions">
          <button className="btn ghost" onClick={() => copyText(code) && ui.toast(t("Copiato"))}><Icon name="copy" size={18} /> {t("Copia")}</button>
          <button className="btn" onClick={onDone}>{t("L'ho salvato")}</button>
        </div>
      </div>
    </Modal>
  );
}

export { M };
