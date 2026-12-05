// Text formatting, the same rules as the app's Rich: *bold* _italic_ ~struck~ `code` ||spoiler||

const MARKS = "*_~`|";
const isWs = (c) => /\s/.test(c);

const boundaryBefore = (raw, k) => k === 0 || isWs(raw[k - 1]) || "([{\"'«*_~|".includes(raw[k - 1]);
const boundaryAfter = (raw, k) => k >= raw.length || isWs(raw[k]) || ".,;:!?)]}\"'»*_~|".includes(raw[k]);

function closeOf(raw, from, c) {
  let k = from + 1;
  while (k < raw.length && raw[k] !== "\n") {
    if (raw[k] === c && !isWs(raw[k - 1]) && boundaryAfter(raw, k + 1)) return k;
    k++;
  }
  return -1;
}

/** {text, spans: [{start, end, kind}]} with kind b i s c p */
export function parse(raw) {
  raw = raw || "";
  if (![...raw].some((c) => MARKS.includes(c))) return { text: raw, spans: [] };
  let sb = "";
  const spans = [];
  const open = {};
  const closeAt = {};
  let i = 0;
  while (i < raw.length) {
    const c = raw[i];
    if (c === "`") {
      const j = raw.indexOf("`", i + 1);
      if (j > i + 1 && !raw.substring(i + 1, j).includes("\n")) {
        const s = sb.length;
        sb += raw.substring(i + 1, j);
        spans.push({ start: s, end: sb.length, kind: "c" });
        i = j + 1;
        continue;
      }
    }
    if (c === "|" && raw.startsWith("||", i)) {
      const s = open.p;
      if (s != null) {
        delete open.p;
        if (sb.length > s) spans.push({ start: s, end: sb.length, kind: "p" });
        i += 2;
        continue;
      }
      if (raw.indexOf("||", i + 2) > i + 2) {
        open.p = sb.length;
        i += 2;
        continue;
      }
    }
    const kind = c === "*" ? "b" : c === "_" ? "i" : c === "~" ? "s" : null;
    if (kind) {
      const s = open[kind];
      if (s != null && closeAt[kind] === i) {
        delete open[kind];
        delete closeAt[kind];
        if (sb.length > s) spans.push({ start: s, end: sb.length, kind });
        i++;
        continue;
      }
      if (s == null && boundaryBefore(raw, i) && i + 1 < raw.length && !isWs(raw[i + 1])) {
        const close = closeOf(raw, i, c);
        if (close > i + 1) {
          open[kind] = sb.length;
          closeAt[kind] = close;
          i++;
          continue;
        }
      }
    }
    sb += c;
    i++;
  }
  return { text: sb, spans };
}

/** the text without markers, for previews and notifications: spoilers stay hidden */
export function strip(raw) {
  const p = parse(raw);
  if (!p.spans.some((s) => s.kind === "p")) return p.text;
  // spans count UTF-16 units: work on the string directly
  const out = p.text.split("");
  for (const s of p.spans) if (s.kind === "p") for (let k = s.start; k < s.end; k++) if (!isWs(out[k])) out[k] = "▒";
  return out.join("");
}

/**
 * Pieces to draw: [{text, b, i, s, c, p}] — every character gets the styles of the spans over it.
 * Links (http…) are found too: {link: url}.
 */
export function pieces(raw) {
  const { text, spans } = parse(raw);
  const cuts = new Set([0, text.length]);
  spans.forEach((s) => {
    cuts.add(s.start);
    cuts.add(s.end);
  });
  const urls = [];
  for (const m of text.matchAll(/https?:\/\/[^\s<>"]+[^\s<>".,;:!?)\]'»]/g)) {
    urls.push({ start: m.index, end: m.index + m[0].length, url: m[0] });
    cuts.add(m.index);
    cuts.add(m.index + m[0].length);
  }
  const pts = [...cuts].sort((a, b) => a - b);
  const out = [];
  for (let k = 0; k < pts.length - 1; k++) {
    const a = pts[k];
    const b = pts[k + 1];
    if (b <= a) continue;
    const p = { text: text.slice(a, b) };
    for (const s of spans) if (s.start <= a && s.end >= b) p[s.kind] = true;
    const u = urls.find((x) => x.start <= a && x.end >= b);
    if (u) p.link = u.url;
    out.push(p);
  }
  return out;
}
