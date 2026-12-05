import { useMemo, useState } from "react";
import { Icon } from "./icons.jsx";
import { Avatar, chatStamp, Empty, Modal, useUi, EmojiPicker } from "./common.jsx";
import { S, conversations, FriendStatus, convSetting } from "../core/store.js";
import { t } from "../core/i18n.js";
import { useNav } from "./Shell.jsx";
import { convTitle, convEmoji, isGroup, typingText, isOnline, personName } from "./conv.js";
import * as M from "../core/messenger.js";
import { strip } from "../core/rich.js";

export function ChatList() {
  const nav = useNav();
  const ui = useUi();
  const [q, setQ] = useState("");
  const [picker, setPicker] = useState(null); // "chat" | "group"
  const list = conversations();
  const query = q.trim().toLowerCase();
  const shown = useMemo(() => {
    if (!query) return list;
    return list.filter((c) => convTitle(c.conv).toLowerCase().includes(query));
  }, [list, query]);
  const found = useMemo(() => {
    if (query.length < 2) return [];
    const out = [];
    for (const m of S.messages.values()) {
      if (m.kind === "system" || m.kind === "deleted" || !m.text) continue;
      if (strip(m.text).toLowerCase().includes(query)) out.push(m);
    }
    return out.sort((a, b) => b.ts - a.ts).slice(0, 40);
  }, [query, S.messages.size]);

  return (
    <div className="list">
      <header className="list-head">
        <h1>{t("Chat")}</h1>
        <button
          className="icon-btn"
          aria-label={t("Nuova chat")}
          onClick={(e) =>
            ui.menu({
              x: e.clientX,
              y: e.clientY,
              items: [
                { icon: "chat", label: t("Nuova chat"), onClick: () => setPicker("chat") },
                { icon: "people", label: t("Nuovo gruppo"), onClick: () => setPicker("group") },
              ],
            })
          }
        >
          <Icon name="plus" />
        </button>
      </header>
      <div className="search">
        <Icon name="search" size={18} />
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder={t("Cerca")} />
        {q && <button className="icon-btn sm" onClick={() => setQ("")} aria-label={t("Chiudi")}><Icon name="close" size={16} /></button>}
      </div>
      <div className="list-body">
        {shown.map((c) => <ConvRow key={c.conv} c={c} on={nav.conv === c.conv} onClick={() => nav.open(c.conv)} />)}
        {found.length > 0 && <div className="list-label">{t("Messaggi")}</div>}
        {found.map((m) => (
          <button key={m.id} className="conv" onClick={() => nav.open(m.conv)}>
            <Avatar emoji={convEmoji(m.conv)} size={40} />
            <span className="conv-main">
              <span className="conv-top"><b>{convTitle(m.conv)}</b><time>{chatStamp(m.ts)}</time></span>
              <span className="conv-sub">{strip(m.text)}</span>
            </span>
          </button>
        ))}
        {!shown.length && !found.length && (
          query ? <Empty icon="search" title={t("Nessun risultato")} /> : (
            <Empty icon="chat" title={t("Ancora nessuna chat")} text={t("Aggiungi un amico o crea un gruppo per iniziare.")}>
              <button className="btn" onClick={() => nav.setTab("friends")}><Icon name="user_plus" size={18} /> {t("Aggiungi un amico")}</button>
            </Empty>
          )
        )}
      </div>
      {picker === "chat" && <FriendPicker title={t("Nuova chat")} onClose={() => setPicker(null)} onPick={(pks) => (setPicker(null), nav.open(pks[0]))} single />}
      {picker === "group" && <NewGroup onClose={() => setPicker(null)} onDone={(gid) => (setPicker(null), nav.open("g:" + gid))} />}
    </div>
  );
}

function ConvRow({ c, on, onClick }) {
  const conv = c.conv;
  const set = convSetting(conv);
  const typing = typingText(conv);
  const last = c.last;
  let sub = "";
  if (typing) sub = typing;
  else if (last) {
    const pre = last.kind === "system" ? "" : last.out ? t("Tu") + ": " : isGroup(conv) ? personName(last.sender) + ": " : "";
    sub = pre + M.previewText(last);
  } else if (isGroup(conv)) sub = t("Nuovo gruppo");
  const draft = set.draft;
  return (
    <button className={"conv" + (on ? " on" : "")} onClick={onClick}>
      <Avatar emoji={convEmoji(conv)} size={48} online={!isGroup(conv) && isOnline(conv)} />
      <span className="conv-main">
        <span className="conv-top">
          <b>{convTitle(conv)}</b>
          <time className={c.unread ? "hot" : ""}>{chatStamp(last?.ts || 0)}</time>
        </span>
        <span className="conv-sub">
          {draft && !typing ? <><em className="draft">{t("Bozza")}:</em> {draft}</> : <span className={typing ? "typing" : ""}>{sub}</span>}
          <span className="conv-flags">
            {set.ttl > 0 && <Icon name="timer" size={15} />}
            {set.muted && <Icon name="belloff" size={15} />}
            {set.mention && <span className="mention">@</span>}
            {c.unread > 0 && <span className={"badge" + (set.muted ? " dim" : "")}>{c.unread}</span>}
          </span>
        </span>
      </span>
    </button>
  );
}

/** choose one or more friends */
export function FriendPicker({ title, onClose, onPick, single, exclude = [], cta }) {
  const [q, setQ] = useState("");
  const [sel, setSel] = useState([]);
  const friends = [...S.friends.values()]
    .filter((f) => f.st === FriendStatus.FRIEND && !exclude.includes(f.pk))
    .filter((f) => !q || f.n.toLowerCase().includes(q.toLowerCase()) || f.u.includes(q.toLowerCase()))
    .sort((a, b) => a.n.localeCompare(b.n));
  const toggle = (pk) => (single ? onPick([pk]) : setSel((s) => (s.includes(pk) ? s.filter((x) => x !== pk) : [...s, pk])));
  return (
    <Modal onClose={onClose} title={title}>
      <div className="search in-modal">
        <Icon name="search" size={18} />
        <input value={q} onChange={(e) => setQ(e.target.value)} placeholder={t("Cerca")} autoFocus />
      </div>
      <div className="pick-list">
        {friends.map((f) => (
          <button key={f.pk} className={"conv" + (sel.includes(f.pk) ? " on" : "")} onClick={() => toggle(f.pk)}>
            <Avatar emoji={f.e} size={40} />
            <span className="conv-main">
              <span className="conv-top"><b>{f.n}</b></span>
              <span className="conv-sub">@{f.u}</span>
            </span>
            {!single && <span className={"tick-box" + (sel.includes(f.pk) ? " on" : "")}><Icon name="check" size={16} stroke={2.4} /></span>}
          </button>
        ))}
        {!friends.length && <Empty icon="people" title={t("Nessun amico")} text={t("Aggiungi un amico dalla scheda Amici.")} />}
      </div>
      {!single && (
        <div className="modal-foot">
          <button className="btn" disabled={!sel.length} onClick={() => onPick(sel)}>{cta || t("Fatto")}{sel.length ? ` (${sel.length})` : ""}</button>
        </div>
      )}
    </Modal>
  );
}

function NewGroup({ onClose, onDone }) {
  const [step, setStep] = useState(0);
  const [members, setMembers] = useState([]);
  const [name, setName] = useState("");
  const [emoji, setEmoji] = useState("💬");
  const [desc, setDesc] = useState("");
  const [pick, setPick] = useState(false);
  if (step === 0)
    return <FriendPicker title={t("Nuovo gruppo")} onClose={onClose} onPick={(pks) => (setMembers(pks), setStep(1))} cta={t("Avanti")} />;
  return (
    <Modal onClose={onClose} title={t("Nuovo gruppo")} small>
      <div className="form pad">
        <div className="form-row">
          <button type="button" className="emoji-btn" onClick={() => setPick(true)}>{emoji}</button>
          <label className="field grow">
            <span>{t("Nome del gruppo")}</span>
            <input value={name} onChange={(e) => setName(e.target.value)} maxLength={60} autoFocus />
          </label>
        </div>
        <label className="field">
          <span>{t("Descrizione")} <em>({t("facoltativa")})</em></span>
          <input value={desc} onChange={(e) => setDesc(e.target.value)} maxLength={500} />
        </label>
        <p className="muted small">{t("{0} membri", members.length + 1)}</p>
        <button className="btn big" disabled={!name.trim()} onClick={() => onDone(M.createGroup(name, emoji, members, desc))}>{t("Crea il gruppo")}</button>
      </div>
      {pick && (
        <Modal onClose={() => setPick(false)} title={t("Scegli un'emoji")} small>
          <EmojiPicker onPick={(x) => (setEmoji(x), setPick(false))} />
        </Modal>
      )}
    </Modal>
  );
}
