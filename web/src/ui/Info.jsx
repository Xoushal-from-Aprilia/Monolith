import { useMemo, useState } from "react";
import { Icon } from "./icons.jsx";
import { Avatar, Row, Switch, Modal, useUi, EmojiPicker, ago, dateShort } from "./common.jsx";
import { S, useStore, convSetting, memberList, isAdmin, metaOf, convMessages, mediaUrl, FriendStatus } from "../core/store.js";
import { t } from "../core/i18n.js";
import { useNav } from "./Shell.jsx";
import { convTitle, convEmoji, isGroup, groupOf, handle, personName, personEmoji, isOnline } from "./conv.js";
import * as M from "../core/messenger.js";
import { FriendPicker } from "./ChatList.jsx";

const TTLS = [0, 3600, 86400, 7 * 86400];

export function Info({ conv }) {
  useStore();
  const nav = useNav();
  const ui = useUi();
  const set = convSetting(conv);
  const g = groupOf(conv);
  const f = !g ? S.friends.get(conv) : null;
  const me = M.myPub();
  const admin = g && isAdmin(g, me);
  const meta = g ? metaOf(g.id) : null;
  const [edit, setEdit] = useState(false);
  const [adding, setAdding] = useState(false);
  const media = useMemo(() => convMessages(conv).filter((m) => (m.kind === "photo" && !m.ex?.once) || m.kind === "video").slice(-24).reverse(), [conv, S.messages.size]);
  const status = f ? S.statuses.get(f.pk) : null;

  const ttlMenu = (e) =>
    ui.menu({
      x: e.clientX,
      y: e.clientY,
      items: TTLS.map((s) => ({ icon: s ? "timer" : "close", label: M.ttlLabel(s) + (set.ttl === s || (!set.ttl && !s) ? "  ✓" : ""), onClick: () => M.setDisappearing(conv, s) })),
    });

  return (
    <div className="info">
      <header className="chat-head">
        <button className="icon-btn" onClick={nav.back} aria-label={t("Chiudi")}><Icon name={nav.wide ? "close" : "back"} /></button>
        <b className="grow">{g ? t("Info gruppo") : t("Info contatto")}</b>
        {g && (admin || meta.ea) && <button className="icon-btn" onClick={() => setEdit(true)} aria-label={t("Modifica")}><Icon name="edit" /></button>}
      </header>
      <div className="info-body">
        <div className="info-hero">
          <Avatar emoji={convEmoji(conv)} size={96} />
          <h2>{convTitle(conv)}{f?.v && <Icon name="shield" size={18} className="verified" />}</h2>
          {f && <p className="muted">{handle(f.pk)}</p>}
          {f && <p className="muted small">{isOnline(f.pk) ? t("online") : f.ls ? t("ultimo accesso {0}", ago(f.ls)) : ""}</p>}
          {g && <p className="muted">{t("{0} membri", memberList(g).length)}</p>}
          {status && <p className="status-chip">{status.e} {status.x}</p>}
          {(f?.b || meta?.ds) && <p className="bio">{f?.b || meta.ds}</p>}
        </div>

        {media.length > 0 && (
          <>
            <div className="list-label">{t("Foto e video")}</div>
            <div className="media-grid">
              {media.map((m) => {
                const u = m.media ? mediaUrl(m.id) : null;
                return (
                  <span key={m.id} className="media-cell">
                    {m.kind === "video" && m.ex?.tb ? <img src={"data:image/jpeg;base64," + m.ex.tb} alt="" /> : u ? <img src={u} alt="" /> : null}
                    {m.kind === "video" && <Icon name="play" size={18} className="media-play" />}
                  </span>
                );
              })}
            </div>
          </>
        )}

        <div className="list-label">{t("Impostazioni della chat")}</div>
        <Row icon="timer" title={t("Messaggi effimeri")} sub={M.ttlLabel(set.ttl || 0)} onClick={ttlMenu} />
        <Switch label={t("Silenzia notifiche")} on={!!set.muted} onChange={(v) => M.setMuted(conv, v)} />

        {g && (
          <>
            <div className="list-label">{t("Membri")}</div>
            {(admin || meta.aa) && <Row icon="user_plus" title={t("Aggiungi membri")} onClick={() => setAdding(true)} />}
            {memberList(g)
              .sort((a, b) => (a === me ? -1 : b === me ? 1 : personName(a).localeCompare(personName(b))))
              .map((pk) => {
                const isA = isAdmin(g, pk);
                const title = meta.tt?.[pk] || (g.admin === pk ? t("Creatore") : isA ? t("Amministratore") : "");
                return (
                  <button
                    key={pk}
                    className="conv"
                    onClick={(e) => {
                      if (pk === me) return;
                      const items = [];
                      if (S.friends.get(pk)?.st === FriendStatus.FRIEND) items.push({ icon: "chat", label: t("Scrivi a {0}", personName(pk)), onClick: () => nav.open(pk) });
                      if (admin && pk !== g.admin) {
                        items.push(
                          isA
                            ? { icon: "crown", label: t("Togli da amministratore"), onClick: () => M.setGroupMeta(g.id, (m) => ({ ...m, ad: m.ad.filter((x) => x !== pk) })) }
                            : { icon: "crown", label: t("Rendi amministratore"), onClick: () => M.setGroupMeta(g.id, (m) => ({ ...m, ad: [...m.ad, pk] })) },
                        );
                        items.push({
                          icon: "trash",
                          label: t("Rimuovi dal gruppo"),
                          danger: true,
                          onClick: () => ui.confirm({ title: t("Rimuovere {0} dal gruppo?", personName(pk)), ok: t("Rimuovi"), danger: true }).then((ok) => ok && M.removeFromGroup(g.id, pk)),
                        });
                      }
                      if (items.length) ui.menu({ x: e.clientX, y: e.clientY, items });
                    }}
                  >
                    <Avatar emoji={personEmoji(pk)} size={40} online={pk !== me && isOnline(pk)} />
                    <span className="conv-main">
                      <span className="conv-top"><b>{pk === me ? t("Tu") : personName(pk)}</b>{title && <em className="role">{title}</em>}</span>
                      <span className="conv-sub">{handle(pk)}</span>
                    </span>
                  </button>
                );
              })}
            {admin && (
              <>
                <div className="list-label">{t("Permessi")}</div>
                <Switch label={t("Solo gli amministratori scrivono")} on={!!meta.sa} onChange={(v) => M.setGroupMeta(g.id, (m) => ({ ...m, sa: v }))} />
                <Switch label={t("Tutti possono aggiungere persone")} on={!!meta.aa} onChange={(v) => M.setGroupMeta(g.id, (m) => ({ ...m, aa: v }))} />
                <Switch label={t("Tutti possono modificare il gruppo")} sub={t("Nome, immagine e descrizione")} on={!!meta.ea} onChange={(v) => M.setGroupMeta(g.id, (m) => ({ ...m, ea: v }))} />
              </>
            )}
            <div className="list-label" />
            <Row icon="logout" title={t("Esci dal gruppo")} danger onClick={() => ui.confirm({ title: t("Uscire dal gruppo?"), text: t("La chat sparisce da questo dispositivo."), ok: t("Esci"), danger: true }).then((ok) => ok && (M.leaveGroup(g.id), nav.home()))} />
            {g.admin === me && (
              <Row icon="trash" title={t("Elimina il gruppo per tutti")} danger onClick={() => ui.confirm({ title: t("Eliminare il gruppo per tutti?"), text: t("Il gruppo e i suoi messaggi spariscono per tutti i membri."), ok: t("Elimina"), danger: true }).then((ok) => ok && (M.deleteGroup(g.id), nav.home()))} />
            )}
            <p className="muted small pad">{t("Creato il {0}", dateShort(g.createdAt))}</p>
          </>
        )}

        {f && (
          <>
            <div className="list-label" />
            {f.st === FriendStatus.FRIEND && (
              <Row icon="trash" title={t("Rimuovi dagli amici")} danger onClick={() => ui.confirm({ title: t("Rimuovere {0} dagli amici?", f.n), ok: t("Rimuovi"), danger: true }).then((ok) => ok && (M.removeFriend(f.pk), nav.home()))} />
            )}
          </>
        )}
      </div>
      {edit && g && <EditGroup g={g} onClose={() => setEdit(false)} />}
      {adding && g && (
        <FriendPicker title={t("Aggiungi membri")} exclude={memberList(g)} onClose={() => setAdding(false)} onPick={(pks) => (M.addToGroup(g.id, pks), setAdding(false))} cta={t("Aggiungi")} />
      )}
    </div>
  );
}

function EditGroup({ g, onClose }) {
  const meta = metaOf(g.id);
  const [name, setName] = useState(g.name);
  const [emoji, setEmoji] = useState(g.emoji);
  const [desc, setDesc] = useState(meta.ds || "");
  const [pick, setPick] = useState(false);
  return (
    <Modal onClose={onClose} title={t("Modifica il gruppo")} small>
      <div className="form pad">
        <div className="form-row">
          <button type="button" className="emoji-btn" onClick={() => setPick(true)}>{emoji}</button>
          <label className="field grow">
            <span>{t("Nome del gruppo")}</span>
            <input value={name} onChange={(e) => setName(e.target.value)} maxLength={60} />
          </label>
        </div>
        <label className="field">
          <span>{t("Descrizione")}</span>
          <textarea value={desc} onChange={(e) => setDesc(e.target.value)} maxLength={500} rows={3} />
        </label>
        <button className="btn big" disabled={!name.trim()} onClick={() => (M.editGroup(g.id, name, emoji, desc), onClose())}>{t("Salva")}</button>
      </div>
      {pick && (
        <Modal onClose={() => setPick(false)} title={t("Scegli un'emoji")} small>
          <EmojiPicker onPick={(x) => (setEmoji(x), setPick(false))} />
        </Modal>
      )}
    </Modal>
  );
}
