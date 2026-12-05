// The symbols of the web app, drawn here with a few strokes (no icon fonts, no ready-made sets).

const P = {
  back: "M15 5l-7 7 7 7",
  close: "M6 6l12 12M18 6L6 18",
  send: "M4 12l16-8-6 16-2.5-6.5z M11.5 13.5L20 4",
  plus: "M12 5v14M5 12h14",
  attach: "M16.5 7.5l-7.8 7.8a2.2 2.2 0 003.1 3.1l8-8a4.2 4.2 0 00-6-6l-8.2 8.2a6.2 6.2 0 008.8 8.8l6.6-6.6",
  mic: "M12 3a3 3 0 013 3v6a3 3 0 01-6 0V6a3 3 0 013-3z M6 11a6 6 0 0012 0 M12 17v4 M9 21h6",
  smile: "M12 21a9 9 0 110-18 9 9 0 010 18z M8.5 14.5c1.8 2 5.2 2 7 0 M9 9.5h.01 M15 9.5h.01",
  more: "M12 6h.01 M12 12h.01 M12 18h.01",
  search: "M10.5 17a6.5 6.5 0 110-13 6.5 6.5 0 010 13z M15.5 15.5L20 20",
  check: "M5 12.5l4.5 4.5L19 7.5",
  check2: "M2.5 12.5L7 17l9.5-9.5 M11.5 16l1 1L22 7.5",
  clock: "M12 21a9 9 0 110-18 9 9 0 010 18z M12 7v5l3 2",
  pin: "M9 4h6l-1 5 3 3H7l3-3z M12 12v8",
  reply: "M10 7L5 12l5 5 M5 12h9a5 5 0 015 5v1",
  edit: "M4 20h4L19 9l-4-4L4 16z M13.5 6.5l4 4",
  trash: "M5 7h14 M10 7V5h4v2 M7 7l1 13h8l1-13",
  forward: "M14 7l5 5-5 5 M19 12h-9a5 5 0 00-5 5v1",
  copy: "M9 9h10v11H9z M15 9V5H5v11h4",
  info: "M12 21a9 9 0 110-18 9 9 0 010 18z M12 11v6 M12 7.5h.01",
  people: "M9 11a3.5 3.5 0 110-7 3.5 3.5 0 010 7z M3 20c.6-3.4 3-5.5 6-5.5s5.4 2.1 6 5.5 M16 4.3a3.5 3.5 0 010 6.4 M18 14.8c1.7.8 2.7 2.5 3 5.2",
  chat: "M4 5h16v11H9l-5 4z",
  person: "M12 11a4 4 0 110-8 4 4 0 010 8z M4.5 21c.8-4 3.8-6.5 7.5-6.5s6.7 2.5 7.5 6.5",
  gear: "M12 15a3 3 0 110-6 3 3 0 010 6z M12 2.5l1.6 2.6 3-.6.6 3 2.6 1.6-1.4 2.9 1.4 2.9-2.6 1.6-.6 3-3-.6L12 21.5l-1.6-2.6-3 .6-.6-3-2.6-1.6 1.4-2.9-1.4-2.9 2.6-1.6.6-3 3 .6z",
  qr: "M4 4h6v6H4z M14 4h6v6h-6z M4 14h6v6H4z M14 14h2v2h-2z M18 14h2 M14 18h2 M18 18h2v2",
  scan: "M4 9V4h5 M15 4h5v5 M20 15v5h-5 M9 20H4v-5 M7 12h10",
  camera: "M4 8h3.5l1.5-2.5h6L16.5 8H20v11H4z M12 17a3.5 3.5 0 110-7 3.5 3.5 0 010 7z",
  image: "M4 5h16v14H4z M4 16l5-5 4 4 2-2 5 5 M15.5 9.5h.01",
  file: "M6 3h8l4 4v14H6z M14 3v4h4",
  poll: "M5 20V10 M12 20V4 M19 20v-7",
  location: "M12 21s-6.5-6.2-6.5-11a6.5 6.5 0 0113 0c0 4.8-6.5 11-6.5 11z M12 12.5a2.5 2.5 0 110-5 2.5 2.5 0 010 5z",
  bell: "M6 16V11a6 6 0 0112 0v5l1.5 2h-15z M10 20.5a2 2 0 004 0",
  belloff: "M6 16V11a6 6 0 019.5-4.9 M18 11v5l1.5 2H8 M10 20.5a2 2 0 004 0 M4 4l16 16",
  timer: "M12 21a8 8 0 110-16 8 8 0 010 16z M12 9v4l2.5 1.5 M9.5 2.5h5",
  lock: "M6 11h12v10H6z M8.5 11V8a3.5 3.5 0 017 0v3",
  play: "M8 5.5v13l11-6.5z",
  pause: "M7 5h3.5v14H7z M13.5 5H17v14h-3.5z",
  download: "M12 4v11 M7.5 10.5L12 15l4.5-4.5 M5 20h14",
  logout: "M14 4h5v16h-5 M10 8l-4 4 4 4 M6 12h10",
  link: "M10 14a4 4 0 005.7 0l3-3a4 4 0 00-5.7-5.7l-1 1 M14 10a4 4 0 00-5.7 0l-3 3a4 4 0 005.7 5.7l1-1",
  phone: "M8 3h8v18H8z M11 18h2",
  monitor: "M3 5h18v11H3z M9 20h6 M12 16v4",
  thread: "M6 4v9a4 4 0 004 4h8 M15 14l3 3-3 3",
  nudge: "M8 4h8v16H8z M4 8v8 M20 8v8 M2 10v4 M22 10v4",
  eye: "M2.5 12S6 5.5 12 5.5 21.5 12 21.5 12 18 18.5 12 18.5 2.5 12 2.5 12z M12 15a3 3 0 110-6 3 3 0 010 6z",
  once: "M12 21a9 9 0 110-18 9 9 0 010 18z M10.5 9l2-1.5V16",
  star: "M12 3.5l2.6 5.3 5.9.9-4.3 4.1 1 5.8L12 16.9l-5.2 2.7 1-5.8L3.5 9.7l5.9-.9z",
  shield: "M12 3l7.5 3v6c0 4.5-3.2 7.8-7.5 9-4.3-1.2-7.5-4.5-7.5-9V6z M8.5 12l2.5 2.5 4.5-4.5",
  sun: "M12 16.5a4.5 4.5 0 110-9 4.5 4.5 0 010 9z M12 2v2 M12 20v2 M2 12h2 M20 12h2 M4.9 4.9l1.4 1.4 M17.7 17.7l1.4 1.4 M4.9 19.1l1.4-1.4 M17.7 6.3l1.4-1.4",
  globe: "M12 21a9 9 0 110-18 9 9 0 010 18z M3 12h18 M12 3c2.5 2.6 3.7 5.6 3.7 9s-1.2 6.4-3.7 9c-2.5-2.6-3.7-5.6-3.7-9S9.5 5.6 12 3z",
  key: "M8 15a4 4 0 110-8 4 4 0 010 8z M11.5 11H21 M18 11v3 M15 11v2",
  crown: "M4 18h16 M4 15l1.5-9 4.5 4.5L12 5l2 5.5L18.5 6 20 15z",
  user_plus: "M9.5 11a4 4 0 110-8 4 4 0 010 8z M2.5 21c.8-4 3.6-6.5 7-6.5 1.6 0 3 .5 4.2 1.4 M18 14v6 M15 17h6",
  list: "M8 6h12 M8 12h12 M8 18h12 M4 6h.01 M4 12h.01 M4 18h.01",
  sparkle: "M12 3l1.8 5.2L19 10l-5.2 1.8L12 17l-1.8-5.2L5 10l5.2-1.8z M19 16l.8 2.2L22 19l-2.2.8L19 22l-.8-2.2L16 19l2.2-.8z",
};

const FILLED = new Set(["play", "pause", "star"]);

export function Icon({ name, size = 22, stroke = 1.8, className = "", style }) {
  const d = P[name];
  if (!d) return null;
  const filled = FILLED.has(name);
  return (
    <svg
      className={"ic " + className}
      width={size}
      height={size}
      viewBox="0 0 24 24"
      fill={filled ? "currentColor" : "none"}
      stroke="currentColor"
      strokeWidth={filled ? 0 : stroke}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      style={style}
    >
      <path d={d} />
    </svg>
  );
}

/** the Monolith mark, as on the site */
export function Mark({ size = 40, ink = "currentColor" }) {
  return (
    <svg width={size} height={size * (64 / 56)} viewBox="26 20 56 64" aria-hidden="true">
      <path d="M42,32 L47,28 L68,28 L63,32 Z" fill={ink} opacity=".55" />
      <path d="M63,32 L68,28 L68,74.5 L63,78.5 Z" fill={ink} opacity=".78" />
      <path d="M42,32 L63,32 L63,78.5 L42,78.5 Z" fill={ink} />
      <rect x="30" y="79.2" width="48" height="0.9" fill={ink} opacity=".35" />
    </svg>
  );
}

/** message ticks: waiting, sent, delivered, read */
export function Ticks({ status }) {
  if (status < 0) return <span className="ticks fail">!</span>;
  if (status === 0) return <Icon name="clock" size={14} className="ticks" />;
  if (status === 1) return <Icon name="check" size={15} stroke={2} className="ticks" />;
  return <Icon name="check2" size={16} stroke={2} className={"ticks" + (status >= 3 ? " read" : "")} />;
}
