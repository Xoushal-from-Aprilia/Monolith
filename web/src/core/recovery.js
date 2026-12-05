// The recovery code, exactly as the phone makes it: base32 of the 32-byte secret + 2 checksum bytes,
// in blocks of 5 (ABCDE-FGHIJ-...). It IS the account: whoever has it, has the account.
import { sha256 } from "@noble/hashes/sha2.js";
import { getPublicKey, nip19 } from "nostr-tools";
import { bytesToHex, hexToBytes } from "./util.js";

const ALPHA = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

export function encodeRecovery(secret) {
  const sum = sha256(secret).slice(0, 2);
  const data = new Uint8Array(34);
  data.set(secret, 0);
  data.set(sum, 32);
  let out = "";
  let buffer = 0;
  let bits = 0;
  for (const b of data) {
    buffer = ((buffer << 8) | b) & 0xffffff;
    bits += 8;
    while (bits >= 5) {
      bits -= 5;
      out += ALPHA[(buffer >> bits) & 31];
    }
  }
  if (bits > 0) out += ALPHA[(buffer << (5 - bits)) & 31];
  return out.match(/.{1,5}/g).join("-");
}

export function validSecret(sk) {
  try {
    return sk && sk.length === 32 && getPublicKey(sk).length === 64;
  } catch {
    return false;
  }
}

export function decodeRecovery(code) {
  const clean = (code || "").toUpperCase().replace(/[^A-Z0-9]/g, "");
  if (clean.length !== 55) return null;
  const bytes = [];
  let buffer = 0;
  let bits = 0;
  for (const c of clean) {
    const v = ALPHA.indexOf(c);
    if (v < 0) return null;
    buffer = ((buffer << 5) | v) & 0xffffff;
    bits += 5;
    if (bits >= 8) {
      bits -= 8;
      bytes.push((buffer >> bits) & 0xff);
    }
  }
  if (bytes.length < 34) return null;
  const secret = new Uint8Array(bytes.slice(0, 32));
  const sum = sha256(secret).slice(0, 2);
  if (sum[0] !== bytes[32] || sum[1] !== bytes[33]) return null;
  return validSecret(secret) ? secret : null;
}

/** recovery code, nsec1... or 64 hex characters */
export function parseSecret(input) {
  const r = decodeRecovery(input);
  if (r) return r;
  const s = (input || "").trim();
  try {
    let sk = null;
    if (s.startsWith("nsec1")) {
      const d = nip19.decode(s);
      if (d.type === "nsec") sk = d.data;
    } else if (/^[0-9a-fA-F]{64}$/.test(s)) sk = hexToBytes(s.toLowerCase());
    return sk && validSecret(sk) ? sk : null;
  } catch {
    return null;
  }
}

export const pubOf = (sk) => getPublicKey(sk);
export { bytesToHex };
