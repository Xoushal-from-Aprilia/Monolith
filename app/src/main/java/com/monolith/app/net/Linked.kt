package com.monolith.app.net

import android.content.Context
import android.util.Base64
import com.monolith.app.Graph
import com.monolith.app.core.newId
import com.monolith.app.core.now
import com.monolith.app.crypto.Hex
import com.monolith.app.data.Message
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

/** a computer or an iPhone using this account through Monolith on the web */
data class LinkedDevice(val id: String, val name: String, val at: Long, val seen: Long)

/**
 * Monolith on other devices (the web version on a computer or an iPhone), with this same account.
 * While at least one is linked, everything this phone sends is also copied to the account itself
 * ("mine"), so the other devices show it as sent by me; they do the same for this phone.
 */
class LinkedDevices(ctx: Context) {
    companion object {
        /** what the web page shows to be scanned: monolith-link:<one-time key>:<device name> */
        const val PREFIX = "monolith-link:"
        /** pieces of the account sent to a new device */
        private const val PART = 20 * 1024

        fun parse(text: String?): Pair<String, String>? {
            val s = text?.trim() ?: return null
            if (!s.startsWith(PREFIX)) return null
            val rest = s.removePrefix(PREFIX)
            val pk = rest.substringBefore(':').lowercase()
            if (!Hex.isHex64(pk)) return null
            val name = rest.substringAfter(':', "").take(40).ifBlank { "Web" }
            return pk to name
        }
    }

    private val sp = ctx.getSharedPreferences("linked_devices", Context.MODE_PRIVATE)
    private val _all = MutableStateFlow(load())
    val all: StateFlow<List<LinkedDevice>> = _all.asStateFlow()

    /** this phone among my devices (so it skips its own copies) */
    val myId: String = sp.getString("me", null) ?: ("p" + newId().take(15)).also { sp.edit().putString("me", it).apply() }

    /** copies of what I send go to my other devices */
    val mirror: Boolean get() = _all.value.isNotEmpty()

    private fun load(): List<LinkedDevice> = runCatching {
        val a = JSONArray(sp.getString("all", "[]") ?: "[]")
        (0 until a.length()).map { a.getJSONObject(it) }.map { LinkedDevice(it.optString("id"), it.optString("n"), it.optLong("at"), it.optLong("s")) }
    }.getOrDefault(emptyList())

    private fun save(l: List<LinkedDevice>) {
        _all.value = l
        sp.edit().putString("all", JSONArray().also { a -> l.forEach { a.put(JSONObject().put("id", it.id).put("n", it.name).put("at", it.at).put("s", it.seen)) } }.toString()).apply()
    }

    @Synchronized
    fun add(id: String, name: String) {
        val cur = _all.value
        val old = cur.firstOrNull { it.id == id }
        save(cur.filter { it.id != id } + LinkedDevice(id, name.take(40), old?.at ?: now(), now()))
    }

    /** a device said hello: it is (still) there */
    @Synchronized
    fun seen(id: String, name: String) {
        if (id.isBlank() || id == myId) return
        add(id, name.ifBlank { _all.value.firstOrNull { it.id == id }?.name ?: "Web" })
    }

    @Synchronized
    fun remove(id: String) = save(_all.value.filter { it.id != id })

    fun clear() {
        _all.value = emptyList()
        sp.edit().remove("all").apply()
    }

    /** "need" is answered at most once in a while */
    fun mayAnswerNeed(): Boolean {
        val last = sp.getLong("need_at", 0)
        if (now() - last < 10 * 60_000L) return false
        sp.edit().putLong("need_at", now()).apply()
        return true
    }

    // ------------------------------------------------------------------ the account, for a new device

    /** profile, friends, groups, the last messages of every chat and their settings (no photos or files) */
    suspend fun buildState(withKey: Boolean): JSONObject {
        val db = Graph.db
        val k = Graph.identity.keys ?: return JSONObject()
        val o = JSONObject()
        if (withKey) o.put("sk", Hex.encode(k.priv))
        Graph.identity.profile.value?.let { o.put("p", it.toJson()) }
        o.put("j", Graph.identity.joined)
        val friends = JSONArray()
        db.friends().allNow().forEach { f ->
            friends.put(
                JSONObject().put("pk", f.pubkey).put("u", f.username).put("n", f.displayName).put("e", f.emoji).put("b", f.bio)
                    .put("st", f.status).put("c", f.createdAt).put("v", f.verified).put("ls", f.lastSeen)
            )
        }
        o.put("f", friends)
        val groups = JSONArray()
        // shards, albums and stories stay on the phone for now
        db.groups().allNow().filter { !Shard.isRoomConv("g:" + it.id) && !Shard.isQuietConv("g:" + it.id) }.forEach { g ->
            groups.put(
                JSONObject().put("id", g.id).put("n", g.name).put("e", g.emoji).put("m", JSONArray(g.memberList())).put("a", g.admin)
                    .put("c", g.createdAt).put("meta", Graph.groupMeta.get(g.id).toJson())
            )
        }
        o.put("g", groups)
        // the chats of the last 30 days, the newest 80 messages of each
        val msgs = db.messages().since(now() - 30L * 86_400_000L)
            .filter { it.convId != Messenger.SELF && !Shard.isRoomConv(it.convId) && !Shard.isQuietConv(it.convId) }
            .groupBy { it.convId }
            .flatMap { (_, l) -> l.sortedByDescending { it.ts }.take(80) }
        val ids = msgs.map { it.id }.toHashSet()
        o.put("m", JSONArray().also { a -> msgs.forEach { a.put(msgJson(it)) } })
        o.put("r", JSONArray().also { a -> db.social().allReactions().filter { it.msgId in ids }.forEach { a.put(JSONObject().put("id", it.msgId).put("s", it.sender).put("e", it.emoji)) } })
        o.put("v", JSONArray().also { a -> db.social().allVotes().filter { it.msgId in ids }.forEach { a.put(JSONObject().put("id", it.msgId).put("s", it.voter).put("o", it.options)) } })
        o.put("cs", JSONArray().also { a -> db.social().allSettings().forEach { a.put(JSONObject().put("c", it.convId).put("ttl", it.ttlSec).put("mu", it.muted)) } })
        o.put("pins", JSONObject().also { p -> Graph.pins.pins.value.forEach { (c, id) -> p.put(c, id) } })
        Graph.statuses.mine.value?.takeIf { it.active }?.let { o.put("ms", JSONObject().put("e", it.emoji).put("x", it.text).put("u", it.until)) }
        return o
    }

    private fun msgJson(m: Message): JSONObject {
        val ex = m.extra?.let { runCatching { JSONObject(it) }.getOrNull() }
        return JSONObject().put("id", m.id).put("cv", m.convId).put("s", m.sender).put("o", m.outgoing).put("ts", m.ts).put("k", m.kind)
            .put("x", m.text).put("ex", ex ?: JSONObject.NULL).put("st", m.status).put("exp", m.expiresAt).put("ed", m.edited)
    }

    /** sends the account to [to], in pieces: a new device's one-time key, or my own key (a device that asked) */
    suspend fun sendState(to: String, withKey: Boolean) {
        val state = buildState(withKey)
        val bos = ByteArrayOutputStream()
        GZIPOutputStream(bos).use { it.write(state.toString().toByteArray(Charsets.UTF_8)) }
        val bytes = bos.toByteArray()
        val n = maxOf(1, (bytes.size + PART - 1) / PART)
        val id = newId()
        for (i in 0 until n) {
            val part = bytes.copyOfRange(i * PART, minOf(bytes.size, (i + 1) * PART))
            val p = JSONObject().put("t", "linkpart").put("id", id).put("i", i).put("n", n).put("d", Base64.encodeToString(part, Base64.NO_WRAP))
            Graph.messenger.sendStored(to, p, 3600L)
            delay(120)
        }
    }
}
