// Keeps only the rows of the app's translation table that the web app uses: src/i18n.json.
// Prints the strings that still have no translation.
import fs from "node:fs";
import path from "node:path";
const here = path.dirname(new URL(import.meta.url).pathname);
const root = path.join(here, "..");
const tsv = fs.readFileSync(path.join(root, "../app/src/main/assets/i18n.tsv"), "utf8");
const rows = {};
for (const line of tsv.split("\n")) {
  if (!line || line.startsWith("#")) continue;
  const c = line.split("\t").map((x) => x.replace(/\\n/g, "\n"));
  if (c.length >= 2) rows[c[0]] = c.slice(1);
}
const keys = new Set();
function walk(d) {
  for (const f of fs.readdirSync(d)) {
    const p = path.join(d, f);
    if (fs.statSync(p).isDirectory()) walk(p);
    else if (/\.(jsx?|mjs)$/.test(f)) {
      const s = fs.readFileSync(p, "utf8");
      for (const m of s.matchAll(/\bt\(\s*"((?:[^"\\]|\\.)*)"/g)) keys.add(JSON.parse('"' + m[1] + '"'));
      for (const m of s.matchAll(/"((?:[^"\\]|\\.)+)"\s*\/\*i18n\*\//g)) keys.add(JSON.parse('"' + m[1] + '"'));
    }
  }
}
walk(path.join(root, "src"));
const out = {};
const missing = [];
for (const k of [...keys].sort()) {
  if (rows[k]) out[k] = rows[k];
  else missing.push(k);
}
fs.writeFileSync(path.join(root, "src/i18n.json"), JSON.stringify(out));
console.log("i18n: " + Object.keys(out).length + " strings, missing " + missing.length);
if (process.argv.includes("--missing")) for (const k of missing) console.log(JSON.stringify(k));
