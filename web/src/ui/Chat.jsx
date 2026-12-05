import { useEffect, useLayoutEffect, useMemo, useRef, useState, useCallback } from "react";
import { Icon, Ticks } from "./icons.jsx";
import { Avatar, timeOf, dayHeader, sameDay, ago, duration, Empty, Modal, useUi, EmojiPicker, copyText, Spinner } from "./common.jsx";
import { S, useStore, convMessages, convSetting, setConv, mediaUrl, MsgStatus, FriendStatus, memberList, isAdmin, metaOf, getMsg } from "../core/store.js";
import { t } from "../core/i18n.js";
import { useNav } from "./Shell.jsx";
import { convTitle, convEmoji, isGroup, groupOf, typingText, isOnline, personName, personEmoji } from "./conv.js";
import * as M from "../core/messenger.js";
import { pieces, strip } from "../core/rich.js";
import { humanSize, b64decode } from "../core/util.js";
import { VoiceRecorder, MAX_FILE } from "../core/media.js";
import { FriendPicker } from "./ChatList.jsx";

const PAGE = 120;

export function ChatView({ conv, thread }) {
  useStore();
  const nav = useNav();
  const ui = useUi();
  const all = convMessages(conv);
  const set = convSetting(conv);
  const group = groupOf(conv);
  const friend = !isGroup(conv) ? S.friends.get(conv) : null;
  const [limit, setLimit] = useState(PAGE);
  const [reply, setReply] = useState(null);
  const [editing, setEditing] = useState(null);
  const [viewer, setViewer] = useState(null);
  const [drop, setDrop] = useState(false);
  const [pending, setPending] = useState(null); // files waiting for a caption
  const scroller = useRef(null);
  const atBottom = useRef(true);
  const firstUnread = useRef(null);

  const threadParent = thread ? getMsg(thread) : null;
  const msgs = useMemo(() => {
    if (thread) return all.filter((m) => m.ex?.th === thread);
    return all.filter((m) => !m.ex?.th);
  }, [all, thread]);
  const threads = useMemo(() => {
    const by = {};
    for (const m of all) if (m.ex?.th) (by[m.ex.th] = by[m.ex.th] || []).push(m.ts);
    return by;
  }, [all]);
  const shown = msgs.slice(Math.max(0, msgs.length - limit));

  if (firstUnread.current === null) {
    const u = msgs.find((m) => !m.out && m.status < MsgStatus.READ && m.kind !== "system");
    firstUnread.current = u ? u.id : "";
  }

  // stay at the bottom when new messages arrive (unless reading older ones)
  useLayoutEffect(() => {
    const el = scroller.current;
    if (!el) return;
    if (atBottom.current) el.scrollTop = el.scrollHeight;
  });
  useEffect(() => {
    const el = scroller.current;
    if (!el) return;
    const u = firstUnread.current && el.querySelector(`[data-id="${firstUnread.current}"]`);
    if (u) {
      u.scrollIntoView({ block: "center" });
      atBottom.current = false;
    } else el.scrollTop = el.scrollHeight;
  }, []);
  const onScroll = () => {
    const el = scroller.current;
    atBottom.current = el.scrollHeight - el.scrollTop - el.clientHeight < 80;
    if (el.scrollTop < 200 && limit < msgs.length) {
      const h = el.scrollHeight;
      setLimit((l) => l + PAGE);
      requestAnimationFrame(() => (el.scrollTop += el.scrollHeight - h));
    }
  };
  const jump = (id) => {
    const i = msgs.findIndex((m) => m.id === id);
    if (i < 0) return;
    if (msgs.length - i > limit) setLimit(msgs.length - i + 10);
    requestAnimationFrame(() => {
      const el = scroller.current?.querySelector(`[data-id="${id}"]`);
      if (!el) return;
      el.scrollIntoView({ block: "center", behavior: "smooth" });
      el.classList.add("flash");
      setTimeout(() => el.classList.remove("flash"), 1400);
    });
  };

  const canWrite = !group || !metaOf(group.id).sa || isAdmin(group, M.myPub());
  const blocked = !group && friend?.st !== FriendStatus.FRIEND;

  const sub = thread
    ? convTitle(conv)
    : typingText(conv) ||
      (group ? t("{0} membri", memberList(group).length) : isOnline(conv) ? t("online") : friend?.ls ? t("ultimo accesso {0}", ago(friend.ls)) : "@" + (friend?.u || ""));

  const pin = !thread && set.pin ? getMsg(set.pin) : null;
  const openPoll = useCallback(() => !thread && setViewer({ poll: true }), [thread]);
  usePollEvent(openPoll);

  const onFiles = (files, asDocs) => {
    const list = [...files].filter(Boolean);
    if (!list.length) return;
    const isMedia = (f) => !asDocs && /^image\/|^video\//.test(f.type);
    const media = list.filter(isMedia);
    const docs = list.filter((f) => !isMedia(f));
    for (const f of docs) {
      if (f.size > MAX_FILE) ui.toast(t("Il file è troppo grande: al massimo 8 MB"));
      else M.sendFile(conv, f);
    }
    if (media.length) setPending(media);
  };

  const menuFor = (m, e) => {
    if (m.kind === "system") return;
    const mine = m.out;
    const k = M.myPub();
    const items = [];
    const live = m.kind !== "deleted";
    if (live && canWrite && !blocked) items.push({ icon: "reply", label: t("Rispondi"), onClick: () => (setEditing(null), setReply(m)) });
    if (live && !thread && isGroup(conv) && canWrite) items.push({ icon: "thread", label: t("Rispondi nel thread"), onClick: () => nav.openThread(m.id) });
    if (live && m.text && m.kind !== "poll") items.push({ icon: "copy", label: t("Copia"), onClick: () => copyText(strip(m.text)) && ui.toast(t("Copiato")) });
    if (live && mine && m.kind === "text") items.push({ icon: "edit", label: t("Modifica"), onClick: () => (setReply(null), setEditing(m)) });
    if (live && ["text", "photo", "voice", "file", "video", "sticker", "poll", "loc"].includes(m.kind) && !m.ex?.once)
      items.push({ icon: "forward", label: t("Inoltra"), onClick: () => setViewer({ forward: m }) });
    if (live && !thread) items.push(set.pin === m.id ? { icon: "pin", label: t("Sblocca"), onClick: () => M.pin(conv, null) } : { icon: "pin", label: t("Fissa in alto"), onClick: () => M.pin(conv, m.id) });
    if (mine && isGroup(conv) && live) items.push({ icon: "info", label: t("Info"), onClick: () => setViewer({ info: m }) });
    if (mine && live && m.kind !== "call") items.push({ icon: "trash", label: t("Elimina per tutti"), danger: true, onClick: () => ui.confirm({ title: t("Eliminare per tutti?"), ok: t("Elimina"), danger: true }).then((ok) => ok && M.deleteForEveryone(m)) });
    else if (!mine && live && isGroup(conv) && isAdmin(group, k)) items.push({ icon: "trash", label: t("Elimina per tutti"), danger: true, onClick: () => M.deleteForEveryone(m) });
    items.push({ icon: "trash", label: t("Elimina per me"), danger: true, onClick: () => M.deleteForMe(m) });
    const quick = group ? (metaOf(group.id).rx?.length ? metaOf(group.id).rx : M.QUICK_REACTIONS) : M.QUICK_REACTIONS;
    const mineR = S.reactions.get(m.id)?.[k];
    ui.menu({
      x: e?.clientX,
      y: e?.clientY,
      items,
      top: live && !blocked ? (
        <div className="react-row">
          {quick.map((x) => (
            <button key={x} className={mineR === x ? "on" : ""} onClick={() => (ui.closeMenu(), M.react(m, x))}>{x}</button>
          ))}
        </div>
      ) : null,
    });
  };

  return (
    <div
      className="chat"
      onDragOver={(e) => {
        if ([...e.dataTransfer.types].includes("Files")) {
          e.preventDefault();
          setDrop(true);
        }
      }}
      onDragLeave={(e) => e.currentTarget === e.target && setDrop(false)}
      onDrop={(e) => {
        e.preventDefault();
        setDrop(false);
        if (canWrite && !blocked) onFiles(e.dataTransfer.files);
      }}
    >
      <header className="chat-head">
        {(!nav.wide || thread) && (
          <button className="icon-btn" onClick={nav.back} aria-label={t("Indietro")}><Icon name={thread && nav.wide ? "close" : "back"} /></button>
        )}
        <button className="chat-who" onClick={() => !thread && nav.showInfo()}>
          {!thread && <Avatar emoji={convEmoji(conv)} size={40} online={!group && isOnline(conv)} />}
          <span className="chat-who-text">
            <b>{thread ? t("Thread") : convTitle(conv)}{!group && friend?.v ? <Icon name="shield" size={15} className="verified" /> : null}</b>
            <span className={typingText(conv) && !thread ? "typing" : ""}>{sub}</span>
          </span>
        </button>
        {!thread && set.ttl > 0 && <span className="head-chip" title={t("Messaggi effimeri")}><Icon name="timer" size={16} /> {M.ttlLabel(set.ttl)}</span>}
        {!thread && <button className="icon-btn" onClick={nav.showInfo} aria-label={t("Info")}><Icon name="info" /></button>}
      </header>
      {pin && (
        <div className="pinbar" onClick={() => jump(pin.id)}>
          <Icon name="pin" size={18} />
          <span><b>{t("Messaggio fissato")}</b>{M.previewText(pin)}</span>
          <button className="icon-btn sm" onClick={(e) => (e.stopPropagation(), M.pin(conv, null))} aria-label={t("Sblocca")}><Icon name="close" size={16} /></button>
        </div>
      )}
      <div className="msgs" ref={scroller} onScroll={onScroll}>
        {threadParent && (
          <div className="thread-root">
            <Bubble m={threadParent} conv={conv} showName onMenu={() => {}} onViewer={setViewer} onJump={() => {}} />
            <div className="thread-count">{msgs.length === 1 ? t("1 risposta") : t("{0} risposte", msgs.length)}</div>
          </div>
        )}
        {limit < msgs.length && <div className="older"><Spinner size={16} /></div>}
        {shown.map((m, i) => {
          const prev = shown[i - 1];
          const day = !prev || !sameDay(prev.ts, m.ts);
          const showName = isGroup(conv) && !m.out && m.kind !== "system" && (day || !prev || prev.sender !== m.sender || prev.kind === "system");
          return (
            <div key={m.id}>
              {day && <div className="day"><span>{dayHeader(m.ts)}</span></div>}
              {m.id === firstUnread.current && !thread && <div className="unread-line"><span>{t("Messaggi non letti")}</span></div>}
              <Bubble m={m} conv={conv} showName={showName} onMenu={menuFor} onViewer={setViewer} onJump={jump} thread={threads[m.id]} onThread={() => nav.openThread(m.id)} />
            </div>
          );
        })}
        {!msgs.length && !thread && (
          <Empty icon={isGroup(conv) ? "people" : "chat"} title={convTitle(conv)} text={t("I messaggi sono cifrati tra te e chi li riceve.")} />
        )}
      </div>
      {blocked ? (
        <div className="composer-off">{t("Non siete più amici: non puoi scrivere in questa chat.")}</div>
      ) : canWrite ? (
        <Composer
          conv={conv}
          thread={thread}
          reply={reply}
          editing={editing}
          clear={() => (setReply(null), setEditing(null))}
          onFiles={onFiles}
          onSent={() => (atBottom.current = true)}
        />
      ) : (
        <div className="composer-off">{t("Solo gli amministratori possono scrivere in questo gruppo")}</div>
      )}
      {drop && <div className="dropzone"><Icon name="attach" size={34} /><span>{t("Rilascia per inviare")}</span></div>}
      {pending && <SendMedia files={pending} conv={conv} reply={reply} onClose={() => setPending(null)} onSent={() => (setPending(null), setReply(null), (atBottom.current = true))} />}
      {viewer?.photo && <Lightbox m={viewer.photo} onClose={() => setViewer(null)} />}
      {viewer?.forward && (
        <ForwardPicker m={viewer.forward} onClose={() => setViewer(null)} onDone={(n) => (setViewer(null), ui.toast(n === 1 ? t("Inoltrato") : t("Inoltrato in {0} chat", n)))} />
      )}
      {viewer?.info && <MsgInfo m={viewer.info} onClose={() => setViewer(null)} />}
      {viewer?.poll && <PollCreator conv={conv} onClose={() => setViewer(null)} />}
    </div>
  );
}

// ================================================================== a message

function useLongPress(cb) {
  const timer = useRef(0);
  const start = useRef(null);
  return {
    onPointerDown: (e) => {
      if (e.pointerType === "mouse") return;
      start.current = [e.clientX, e.clientY];
      clearTimeout(timer.current);
      timer.current = setTimeout(() => {
        navigator.vibrate?.(12);
        cb(e);
      }, 430);
    },
    onPointerMove: (e) => {
      if (start.current && Math.hypot(e.clientX - start.current[0], e.clientY - start.current[1]) > 10) clearTimeout(timer.current);
    },
    onPointerUp: () => clearTimeout(timer.current),
    onPointerCancel: () => clearTimeout(timer.current),
  };
}

function Bubble({ m, conv, showName, onMenu, onViewer, onJump, thread, onThread }) {
  const lp = useLongPress((e) => onMenu(m, { clientX: e.clientX, clientY: e.clientY }));
  if (m.kind === "system") return <div className="sys" data-id={m.id}><span>{m.text}</span></div>;
  if (m.kind === "call") return <div className="sys" data-id={m.id}><span>📞 {m.text} · {timeOf(m.ts)}</span></div>;
  const ex = m.ex || {};
  const reactions = S.reactions.get(m.id) || {};
  const counts = {};
  Object.values(reactions).forEach((e) => e && (counts[e] = (counts[e] || 0) + 1));
  const mineR = reactions[M.myPub()];
  const bare = m.kind === "sticker" || (m.kind === "text" && /^\p{Extended_Pictographic}{1,3}$/u.test(m.text.replace(/\s|️|‍/g, "")) && !ex.re);
  const media = ["photo", "video"].includes(m.kind) && !ex.once;
  return (
    <div className={"msg" + (m.out ? " out" : " in")} data-id={m.id}>
      {isGroup(conv) && !m.out && (showName ? <Avatar emoji={personEmoji(m.sender)} size={30} /> : <span className="av-space" />)}
      <div className="msg-col">
        <div
          className={"bubble k-" + m.kind + (bare ? " bare" : "") + (media ? " media" : "")}
          style={media ? { maxWidth: ((ex.w || 4) >= (ex.h || 3) ? 320 : 240) + 8 } : undefined}
          onContextMenu={(e) => (e.preventDefault(), onMenu(m, e))}
          {...lp}
        >
          {showName && <div className="who">{personName(m.sender)}</div>}
          {ex.fw && <div className="fw"><Icon name="forward" size={14} /> {t("Inoltrato")}</div>}
          {ex.story && <StoryRef s={ex.story} react={ex.react} />}
          {ex.re && (
            <button className="quote" onClick={() => onJump(ex.re.id)}>
              <b>{ex.re.s === M.myPub() ? t("Tu") : personName(ex.re.s)}</b>
              <span>{ex.re.x}</span>
            </button>
          )}
          {ex.tt && <div className="post-title">{ex.tt}</div>}
          <Body m={m} onViewer={onViewer} />
          <span className="meta">
            {m.exp > 0 && <Icon name="timer" size={12} />}
            {m.edited && <em>{t("modificato")}</em>}
            <time>{timeOf(m.ts)}</time>
            {m.out && conv !== "self" && <Ticks status={m.status} />}
          </span>
          <button className="more" onClick={(e) => (e.stopPropagation(), onMenu(m, e))} aria-label={t("Altro")}><Icon name="more" size={18} /></button>
        </div>
        {Object.keys(counts).length > 0 && (
          <div className="reacts">
            {Object.entries(counts).map(([e, n]) => (
              <button key={e} className={mineR === e ? "on" : ""} onClick={() => M.react(m, e)}>{e}{n > 1 && <i>{n}</i>}</button>
            ))}
          </div>
        )}
        {thread && thread.length > 0 && (
          <button className="thread-chip" onClick={onThread}>
            <Icon name="thread" size={15} /> {thread.length === 1 ? t("1 risposta") : t("{0} risposte", thread.length)}
          </button>
        )}
      </div>
    </div>
  );
}

function RichText({ text }) {
  const [shown, setShown] = useState(false);
  const ps = useMemo(() => pieces(text), [text]);
  return (
    <span className="rich">
      {ps.map((p, i) => {
        let el = p.text;
        if (p.link) el = <a href={p.link} target="_blank" rel="noopener noreferrer" onClick={(e) => e.stopPropagation()}>{el}</a>;
        if (p.c) el = <code>{el}</code>;
        if (p.b) el = <b>{el}</b>;
        if (p.i) el = <i>{el}</i>;
        if (p.s) el = <s>{el}</s>;
        if (p.p) el = <span className={"spoiler" + (shown ? " shown" : "")} onClick={(e) => (e.stopPropagation(), setShown(true))}>{el}</span>;
        return <span key={i}>{el}</span>;
      })}
    </span>
  );
}

function Progress({ m }) {
  if (m.progress >= 1) return null;
  const p = Math.max(0.04, m.progress);
  const r = 16;
  const c = 2 * Math.PI * r;
  return (
    <span className="ring">
      <svg width="44" height="44" viewBox="0 0 44 44">
        <circle cx="22" cy="22" r={r} fill="none" stroke="currentColor" strokeOpacity=".25" strokeWidth="3" />
        <circle cx="22" cy="22" r={r} fill="none" stroke="currentColor" strokeWidth="3" strokeDasharray={c} strokeDashoffset={c * (1 - p)} transform="rotate(-90 22 22)" strokeLinecap="round" />
      </svg>
    </span>
  );
}

function Unavailable({ label }) {
  return <div className="unavail">{label || t("Disponibile sul telefono")}</div>;
}

function Body({ m, onViewer }) {
  const ex = m.ex || {};
  const url = m.media ? mediaUrl(m.id) : null;
  switch (m.kind) {
    case "text":
    case "scratch":
      return <div className="text"><RichText text={m.text} /></div>;
    case "deleted":
      return <div className="text deleted"><Icon name="trash" size={14} /> {t("Messaggio eliminato")}</div>;
    case "photo": {
      if (ex.once) return <OncePhoto m={m} url={url} onViewer={onViewer} />;
      const w = ex.w || 4;
      const h = ex.h || 3;
      return (
        <>
          <div className="photo" style={{ aspectRatio: `${w} / ${h}`, width: w >= h ? 320 : 240, maxWidth: "100%" }} onClick={() => url && onViewer({ photo: m })}>
            {url ? <img src={url} alt="" /> : m.gone ? <Unavailable /> : null}
            <Progress m={m} />
          </div>
          {m.text && <div className="text caption"><RichText text={m.text} /></div>}
        </>
      );
    }
    case "video": {
      const w = ex.w || 16;
      const h = ex.h || 9;
      return (
        <>
          <div className="photo video" style={{ aspectRatio: `${w} / ${h}`, width: w >= h ? 320 : 240, maxWidth: "100%" }} onClick={() => url && onViewer({ photo: m })}>
            {ex.tb ? <img src={"data:image/jpeg;base64," + ex.tb} alt="" /> : null}
            {m.gone && !url ? <Unavailable /> : m.progress >= 1 ? <span className="play"><Icon name="play" size={26} /></span> : <Progress m={m} />}
            {ex.dur > 0 && <span className="vdur">{duration(ex.dur)}</span>}
          </div>
          {m.text && <div className="text caption"><RichText text={m.text} /></div>}
        </>
      );
    }
    case "sticker":
      return url ? <img className="sticker" src={url} alt={t("Sticker")} /> : m.gone ? <Unavailable /> : <div className="sticker-wait"><Progress m={m} /></div>;
    case "voice":
      return <Voice m={m} url={url} />;
    case "file":
      return (
        <div className="file">
          <span className="file-ic"><Icon name="file" size={26} /><i>{(ex.name || "").split(".").pop()?.slice(0, 4)}</i></span>
          <span className="file-text">
            <b>{ex.name || t("File")}</b>
            <span>{humanSize(ex.size || 0)}{m.progress < 1 ? " · " + Math.round(m.progress * 100) + "%" : ""}</span>
          </span>
          {url ? (
            <a className="icon-btn" href={url} download={ex.name || "file"} aria-label={t("Scarica")} onClick={(e) => e.stopPropagation()}><Icon name="download" /></a>
          ) : m.gone ? <span className="muted small">{t("Sul telefono")}</span> : <Spinner size={18} />}
        </div>
      );
    case "poll":
      return <Poll m={m} />;
    case "loc": {
      const lat = Number(ex.lat);
      const lon = Number(ex.lon);
      return (
        <a className="loc" href={`https://www.openstreetmap.org/?mlat=${lat}&mlon=${lon}#map=16/${lat}/${lon}`} target="_blank" rel="noopener noreferrer">
          <span className="loc-map"><Icon name="location" size={30} /></span>
          <span className="loc-text"><b>{t("Posizione")}</b><span>{lat.toFixed(5)}, {lon.toFixed(5)}</span><em>{t("Apri la mappa")}</em></span>
        </a>
      );
    }
    case "event": {
      const st = Number(ex.start) || 0;
      return (
        <div className="event">
          <span className="event-e">{ex.emoji || "📅"}</span>
          <span><b>{ex.title || m.text}</b><span>{st ? (ex.allDay ? dayHeader(st) : dayHeader(st) + " · " + timeOf(st)) : ""}</span></span>
        </div>
      );
    }
    case "nudge":
      return <div className="text nudge">📳 {m.out ? t("Hai mandato un trillo") : t("Trillo!")}</div>;
    case "dice":
      return <div className="text big-e">{M.previewText(m)}</div>;
    default:
      return (
        <div className="text other">
          {M.previewText(m)}
          <div className="muted small">{t("Si apre sul telefono")}</div>
        </div>
      );
  }
}

function StoryRef({ s, react }) {
  return (
    <div className="story-ref">
      {s.th && <img src={"data:image/jpeg;base64," + s.th} alt="" />}
      <span>{react ? t("Ha reagito alla storia") : t("Risposta alla storia")}{s.x ? " · " + s.x : ""}</span>
    </div>
  );
}

function OncePhoto({ m, url, onViewer }) {
  const by = m.ex?.ob || [];
  if (m.out)
    return <div className="once"><Icon name="once" size={22} /> <span>{t("Foto a vista unica")}{by.length ? " · " + t("Aperta") : ""}</span></div>;
  const opened = by.includes(M.myPub()) || m.gone;
  if (opened) return <div className="once dim"><Icon name="once" size={22} /> <span>{t("Aperta")}</span></div>;
  return (
    <button className="once" disabled={!url} onClick={() => onViewer({ photo: m, once: true })}>
      <Icon name="once" size={22} /> <span>{url ? t("Tocca per vedere la foto") : t("Foto a vista unica") + " · " + Math.round(m.progress * 100) + "%"}</span>
    </button>
  );
}

// ------------------------------------------------------------------ voice

let playing = null;
function Voice({ m, url }) {
  const [state, setState] = useState({ on: false, pos: 0 });
  const audio = useRef(null);
  const dur = m.ex?.dur || 0;
  useEffect(() => () => audio.current?.pause(), []);
  const toggle = () => {
    if (!url) return;
    if (!audio.current) {
      const a = new Audio(url);
      a.ontimeupdate = () => setState((s) => ({ ...s, pos: a.currentTime * 1000 }));
      a.onended = () => setState({ on: false, pos: 0 });
      a.onpause = () => setState((s) => ({ ...s, on: false }));
      a.onplay = () => setState((s) => ({ ...s, on: true }));
      audio.current = a;
    }
    const a = audio.current;
    if (a.paused) {
      if (playing && playing !== a) playing.pause();
      playing = a;
      a.play().catch(() => {});
    } else a.pause();
  };
  // a waveform made from the id: the same shape every time
  const bars = useMemo(() => {
    let h = 0;
    for (const c of m.id) h = (h * 31 + c.charCodeAt(0)) >>> 0;
    return Array.from({ length: 28 }, (_, i) => {
      h = (h * 1103515245 + 12345) >>> 0;
      return 0.25 + ((h >>> 16) % 100) / 133 + 0.15 * Math.sin(i / 2.5);
    });
  }, [m.id]);
  const frac = dur ? Math.min(1, state.pos / dur) : 0;
  return (
    <div className="voice">
      <button className="voice-btn" onClick={toggle} disabled={!url} aria-label={state.on ? t("Pausa") : t("Ascolta")}>
        {url ? <Icon name={state.on ? "pause" : "play"} size={20} /> : m.gone ? <Icon name="mic" size={18} /> : <Spinner size={18} />}
      </button>
      <span className="wave">
        {bars.map((b, i) => <i key={i} className={i / bars.length < frac ? "on" : ""} style={{ height: Math.round(Math.min(1, b) * 26) + "px" }} />)}
      </span>
      <span className="voice-time">{duration(state.on || state.pos ? state.pos : dur)}</span>
    </div>
  );
}

// ------------------------------------------------------------------ polls

function Poll({ m }) {
  const ex = m.ex || {};
  const opts = Array.isArray(ex.o) ? ex.o : [];
  const votes = S.votes.get(m.id) || {};
  const mine = votes[M.myPub()] || [];
  const counts = opts.map((_, i) => Object.values(votes).filter((v) => v.includes(i)).length);
  const voters = Object.values(votes).filter((v) => v.length).length;
  const pick = (i) => {
    let next;
    if (ex.m) next = mine.includes(i) ? mine.filter((x) => x !== i) : [...mine, i];
    else next = mine.includes(i) ? [] : [i];
    M.vote(m, next);
  };
  return (
    <div className="poll">
      <div className="poll-q">{ex.q || m.text}</div>
      <div className="poll-kind">{t("Sondaggio")}{ex.m ? " · " + t("più risposte") : ""}</div>
      {opts.map((o, i) => {
        const f = voters ? counts[i] / voters : 0;
        return (
          <button key={i} className={"poll-o" + (mine.includes(i) ? " on" : "")} onClick={() => pick(i)}>
            <span className="poll-bar" style={{ width: f * 100 + "%" }} />
            <span className="poll-check">{mine.includes(i) && <Icon name="check" size={14} stroke={2.6} />}</span>
            <span className="poll-label">{o}</span>
            <span className="poll-n">{counts[i]}</span>
          </button>
        );
      })}
      <div className="poll-foot">{voters === 1 ? t("1 voto") : t("{0} voti", voters)}</div>
    </div>
  );
}

function PollCreator({ conv, onClose }) {
  const [q, setQ] = useState("");
  const [opts, setOpts] = useState(["", ""]);
  const [multi, setMulti] = useState(false);
  const ok = q.trim() && opts.filter((o) => o.trim()).length >= 2;
  return (
    <Modal onClose={onClose} title={t("Sondaggio")} small>
      <div className="form pad">
        <label className="field">
          <span>{t("Domanda")}</span>
          <input value={q} onChange={(e) => setQ(e.target.value)} maxLength={200} autoFocus />
        </label>
        {opts.map((o, i) => (
          <label className="field" key={i}>
            <span>{t("Opzione {0}", i + 1)}</span>
            <input
              value={o}
              maxLength={80}
              onChange={(e) => {
                const n = [...opts];
                n[i] = e.target.value;
                if (i === n.length - 1 && e.target.value && n.length < 10) n.push("");
                setOpts(n);
              }}
            />
          </label>
        ))}
        <label className="check-line">
          <input type="checkbox" checked={multi} onChange={(e) => setMulti(e.target.checked)} /> {t("Più risposte")}
        </label>
        <button className="btn big" disabled={!ok} onClick={() => (M.sendPoll(conv, q, opts, multi), onClose())}>{t("Invia")}</button>
      </div>
    </Modal>
  );
}

// ------------------------------------------------------------------ the composer

function Composer({ conv, thread, reply, editing, clear, onFiles, onSent }) {
  const ui = useUi();
  const set = convSetting(conv);
  const [text, setText] = useState(() => (thread ? "" : set.draft || ""));
  const [emoji, setEmoji] = useState(false);
  const [rec, setRec] = useState(null);
  const [mention, setMention] = useState(null);
  const ta = useRef(null);
  const photoIn = useRef(null);
  const fileIn = useRef(null);
  const onceIn = useRef(null);
  const draftTimer = useRef(0);

  useEffect(() => {
    if (editing) {
      setText(editing.text);
      ta.current?.focus();
    }
  }, [editing]);
  useEffect(() => {
    if (reply) ta.current?.focus();
  }, [reply]);
  useLayoutEffect(() => {
    const el = ta.current;
    if (!el) return;
    el.style.height = "auto";
    el.style.height = Math.min(el.scrollHeight, 180) + "px";
  }, [text]);

  const change = (v) => {
    setText(v);
    if (v && !editing) M.typing(conv);
    if (!thread && !editing) {
      clearTimeout(draftTimer.current);
      draftTimer.current = setTimeout(() => setConv(conv, { draft: v }), 400);
    }
    // @ to name someone in a group
    if (isGroup(conv)) {
      const el = ta.current;
      const upto = v.slice(0, el ? el.selectionStart : v.length);
      const mm = upto.match(/(?:^|\s)@([\p{L}\p{N}_.]*)$/u);
      setMention(mm ? mm[1].toLowerCase() : null);
    }
  };

  const send = () => {
    const tx = text.trim();
    if (!tx) return;
    if (editing) M.editMessage(editing, tx);
    else M.sendText(conv, tx, reply ? M.replyRef(reply) : null, thread || null);
    setText("");
    clearTimeout(draftTimer.current);
    if (!thread) setConv(conv, { draft: "" });
    clear();
    setMention(null);
    onSent?.();
    ta.current?.focus();
  };

  const members = isGroup(conv) && mention !== null
    ? memberList(groupOf(conv)).filter((pk) => pk !== M.myPub()).map((pk) => [pk, personName(pk)]).filter(([, n]) => n.toLowerCase().includes(mention)).slice(0, 6)
    : [];
  const insertMention = (name) => {
    const el = ta.current;
    const pos = el.selectionStart;
    const before = text.slice(0, pos).replace(/@[\p{L}\p{N}_.]*$/u, "@" + name + " ");
    const v = before + text.slice(pos);
    setText(v);
    setMention(null);
    requestAnimationFrame(() => {
      el.focus();
      el.selectionStart = el.selectionEnd = before.length;
    });
  };

  const startRec = async () => {
    if (!VoiceRecorder.supported()) return ui.toast(t("Questo browser non può registrare l'audio"));
    const r = new VoiceRecorder();
    try {
      setRec({ r, level: 0, ms: 0 });
      await r.start((level, ms) => setRec((x) => (x ? { ...x, level, ms } : x)));
    } catch {
      setRec(null);
      ui.toast(t("Non riesco a usare il microfono: controlla i permessi del browser."));
    }
  };
  const stopRec = async (cancel) => {
    const r = rec?.r;
    setRec(null);
    const res = await r?.stop(cancel);
    if (res && res.dur > 600) {
      M.sendVoice(conv, res.blob, res.dur, reply ? M.replyRef(reply) : null);
      clear();
      onSent?.();
    }
  };
  useEffect(() => {
    if (rec && rec.ms > 5 * 60_000) stopRec(false);
  });

  const attach = (e) =>
    ui.menu({
      x: e.clientX,
      y: e.clientY - 260,
      items: [
        { icon: "image", label: t("Foto o video"), onClick: () => photoIn.current.click() },
        { icon: "file", label: t("File"), onClick: () => fileIn.current.click() },
        !isGroup(conv) && { icon: "once", label: t("Foto a vista unica"), onClick: () => onceIn.current.click() },
        { icon: "poll", label: t("Sondaggio"), onClick: () => window.dispatchEvent(new CustomEvent("monolith-poll")) },
        { icon: "location", label: t("Posizione"), onClick: () => shareLocation(conv, ui) },
        { icon: "nudge", label: t("Trillo"), onClick: () => M.sendNudge(conv) },
      ],
    });

  if (rec)
    return (
      <div className="composer rec">
        <button className="icon-btn" onClick={() => stopRec(true)} aria-label={t("Annulla")}><Icon name="trash" /></button>
        <span className="rec-dot" />
        <span className="rec-time">{duration(rec.ms)}</span>
        <span className="rec-level"><i style={{ transform: `scaleX(${Math.min(1, 0.08 + rec.level * 1.6)})` }} /></span>
        <button className="send" onClick={() => stopRec(false)} aria-label={t("Invia")}><Icon name="send" /></button>
      </div>
    );

  return (
    <div className="composer-wrap">
      {(reply || editing) && (
        <div className="composer-bar">
          <Icon name={editing ? "edit" : "reply"} size={18} />
          <span>
            <b>{editing ? t("Modifica il messaggio") : t("Rispondi a {0}", reply.out ? t("te") : personName(reply.sender))}</b>
            {M.previewText(editing || reply)}
          </span>
          <button className="icon-btn sm" onClick={() => (clear(), editing && setText(""))} aria-label={t("Chiudi")}><Icon name="close" size={16} /></button>
        </div>
      )}
      {members.length > 0 && (
        <div className="mentions">
          {members.map(([pk, n]) => (
            <button key={pk} onMouseDown={(e) => (e.preventDefault(), insertMention(n))}><Avatar emoji={personEmoji(pk)} size={26} /> {n}</button>
          ))}
        </div>
      )}
      {emoji && (
        <div className="emoji-pop">
          <EmojiPicker compact onPick={(e) => change(text + e)} />
        </div>
      )}
      <div className="composer">
        {!editing && <button className="icon-btn" onClick={attach} aria-label={t("Allega")}><Icon name="attach" /></button>}
        <button className={"icon-btn" + (emoji ? " on" : "")} onClick={() => setEmoji((x) => !x)} aria-label={t("Emoji")}><Icon name="smile" /></button>
        <textarea
          ref={ta}
          rows={1}
          value={text}
          placeholder={thread ? t("Rispondi nel thread") : t("Messaggio")}
          onChange={(e) => change(e.target.value)}
          onKeyDown={(e) => {
            if (e.key === "Enter" && !e.shiftKey && !e.nativeEvent.isComposing && !window.matchMedia("(pointer: coarse)").matches) {
              e.preventDefault();
              if (members.length) insertMention(members[0][1]);
              else send();
            }
            if (e.key === "Escape") (clear(), setEmoji(false));
          }}
          onPaste={(e) => {
            const files = [...(e.clipboardData?.files || [])];
            if (files.length) {
              e.preventDefault();
              onFiles(files);
            }
          }}
          onFocus={() => setEmoji(false)}
        />
        {text.trim() || editing ? (
          <button className="send" onClick={send} aria-label={t("Invia")}><Icon name={editing ? "check" : "send"} /></button>
        ) : (
          <button className="send" onClick={startRec} aria-label={t("Messaggio vocale")}><Icon name="mic" /></button>
        )}
      </div>
      <input ref={photoIn} type="file" accept="image/*,video/*" multiple hidden onChange={(e) => (onFiles(e.target.files), (e.target.value = ""))} />
      <input ref={fileIn} type="file" multiple hidden onChange={(e) => (onFiles([...e.target.files], true), (e.target.value = ""))} />
      <input
        ref={onceIn}
        type="file"
        accept="image/*"
        hidden
        onChange={(e) => {
          const f = e.target.files[0];
          e.target.value = "";
          if (f) M.sendPhoto(conv, f, "", null, true);
        }}
      />
    </div>
  );
}

function shareLocation(conv, ui) {
  if (!navigator.geolocation) return ui.toast(t("Posizione non disponibile"));
  ui.toast(t("Cerco la posizione…"));
  navigator.geolocation.getCurrentPosition(
    (p) => M.sendLocationPin(conv, p.coords.latitude, p.coords.longitude),
    () => ui.toast(t("Non riesco a leggere la posizione: controlla i permessi del browser.")),
    { enableHighAccuracy: true, timeout: 15000 },
  );
}

// ------------------------------------------------------------------ photos before sending

function SendMedia({ files, conv, reply, onClose, onSent }) {
  const ui = useUi();
  const [caption, setCaption] = useState("");
  const [busy, setBusy] = useState(false);
  const urls = useMemo(() => files.map((f) => URL.createObjectURL(f)), [files]);
  useEffect(() => () => urls.forEach((u) => URL.revokeObjectURL(u)), [urls]);
  const send = async () => {
    setBusy(true);
    let i = 0;
    for (const f of files) {
      const cap = i++ === 0 ? caption : "";
      if (f.type.startsWith("video/")) {
        const ok = await M.sendVideo(conv, f, cap);
        if (!ok) ui.toast(t("Il video è troppo grande: al massimo 8 MB"));
      } else await M.sendPhoto(conv, f, cap, i === 1 && reply ? M.replyRef(reply) : null, false);
    }
    onSent();
  };
  return (
    <Modal onClose={onClose} title={files.length === 1 ? (files[0].type.startsWith("video/") ? t("Video") : t("Foto")) : t("{0} elementi", files.length)}>
      <div className="send-media">
        {files.map((f, i) => (f.type.startsWith("video/") ? <video key={i} src={urls[i]} controls playsInline /> : <img key={i} src={urls[i]} alt="" />))}
      </div>
      <div className="modal-foot row-foot">
        <input className="caption-in" value={caption} onChange={(e) => setCaption(e.target.value)} placeholder={t("Aggiungi una didascalia")} onKeyDown={(e) => e.key === "Enter" && !busy && send()} autoFocus />
        <button className="send" onClick={send} disabled={busy} aria-label={t("Invia")}>{busy ? <Spinner size={18} /> : <Icon name="send" />}</button>
      </div>
    </Modal>
  );
}

// ------------------------------------------------------------------ viewers

function Lightbox({ m, onClose }) {
  const url = mediaUrl(m.id);
  const once = !!m.ex?.once && !m.out;
  const close = useCallback(() => {
    if (once) M.openedOnce(m);
    onClose();
  }, [once, m, onClose]);
  useEffect(() => {
    const f = (e) => e.key === "Escape" && close();
    window.addEventListener("keydown", f);
    return () => window.removeEventListener("keydown", f);
  }, [close]);
  return (
    <div className="lightbox" onClick={close}>
      <div className="lb-top" onClick={(e) => e.stopPropagation()}>
        <span>{personName(m.sender)} · {timeOf(m.ts)}</span>
        {!once && url && <a className="icon-btn" href={url} download={m.id + (m.kind === "video" ? ".mp4" : ".jpg")} aria-label={t("Scarica")}><Icon name="download" /></a>}
        <button className="icon-btn" onClick={close} aria-label={t("Chiudi")}><Icon name="close" /></button>
      </div>
      {m.kind === "video" ? (
        <video src={url} controls autoPlay playsInline onClick={(e) => e.stopPropagation()} />
      ) : (
        <img src={url} alt="" onClick={(e) => e.stopPropagation()} onContextMenu={(e) => once && e.preventDefault()} />
      )}
      {m.text && <div className="lb-caption" onClick={(e) => e.stopPropagation()}>{strip(m.text)}</div>}
      {once && <div className="lb-once">{t("Foto a vista unica: sparisce quando chiudi")}</div>}
    </div>
  );
}

function ForwardPicker({ m, onClose, onDone }) {
  const [sel, setSel] = useState([]);
  const convs = [
    ...[...S.groups.values()].map((g) => "g:" + g.id),
    ...[...S.friends.values()].filter((f) => f.st === FriendStatus.FRIEND).map((f) => f.pk),
  ].sort((a, b) => convTitle(a).localeCompare(convTitle(b)));
  return (
    <Modal onClose={onClose} title={t("Inoltra")}>
      <div className="pick-list">
        {convs.map((c) => (
          <button key={c} className={"conv" + (sel.includes(c) ? " on" : "")} onClick={() => setSel((s) => (s.includes(c) ? s.filter((x) => x !== c) : [...s, c]))}>
            <Avatar emoji={convEmoji(c)} size={40} />
            <span className="conv-main"><span className="conv-top"><b>{convTitle(c)}</b></span></span>
            <span className={"tick-box" + (sel.includes(c) ? " on" : "")}><Icon name="check" size={16} stroke={2.4} /></span>
          </button>
        ))}
      </div>
      <div className="modal-foot">
        <button className="btn" disabled={!sel.length} onClick={() => (sel.forEach((c) => M.forward(m, c)), onDone(sel.length))}>{t("Inoltra")}</button>
      </div>
    </Modal>
  );
}

function MsgInfo({ m, onClose }) {
  const g = groupOf(m.conv);
  const rc = m.rc || {};
  const others = memberList(g).filter((x) => x !== M.myPub());
  const read = others.filter((x) => rc[x] >= MsgStatus.READ);
  const got = others.filter((x) => rc[x] === MsgStatus.DELIVERED);
  const Section = ({ title, list }) => (
    <>
      <div className="list-label">{title}</div>
      {list.length ? list.map((pk) => (
        <div key={pk} className="conv static">
          <Avatar emoji={personEmoji(pk)} size={34} />
          <span className="conv-main"><span className="conv-top"><b>{personName(pk)}</b></span></span>
        </div>
      )) : <p className="muted pad small">—</p>}
    </>
  );
  return (
    <Modal onClose={onClose} title={t("Info messaggio")} small>
      <div className="pad-v">
        <Section title={t("Letto da")} list={read} />
        <Section title={t("Consegnato a")} list={got} />
      </div>
    </Modal>
  );
}

export { b64decode };

// the attach menu's "Sondaggio" opens the poll creator of the chat on screen
export function usePollEvent(open) {
  useEffect(() => {
    const f = () => open();
    window.addEventListener("monolith-poll", f);
    return () => window.removeEventListener("monolith-poll", f);
  }, [open]);
}
