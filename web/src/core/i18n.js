// The same translations as the app: Italian is the source, the table has en, fr, de, ru, pl, cs.
import TABLE from "../i18n.json";

export const LANGS = [
  ["it", "Italiano"],
  ["en", "English"],
  ["fr", "Français"],
  ["de", "Deutsch"],
  ["ru", "Русский"],
  ["pl", "Polski"],
  ["cs", "Čeština"],
];

function initial() {
  try {
    const saved = localStorage.getItem("monolith_lang");
    if (saved && LANGS.some((l) => l[0] === saved)) return saved;
  } catch {}
  const sys = (navigator.language || "en").slice(0, 2).toLowerCase();
  return LANGS.some((l) => l[0] === sys) ? sys : "en";
}

let lang = initial();
document.documentElement.lang = lang;

export const getLang = () => lang;

export function setLang(code) {
  if (!LANGS.some((l) => l[0] === code)) return;
  lang = code;
  document.documentElement.lang = code;
  try {
    localStorage.setItem("monolith_lang", code);
  } catch {}
}

export function t(key, ...args) {
  let s = key;
  if (lang !== "it") {
    const idx = LANGS.findIndex((l) => l[0] === lang) - 1;
    const row = TABLE[key];
    if (row && row[idx]) s = row[idx];
  }
  args.forEach((a, i) => {
    s = s.split("{" + i + "}").join(a == null ? "" : String(a));
  });
  return s;
}

export const locale = () => (lang === "en" ? "en-GB" : lang);
