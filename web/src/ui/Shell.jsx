import { createContext, useCallback, useContext, useEffect, useRef, useState } from "react";
import { Icon, Mark } from "./icons.jsx";
import { useMedia } from "./common.jsx";
import { S, useStore, conversations, FriendStatus, setKv } from "../core/store.js";
import { t } from "../core/i18n.js";
import { ChatList } from "./ChatList.jsx";
import { ChatView } from "./Chat.jsx";
import { Friends } from "./Friends.jsx";
import { Me, Settings } from "./Me.jsx";
import { Info } from "./Info.jsx";
import { SaveCode } from "./Welcome.jsx";
import { onNotificationOpen, updateTitle } from "../core/notify.js";
import * as M from "../core/messenger.js";

const NavCtx = createContext(null);
export const useNav = () => useContext(NavCtx);

export function Shell() {
  useStore();
  const wide = useMedia("(min-width: 900px)");
  const [tab, setTab] = useState(() => {
    try {
      return sessionStorage.getItem("monolith_tab") || "chats";
    } catch {
      return "chats";
    }
  });
  const [layers, setLayers] = useState([]); // [{type: "conv"|"info"|"thread", value}]
  const layersRef = useRef(layers);
  layersRef.current = layers;
  const ignore = useRef(0);

  const push = useCallback((layer) => {
    setLayers((l) => {
      const base = layer.type === "conv" ? [] : l.filter((x) => x.type !== layer.type);
      return [...base, layer];
    });
    history.pushState({ m: Date.now() }, "");
  }, []);
  const pop = useCallback(() => {
    setLayers((l) => l.slice(0, -1));
  }, []);
  useEffect(() => {
    const f = () => {
      if (ignore.current > 0) {
        ignore.current--;
        return;
      }
      if (layersRef.current.length) pop();
    };
    window.addEventListener("popstate", f);
    return () => window.removeEventListener("popstate", f);
  }, [pop]);

  const conv = layers.find((l) => l.type === "conv")?.value || null;
  const info = layers.some((l) => l.type === "info");
  const thread = layers.find((l) => l.type === "thread")?.value || null;

  useEffect(() => {
    S.active = conv;
    if (conv && document.visibilityState === "visible") M.markRead(conv);
  }, [conv, S.messages.size]);

  useEffect(() => {
    updateTitle();
  });

  const nav = {
    tab,
    conv,
    info,
    thread,
    wide,
    setTab: (x) => {
      setTab(x);
      try {
        sessionStorage.setItem("monolith_tab", x);
      } catch {}
      if (!wide) setLayers([]);
    },
    open: (c) => {
      if (c === "friends" || c === "chats" || c === "me" || c === "settings") return nav.setTab(c);
      if (tab !== "chats" && wide) setTab("chats");
      push({ type: "conv", value: c });
    },
    back: () => history.back(),
    home: () => {
      const n = layersRef.current.length;
      setLayers([]);
      if (n) {
        ignore.current += 1;
        history.go(-n);
      }
    },
    showInfo: () => push({ type: "info" }),
    openThread: (id) => push({ type: "thread", value: id }),
  };
  onNotificationOpen((c) => nav.open(c));

  const unread = conversations().reduce((a, c) => a + (S.conv.get(c.conv)?.muted ? 0 : c.unread), 0);
  const requests = [...S.friends.values()].filter((f) => f.st === FriendStatus.INCOMING).length;

  const list = tab === "chats" ? <ChatList /> : tab === "friends" ? <Friends /> : tab === "me" ? <Me /> : <Settings />;
  const tabs = [
    ["chats", "chat", t("Chat"), unread],
    ["friends", "people", t("Amici"), requests],
    ["me", "person", t("Tu"), 0],
    ["settings", "gear", t("Impostazioni"), 0],
  ];

  return (
    <NavCtx.Provider value={nav}>
      <div className={"shell" + (wide ? " wide" : " narrow") + (conv ? " has-conv" : "") + (info ? " has-info" : "")}>
        {wide && (
          <nav className="rail">
            <div className="rail-mark"><Mark size={26} /></div>
            {tabs.map(([k, ic, label, n]) => (
              <button key={k} className={"rail-btn" + (tab === k ? " on" : "")} onClick={() => nav.setTab(k)} title={label} aria-label={label}>
                <Icon name={ic} size={24} />
                {n > 0 && <span className="badge">{n > 99 ? "99+" : n}</span>}
              </button>
            ))}
            <div className="grow" />
            <Connection />
          </nav>
        )}
        {(wide || !conv) && <section className="pane list-pane">{list}</section>}
        {(wide || conv) && (
          <section className="pane chat-pane">
            {conv ? <ChatView key={conv} conv={conv} /> : <Idle />}
          </section>
        )}
        {conv && (info || thread) && (
          <aside className="pane side-pane">
            {thread ? <ChatView key={"t" + thread} conv={conv} thread={thread} /> : <Info conv={conv} />}
          </aside>
        )}
        {!wide && !conv && (
          <nav className="tabbar">
            {tabs.map(([k, ic, label, n]) => (
              <button key={k} className={"tab" + (tab === k ? " on" : "")} onClick={() => nav.setTab(k)}>
                <span className="tab-ic">
                  <Icon name={ic} size={24} />
                  {n > 0 && <span className="badge">{n > 99 ? "99+" : n}</span>}
                </span>
                <span className="tab-label">{label}</span>
              </button>
            ))}
          </nav>
        )}
      </div>
      {S.kv.showCode && <SaveCode onDone={() => setKv("showCode", false)} />}
    </NavCtx.Provider>
  );
}

function Connection() {
  const n = S.relayCount;
  return (
    <span className={"conn" + (n > 0 ? " ok" : "")} title={n > 0 ? t("Connesso") : t("Connessione…")}>
      <i />
    </span>
  );
}

function Idle() {
  return (
    <div className="idle">
      <Mark size={64} />
      <p className="idle-title">Monolith</p>
      <p className="idle-text">{t("Scegli una chat per iniziare. I messaggi sono cifrati tra te e i tuoi amici.")}</p>
      {S.relayCount === 0 && <p className="idle-conn">{t("Connessione…")}</p>}
    </div>
  );
}
