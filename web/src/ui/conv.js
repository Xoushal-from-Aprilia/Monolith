// Names and faces of conversations and people
import { S, memberList } from "../core/store.js";
import { t } from "../core/i18n.js";
import { tagOf } from "../core/util.js";
import { isOnline, myPub } from "../core/messenger.js";

export const isGroup = (conv) => conv?.startsWith("g:");
export const groupOf = (conv) => (isGroup(conv) ? S.groups.get(conv.slice(2)) : null);

export function convTitle(conv) {
  if (isGroup(conv)) return groupOf(conv)?.name || t("Gruppo");
  return S.friends.get(conv)?.n || t("Qualcuno");
}

export function convEmoji(conv) {
  if (isGroup(conv)) return groupOf(conv)?.emoji || "💬";
  return S.friends.get(conv)?.e || "🙂";
}

export function personName(pk) {
  if (pk === myPub()) return t("Tu");
  return S.friends.get(pk)?.n || t("Qualcuno");
}

export const personEmoji = (pk) => (pk === myPub() ? S.profile?.e : S.friends.get(pk)?.e) || "🙂";

export function handle(pk) {
  const f = pk === myPub() ? S.profile : S.friends.get(pk);
  return f ? "@" + f.u + " #" + tagOf(pk) : "#" + tagOf(pk);
}

export function typingText(conv) {
  const ty = S.typing.get(conv);
  if (!ty || ty.until < Date.now()) return null;
  return isGroup(conv) ? t("{0} sta scrivendo…", personName(ty.pk)) : t("sta scrivendo…");
}

export function membersText(g) {
  const ms = memberList(g);
  const names = ms.filter((x) => x !== myPub()).map((x) => personName(x));
  return names.length ? t("Tu") + ", " + names.join(", ") : t("Solo tu");
}

export { isOnline };
