package com.monolith.dev

import android.app.Application
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.monolith.app.core.Keys
import com.monolith.app.crypto.Bech32
import com.monolith.app.crypto.Hex
import com.monolith.app.crypto.Secp256k1
import com.monolith.app.nostr.Envelope
import com.monolith.app.nostr.NostrEvent
import com.monolith.app.nostr.RelayPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** an account of the public directory */
data class User(
    val pk: String,
    val username: String,
    val name: String,
    val emoji: String,
    val bio: String,
    /** app version, empty before 2.4.0 */
    val version: String,
    /** sign-up time in seconds, 0 when unknown */
    val joined: Long,
    /** last time the app published the profile, i.e. last opening (seconds) */
    val lastSeen: Long,
) {
    val tag get() = pk.take(4)
}

/** the symbol of a verified account */
data class Ver(val title: String, val shape: String = "seal", val color: String = "blue")

/** the document every Monolith app reads and follows */
data class Doc(
    val newsId: String = "",
    val newsTitle: String = "",
    val newsBody: String = "",
    val newsLink: String = "",
    val latest: String = "",
    val latestUrl: String = "",
    val latestNotes: String = "",
    val min: String = "",
    val blocked: Set<String> = emptySet(),
    val verified: Map<String, Ver> = emptyMap(),
    /** accounts deleted, with the reason: their app erases everything and says why */
    val deleted: Map<String, String> = emptyMap(),
    /** phones blocked (anonymous codes), with the reason */
    val devices: Map<String, String> = emptyMap(),
    /** the announcement for Monolith Kids (from Monolith 2.9.1 / Kids 1.4.1 each app reads its own) */
    val kidsNewsId: String = "",
    val kidsNewsTitle: String = "",
    val kidsNewsBody: String = "",
    val kidsNewsLink: String = "",
    /** features turned off for everybody, for a while (see [Dev.FEATURES]) */
    val off: Set<String> = emptySet(),
    /** when it was published (seconds), 0 = never */
    val at: Long = 0,
) {
    val hasNews get() = newsId.isNotBlank() && (newsTitle.isNotBlank() || newsBody.isNotBlank())
    val hasKidsNews get() = kidsNewsId.isNotBlank() && (kidsNewsTitle.isNotBlank() || kidsNewsBody.isNotBlank())

    fun toJson(): JSONObject {
        val o = JSONObject()
        if (newsId.isNotBlank() && (newsTitle.isNotBlank() || newsBody.isNotBlank())) {
            o.put("news", JSONObject().put("id", newsId).put("title", newsTitle).put("body", newsBody).put("link", newsLink))
        }
        if (latest.isNotBlank()) o.put("latest", JSONObject().put("version", latest).put("url", latestUrl).put("notes", latestNotes))
        if (min.isNotBlank()) o.put("min", min)
        o.put("blocked", JSONArray(blocked.sorted()))
        o.put("verified", JSONArray(verified.toSortedMap().map { (pk, v) -> JSONObject().put("pk", pk).put("t", v.title).put("s", v.shape).put("c", v.color) }))
        o.put("deleted", JSONArray(deleted.toSortedMap().map { (pk, why) -> JSONObject().put("pk", pk).put("why", why) }))
        o.put("devices", JSONArray(devices.toSortedMap().map { (d, why) -> JSONObject().put("d", d).put("why", why) }))
        if (hasKidsNews) o.put("kn", JSONObject().put("id", kidsNewsId).put("title", kidsNewsTitle).put("body", kidsNewsBody).put("link", kidsNewsLink))
        o.put("off", JSONArray(off.sorted()))
        return o
    }

    companion object {
        fun parse(o: JSONObject, at: Long): Doc {
            val n = o.optJSONObject("news")
            val l = o.optJSONObject("latest")
            val b = o.optJSONArray("blocked") ?: JSONArray()
            val vs = o.optJSONArray("verified") ?: JSONArray()
            val del = o.optJSONArray("deleted") ?: JSONArray()
            val dv = o.optJSONArray("devices") ?: JSONArray()
            val kn = o.optJSONObject("kn")
            val off = o.optJSONArray("off") ?: JSONArray()
            return Doc(
                newsId = n?.optString("id").orEmpty(), newsTitle = n?.optString("title").orEmpty(),
                newsBody = n?.optString("body").orEmpty(), newsLink = n?.optString("link").orEmpty(),
                latest = l?.optString("version").orEmpty(), latestUrl = l?.optString("url").orEmpty(), latestNotes = l?.optString("notes").orEmpty(),
                min = o.optString("min"),
                blocked = (0 until b.length()).map { b.optString(it).lowercase() }.filter { it.length == 64 }.toSet(),
                verified = (0 until vs.length()).mapNotNull { i ->
                    val e = vs.optJSONObject(i) ?: return@mapNotNull null
                    val pk = e.optString("pk").lowercase().takeIf { it.length == 64 } ?: return@mapNotNull null
                    pk to Ver(e.optString("t"), e.optString("s").ifBlank { "seal" }, e.optString("c").ifBlank { "blue" })
                }.toMap(),
                deleted = (0 until del.length()).mapNotNull { i ->
                    val e = del.optJSONObject(i) ?: return@mapNotNull null
                    val pk = e.optString("pk").lowercase().takeIf { it.length == 64 } ?: return@mapNotNull null
                    pk to e.optString("why")
                }.toMap(),
                devices = (0 until dv.length()).mapNotNull { i ->
                    val e = dv.optJSONObject(i) ?: return@mapNotNull null
                    val d = e.optString("d").lowercase().takeIf { it.length == 32 } ?: return@mapNotNull null
                    d to e.optString("why")
                }.toMap(),
                kidsNewsId = kn?.optString("id").orEmpty(), kidsNewsTitle = kn?.optString("title").orEmpty(),
                kidsNewsBody = kn?.optString("body").orEmpty(), kidsNewsLink = kn?.optString("link").orEmpty(),
                off = (0 until off.length()).map { off.optString(it) }.filter { it.isNotBlank() }.toSet(),
                at = at,
            )
        }
    }
}

/**
 * What an app tells the developer about itself once a day (and at once when it changes): the phone (anonymous
 * codes and model), and from Monolith 2.9.1 / Kids 1.4.1 the name and picture of the account and, in Monolith
 * Kids, whether it is a parent or a child and which accounts make up the family.
 */
data class DeviceInfo(
    val codes: List<String>,
    val model: String,
    val sdk: Int,
    /** "monolith" or "kids" */
    val edition: String,
    /** last time it said hello (seconds) */
    val at: Long,
    val name: String = "",
    val emoji: String = "",
    /** in Monolith Kids: "parent", "kid", or "" when not set up yet */
    val role: String = "",
    /** a child's parent */
    val parent: String = "",
    /** a parent's children */
    val kids: List<String> = emptyList(),
    val version: String = "",
    val joined: Long = 0,
    val lang: String = "",
) {
    val isKids get() = edition == "kids"
    fun toJson(): JSONObject = JSONObject().put("d", JSONArray(codes)).put("m", model).put("a", sdk).put("e", edition).put("at", at)
        .put("n", name).put("em", emoji).put("r", role).put("pa", parent).put("ch", JSONArray(kids)).put("v", version).put("j", joined).put("lang", lang)
    companion object {
        fun fromJson(o: JSONObject) = DeviceInfo(
            o.optJSONArray("d")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            o.optString("m"), o.optInt("a"), o.optString("e"), o.optLong("at"),
            o.optString("n"), o.optString("em"), o.optString("r"), o.optString("pa"),
            o.optJSONArray("ch")?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList(),
            o.optString("v"), o.optLong("j"), o.optString("lang"),
        )
    }
}

/** a family of Monolith Kids: a parent and the children linked to it (either may be unknown) */
data class Family(val parent: String?, val kids: List<String>)

/** a report or a message that reached the developer (kind "out" = a message I sent, [from] = to whom) */
data class Msg(
    val id: String,
    val from: String,
    val at: Long,
    val kind: String,
    val about: String,
    val aboutName: String,
    val why: String,
    val text: String,
    val version: String,
    val read: Boolean,
) {
    fun toJson(): JSONObject = JSONObject().put("id", id).put("from", from).put("at", at).put("kind", kind).put("about", about)
        .put("aboutName", aboutName).put("why", why).put("text", text).put("version", version).put("read", read)

    companion object {
        fun fromJson(o: JSONObject) = Msg(
            o.optString("id"), o.optString("from"), o.optLong("at"), o.optString("kind"), o.optString("about"),
            o.optString("aboutName"), o.optString("why"), o.optString("text"), o.optString("version"), o.optBoolean("read"),
        )
    }
}

data class Release(val tag: String, val version: String, val build: Int, val url: String, val date: String)

/** everything the dashboard knows and does */
object Dev {
    const val REPO = "Xoushal-from-Aprilia/Monolith"
    const val D_TAG = "monolith-dev"
    /** the download site: every update in the apps leads there */
    const val SITE = "https://monolith.support"
    private const val KIND_DOC = 30078
    /** the features the developer can turn off in the apps (from 2.9.1 / Kids 1.4.1), with what they are */
    val FEATURES = listOf(
        "concert" to ("Concerto" to "I telefoni suonano insieme nei gruppi"),
        "duo" to ("Schermo unito" to "Due telefoni diventano uno schermo, e Lancia una foto"),
        "games" to ("Giochi in chat" to "Tris, Forza 4, Impiccato, dadi e moneta"),
        "board" to ("Lavagna condivisa" to "Disegnare insieme in chat"),
        "music" to ("Musica" to "Canzoni nelle storie, nel profilo e in chiamata"),
        "highfive" to ("Batti cinque" to "Aggiungere un amico battendo il cinque"),
        "weather" to ("Meteo" to "Previsioni negli eventi dell'agenda"),
        "nearby" to ("Amico nei paraggi" to "Avviso quando un amico è vicino"),
        "invites" to ("Link d'invito" to "Link per entrare nei gruppi e negli Shard"),
        "translate" to ("Traduzione" to "Tradurre i messaggi sul telefono (dalla 2.10.0)"),
        "groupmonth" to ("Il mese del gruppo" to "Il riepilogo mensile dei gruppi (dalla 2.10.0)"),
        "missions" to ("Missioni e stelle" to "Le missioni di Monolith Kids (dalla 1.5.0)"),
    )
    val RELAYS = listOf("wss://relay.damus.io", "wss://nos.lol", "wss://relay.primal.net", "wss://nostr.mom", "wss://offchain.pub")

    private const val tag = "Dev"
    lateinit var app: Application
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    lateinit var relays: RelayPool
    private lateinit var vault: KeyVault

    private val _keys = MutableStateFlow<Keys?>(null)
    val keys: StateFlow<Keys?> = _keys.asStateFlow()

    private val _users = MutableStateFlow<List<User>>(emptyList())
    val users: StateFlow<List<User>> = _users.asStateFlow()
    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()
    private val _usersAt = MutableStateFlow(0L)
    val usersAt: StateFlow<Long> = _usersAt.asStateFlow()

    private val _doc = MutableStateFlow(Doc())
    /** the document as last published */
    val doc: StateFlow<Doc> = _doc.asStateFlow()

    private val _inbox = MutableStateFlow<List<Msg>>(emptyList())
    val inbox: StateFlow<List<Msg>> = _inbox.asStateFlow()

    private val _devices = MutableStateFlow<Map<String, DeviceInfo>>(emptyMap())
    /** account -> the phone it was last used on */
    val devices: StateFlow<Map<String, DeviceInfo>> = _devices.asStateFlow()

    private val _gone = MutableStateFlow<Map<String, User>>(emptyMap())
    /** deleted accounts as they were: their apps take them off the directory, the dashboard keeps the names */
    val gone: StateFlow<Map<String, User>> = _gone.asStateFlow()

    private val _linked = MutableStateFlow<Boolean?>(null)
    /** whether the apps know this key: its public code is the one in dev/developer.pub (null = not checked) */
    val linked: StateFlow<Boolean?> = _linked.asStateFlow()

    private var started = false
    /** screenshots: no network checks */
    @Volatile internal var previewing = false
    internal fun previewLinked(v: Boolean?) { _linked.value = v }

    fun init(a: Application) {
        app = a
        vault = KeyVault(a)
        relays = RelayPool(scope) { _keys.value }
        _keys.value = vault.load()
        loadLocal()
        if (_keys.value != null) start()
    }

    // ================================================================== key

    fun createKey() {
        val sk = Secp256k1.generatePrivateKey()
        vault.save(sk)
        _keys.value = Keys(sk, Hex.encode(Secp256k1.publicKey(sk)))
        start()
    }

    /** accepts the 64-character secret code (or an nsec) */
    fun importKey(text: String): Boolean {
        val s = text.trim().replace(" ", "").replace("\n", "").lowercase()
        val sk = when {
            s.length == 64 && Hex.isHex64(s) -> Hex.decode(s)
            s.startsWith("nsec1") -> runCatching { Bech32.decode(s)[1] as ByteArray }.getOrNull()
            else -> null
        } ?: return false
        if (!Secp256k1.isValidPrivateKey(sk)) return false
        vault.save(sk)
        _keys.value = Keys(sk, Hex.encode(Secp256k1.publicKey(sk)))
        start()
        return true
    }

    fun secretCode(): String = _keys.value?.let { Hex.encode(it.priv) } ?: ""

    fun forgetKey() {
        vault.clear()
        _keys.value = null
        relays.stop()
        started = false
        _doc.value = Doc()
        _inbox.value = emptyList()
        _linked.value = null
        _devices.value = emptyMap()
        _gone.value = emptyMap()
        saveLocal()
    }

    // ================================================================== relays

    private fun start() {
        if (started) return
        val k = _keys.value ?: return
        started = true
        relays.start(RELAYS)
        relays.subscribe("inbox") {
            listOf(JSONObject().put("kinds", JSONArray().put(Envelope.KIND_WRAP)).put("#p", JSONArray().put(k.pub)).put("since", System.currentTimeMillis() / 1000 - 90L * 86400))
        }
        scope.launch {
            relays.events.collect { (_, ev) -> runCatching { onWrap(ev) }.onFailure { Log.w(tag, "wrap", it) } }
        }
        scope.launch {
            loadDoc()
            refreshUsers()
        }
        scope.launch { checkLinked() }
    }

    /** reads dev/developer.pub from the repository and compares it with this key */
    suspend fun checkLinked() {
        val pub = _keys.value?.pub ?: return
        val text = withContext(Dispatchers.IO) {
            runCatching {
                val c = URL("https://raw.githubusercontent.com/$REPO/main/dev/developer.pub?t=" + System.currentTimeMillis()).openConnection() as HttpURLConnection
                c.connectTimeout = 8000; c.readTimeout = 8000
                c.setRequestProperty("Cache-Control", "no-cache")
                try {
                    when (c.responseCode) {
                        200 -> c.inputStream.bufferedReader().readText()
                        404 -> ""
                        else -> null
                    }
                } finally { c.disconnect() }
            }.getOrNull()
        } ?: return
        val key = text.lineSequence().map { it.trim().lowercase() }.firstOrNull { it.isNotEmpty() && !it.startsWith("#") } ?: ""
        _linked.value = key == pub
    }

    private fun onWrap(ev: NostrEvent) {
        val k = _keys.value ?: return
        if (ev.kind != Envelope.KIND_WRAP) return
        val inner = Envelope.unwrap(k, ev) ?: return
        val p = inner.payload
        if (p.optString("t") != "dev") return
        if (_inbox.value.any { it.id == inner.id }) return
        val kind = p.optString("k")
        if (kind == "hello") {
            // not a message: the phone this account uses, for blocking phones
            val codes = p.optJSONArray("d")?.let { a -> (0 until a.length()).map { a.optString(it).lowercase() }.filter { it.length == 32 } } ?: emptyList()
            val cur = _devices.value[inner.from]
            if (cur == null || inner.createdAt >= cur.at) {
                val ch = p.optJSONArray("ch")?.let { a -> (0 until a.length()).map { a.optString(it).lowercase() }.filter { it.length == 64 } } ?: emptyList()
                _devices.value = _devices.value + (inner.from to DeviceInfo(
                    codes, p.optString("m"), p.optInt("a"), p.optString("e"), inner.createdAt,
                    p.optString("n").take(60), p.optString("em").take(16), p.optString("r"), p.optString("pa").lowercase().takeIf { it.length == 64 }.orEmpty(),
                    ch, p.optString("v"), p.optLong("j"), p.optString("lang"),
                ))
                saveLocal()
            }
            return
        }
        val m = if (kind == "verify") Msg(
            inner.id, inner.from, inner.createdAt, kind, inner.from, p.optString("n") + if (p.optString("u").isNotBlank()) " (@" + p.optString("u") + ")" else "",
            "", p.optString("text"), p.optString("v"), false,
        ) else Msg(
            inner.id, inner.from, inner.createdAt, kind, p.optString("about"), p.optString("name"),
            p.optString("why"), p.optString("text"), p.optString("v"), false,
        )
        _inbox.value = (_inbox.value + m).sortedByDescending { it.at }
        saveLocal()
    }

    fun markRead(id: String) {
        _inbox.value = _inbox.value.map { if (it.id == id) it.copy(read = true) else it }
        saveLocal()
    }

    fun deleteMsg(id: String) {
        _inbox.value = _inbox.value.filter { it.id != id }
        saveLocal()
    }

    /** reads the last published document from the relays */
    suspend fun loadDoc() {
        val k = _keys.value ?: return
        val f = JSONObject().put("kinds", JSONArray().put(KIND_DOC)).put("authors", JSONArray().put(k.pub)).put("#d", JSONArray().put(D_TAG))
        val ev = relays.query(listOf(f), 8000).filter { it.pubkey == k.pub && it.firstTag("d") == D_TAG }.maxByOrNull { it.createdAt } ?: return
        if (ev.createdAt <= _doc.value.at) return
        if (!withContext(Dispatchers.Default) { ev.verify() }) return
        _doc.value = Doc.parse(runCatching { JSONObject(ev.content) }.getOrDefault(JSONObject()), ev.createdAt)
        saveLocal()
    }

    /** signs and sends the whole document; returns how many relays accepted it */
    suspend fun publish(d: Doc): Int {
        val k = _keys.value ?: return 0
        val now = System.currentTimeMillis() / 1000
        val at = if (now <= _doc.value.at) _doc.value.at + 1 else now
        val ev = NostrEvent("", at, KIND_DOC, listOf(listOf("d", D_TAG)), d.toJson().toString())
        withContext(Dispatchers.Default) { ev.sign(k.priv) }
        val accepted = java.util.concurrent.atomic.AtomicInteger(0)
        val counter = scope.launch { relays.oks.filter { it.first == ev.id }.collect { if (it.second) accepted.incrementAndGet() } }
        kotlinx.coroutines.delay(100)
        relays.publish(ev)
        withTimeoutOrNull(6000) { while (accepted.get() < relays.connectedCount.coerceAtLeast(1)) kotlinx.coroutines.delay(150) }
        counter.cancel()
        val ok = accepted.get()
        if (ok > 0) {
            _doc.value = d.copy(at = at)
            saveLocal()
        }
        return ok
    }

    /** gives (or with null takes away) the verified symbol */
    suspend fun setVerified(pk: String, v: Ver?): Int {
        val d = _doc.value
        return publish(d.copy(verified = if (v == null) d.verified - pk else d.verified + (pk to v)))
    }

    suspend fun setBlocked(pk: String, blocked: Boolean): Int {
        val d = _doc.value
        return publish(d.copy(blocked = if (blocked) d.blocked + pk else d.blocked - pk))
    }

    /** deletes an account: its app erases everything and shows the reason; it also disappears for everybody */
    suspend fun deleteAccount(pk: String, why: String): Int = deleteAccounts(listOf(pk), why)

    /** deletes several accounts at once (a family of Monolith Kids) */
    suspend fun deleteAccounts(pks: List<String>, why: String): Int {
        val d = _doc.value
        pks.forEach { pk -> userOf(pk)?.let { u -> _gone.value = _gone.value + (pk to u) } }
        val n = publish(d.copy(deleted = d.deleted + pks.associateWith { why.trim() }, verified = d.verified - pks.toSet()))
        if (n > 0) pks.forEach { sendTo(it, JSONObject().put("k", "check")) }
        saveLocal()
        return n
    }

    /** turns a feature off (or on again) in every app */
    suspend fun setFeature(feature: String, on: Boolean): Int {
        val d = _doc.value
        return publish(d.copy(off = if (on) d.off - feature else d.off + feature))
    }

    /**
     * The same message to many accounts, one by one (each copy is encrypted for its account). [progress] gets
     * how many went so far; returns how many arrived to a relay.
     */
    suspend fun broadcast(pks: List<String>, title: String, body: String, progress: (Int) -> Unit = {}): Int {
        var ok = 0
        val all = pks.distinct()
        all.forEachIndexed { i, pk ->
            if (message(pk, title, body, record = false)) ok++
            progress(i + 1)
        }
        if (ok > 0) {
            // one line in Inviati for the whole sending
            _inbox.value = (_inbox.value + Msg(java.util.UUID.randomUUID().toString(), "", System.currentTimeMillis() / 1000, "out", "", "$ok persone", title.trim(), body.trim(), "", true))
                .sortedByDescending { it.at }
            saveLocal()
        }
        return ok
    }

    /** takes an account off the deleted list (whoever still has its recovery code can use it again) */
    suspend fun restoreAccount(pk: String): Int {
        val d = _doc.value
        return publish(d.copy(deleted = d.deleted - pk))
    }

    /** blocks or unblocks a phone (all its anonymous codes) */
    suspend fun setDeviceBlocked(codes: List<String>, why: String, blocked: Boolean): Int {
        val d = _doc.value
        val devs = if (blocked) d.devices + codes.associateWith { why.trim() } else d.devices - codes.toSet()
        return publish(d.copy(devices = devs))
    }

    /** a message to one account: it pops up on that phone as a notification */
    suspend fun message(pk: String, title: String, body: String, record: Boolean = true): Boolean {
        val id = java.util.UUID.randomUUID().toString()
        val ok = sendTo(pk, JSONObject().put("k", "msg").put("id", id).put("title", title.trim()).put("body", body.trim()))
        if (ok && record) {
            _inbox.value = (_inbox.value + Msg(id, pk, System.currentTimeMillis() / 1000, "out", pk, userOf(pk)?.name ?: "", title.trim(), body.trim(), "", true))
                .sortedByDescending { it.at }
            saveLocal()
        }
        return ok
    }

    /** sends a payload to one account, encrypted like a chat message; true when a relay took it */
    private suspend fun sendTo(pk: String, payload: JSONObject): Boolean {
        val k = _keys.value ?: return false
        payload.put("t", "dev")
        val ev = withContext(Dispatchers.Default) { Envelope.wrap(k, pk, payload, false, 30L * 86400) }
        val accepted = java.util.concurrent.atomic.AtomicInteger(0)
        val counter = scope.launch { relays.oks.filter { it.first == ev.id }.collect { if (it.second) accepted.incrementAndGet() } }
        kotlinx.coroutines.delay(100)
        relays.publish(ev)
        withTimeoutOrNull(6000) { while (accepted.get() < 1) kotlinx.coroutines.delay(150) }
        counter.cancel()
        return accepted.get() > 0
    }

    // ================================================================== directory

    suspend fun refreshUsers() {
        if (_loading.value) return
        _loading.value = true
        try {
            val all = HashMap<String, NostrEvent>()
            var until: Long? = null
            for (page in 0 until 12) {
                val f = JSONObject().put("kinds", JSONArray().put(KIND_DOC)).put("#d", JSONArray().put("monolith-profile")).put("limit", 500)
                until?.let { f.put("until", it) }
                val evs = relays.query(listOf(f), 9000)
                    .filter { it.kind == KIND_DOC && it.firstTag("d") == "monolith-profile" }
                if (evs.isEmpty()) break
                evs.forEach { e -> val cur = all[e.pubkey]; if (cur == null || e.createdAt > cur.createdAt) all[e.pubkey] = e }
                val oldest = evs.minOf { it.createdAt }
                if (until != null && oldest >= until) break
                if (evs.size < 50) break
                until = oldest - 1
            }
            val list = withContext(Dispatchers.Default) {
                all.values.filter { it.verify() }.mapNotNull { e ->
                    val o = runCatching { JSONObject(e.content) }.getOrNull() ?: return@mapNotNull null
                    // an empty entry: the account was deleted
                    if (o.optString("u").isBlank()) return@mapNotNull null
                    User(e.pubkey, o.optString("u"), o.optString("n").ifBlank { o.optString("u") }, o.optString("e").ifBlank { "🙂" }, o.optString("b"),
                        o.optString("v"), o.optLong("j"), e.createdAt)
                }.sortedByDescending { it.lastSeen }
            }
            // a deleted account may still be in the directory until its app goes online: keep its name aside
            val del = _doc.value.deleted
            list.filter { it.pk in del }.forEach { u -> _gone.value = _gone.value + (u.pk to u) }
            if (list.isNotEmpty() || _users.value.isEmpty()) _users.value = list
            _usersAt.value = System.currentTimeMillis()
            saveLocal()
        } catch (e: Throwable) {
            Log.w(tag, "users", e)
        } finally {
            _loading.value = false
        }
    }

    /** for the screenshots: fill the dashboard without going online */
    internal fun preview(k: Keys, users: List<User>, doc: Doc, inbox: List<Msg>, linked: Boolean? = true, devices: Map<String, DeviceInfo> = emptyMap(), gone: Map<String, User> = emptyMap()) {
        previewing = true
        _devices.value = devices
        _gone.value = gone
        _keys.value = k; _users.value = users; _doc.value = doc; _inbox.value = inbox; _usersAt.value = System.currentTimeMillis(); _linked.value = linked
    }

    /** an account by its code: from the directory, else as it was before deletion, else as its Kids app told */
    fun userOf(pk: String): User? = _users.value.firstOrNull { it.pk == pk } ?: _gone.value[pk] ?: _devices.value[pk]?.takeIf { it.name.isNotBlank() }?.let { d ->
        User(pk, "", d.name, d.emoji.ifBlank { "🙂" }, "", d.version, d.joined, d.at)
    }

    /** accounts of the directory that were not deleted */
    fun active(users: List<User>, doc: Doc) = users.filter { it.pk !in doc.deleted }

    /** the Monolith Kids accounts that said hello, without the deleted ones */
    fun kidsAccounts(devices: Map<String, DeviceInfo>, doc: Doc): Map<String, DeviceInfo> = devices.filter { (pk, d) -> d.isKids && pk !in doc.deleted }

    /**
     * Families of Monolith Kids: each parent with the children it lists or that name it as their parent. Children
     * whose parent never said hello come in a family without parent; accounts not set up yet stay out.
     */
    fun families(kids: Map<String, DeviceInfo>): List<Family> {
        val parents = kids.filter { it.value.role == "parent" }
        val children = kids.filter { it.value.role == "kid" }
        val out = parents.map { (pk, d) ->
            Family(pk, (d.kids.filter { it in children } + children.filter { it.value.parent == pk }.keys).distinct().sortedBy { children[it]?.name })
        }.sortedByDescending { f -> (listOf(f.parent!!) + f.kids).maxOf { kids[it]?.at ?: 0 } }
        val placed = out.flatMap { it.kids }.toSet()
        val orphans = children.keys.filter { it !in placed }
        return if (orphans.isEmpty()) out else out + orphans.groupBy { children[it]?.parent.orEmpty() }.map { (p, ks) -> Family(null, ks) }
    }

    /** the official version and build of Monolith Kids, as the download site lists it (site/data/kids.json) */
    suspend fun officialKids(): Pair<String, Int>? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL("https://raw.githubusercontent.com/$REPO/main/site/data/kids.json?t=" + System.currentTimeMillis()).openConnection() as HttpURLConnection
            c.connectTimeout = 10000; c.readTimeout = 10000
            val a = JSONArray(c.inputStream.bufferedReader().readText())
            (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optInt("build") > 0 }
                .maxWithOrNull { x, y -> compareVersions(x.optString("version"), y.optString("version")) }
                ?.let { it.optString("version") to it.optInt("build") }
        }.onFailure { Log.w(tag, "kids official", it) }.getOrNull()
    }

    fun compareVersions(a: String, b: String): Int {
        val x = a.split('.').map { it.toIntOrNull() ?: 0 }; val y = b.split('.').map { it.toIntOrNull() ?: 0 }
        return (0 until maxOf(x.size, y.size)).map { (x.getOrElse(it) { 0 }).compareTo(y.getOrElse(it) { 0 }) }.firstOrNull { it != 0 } ?: 0
    }

    /** the official version of Monolith, as the download site lists it (site/data/builds.json) */
    suspend fun officialVersion(): String? = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL("https://raw.githubusercontent.com/$REPO/main/site/data/builds.json?t=" + System.currentTimeMillis()).openConnection() as HttpURLConnection
            c.connectTimeout = 10000; c.readTimeout = 10000
            val o = JSONObject(c.inputStream.bufferedReader().readText())
            o.keys().asSequence().toList().maxWithOrNull { a, b ->
                val x = a.split('.').map { it.toIntOrNull() ?: 0 }; val y = b.split('.').map { it.toIntOrNull() ?: 0 }
                (0 until maxOf(x.size, y.size)).map { (x.getOrElse(it) { 0 }).compareTo(y.getOrElse(it) { 0 }) }.firstOrNull { it != 0 } ?: 0
            }
        }.onFailure { Log.w(tag, "official", it) }.getOrNull()
    }

    /** the builds of the app on GitHub, newest first */
    suspend fun releases(): List<Release> = withContext(Dispatchers.IO) {
        runCatching {
            val c = URL("https://api.github.com/repos/$REPO/releases?per_page=20").openConnection() as HttpURLConnection
            c.connectTimeout = 10000; c.readTimeout = 10000
            c.setRequestProperty("Accept", "application/vnd.github+json")
            val arr = JSONArray(c.inputStream.bufferedReader().readText())
            (0 until arr.length()).mapNotNull { i ->
                val r = arr.getJSONObject(i)
                val tagName = r.optString("tag_name")
                if (r.optBoolean("prerelease") || !tagName.startsWith("build-")) return@mapNotNull null
                // since 2.5.0 a build also carries Monolith Kids: take Monolith's APK
                val apk = r.optJSONArray("assets")?.let { a ->
                    val all = (0 until a.length()).map { a.getJSONObject(it) }.filter { it.optString("name").endsWith(".apk") }
                    all.firstOrNull { !it.optString("name").startsWith("Monolith-Kids-") } ?: all.firstOrNull()
                }
                    ?: return@mapNotNull null
                val version = Regex("Monolith ([0-9]+\\.[0-9]+\\.[0-9]+)").find(r.optString("name"))?.groupValues?.get(1) ?: ""
                Release(tagName, version, tagName.removePrefix("build-").toIntOrNull() ?: 0, apk.optString("browser_download_url"), r.optString("published_at").take(10))
            }
        }.onFailure { Log.w(tag, "releases", it) }.getOrDefault(emptyList())
    }

    // ================================================================== local copy

    private fun file() = File(app.filesDir, "dashboard.json")

    private fun saveLocal() {
        runCatching {
            val d = _doc.value
            val o = JSONObject()
                .put("doc", d.toJson().put("at", d.at))
                .put("inbox", JSONArray(_inbox.value.map { it.toJson() }))
                .put("users", JSONArray(_users.value.map {
                    JSONObject().put("pk", it.pk).put("u", it.username).put("n", it.name).put("e", it.emoji).put("b", it.bio)
                        .put("v", it.version).put("j", it.joined).put("s", it.lastSeen)
                }))
                .put("usersAt", _usersAt.value)
                .put("devices", JSONObject().apply { _devices.value.forEach { (pk, d) -> put(pk, d.toJson()) } })
                .put("gone", JSONArray(_gone.value.values.map {
                    JSONObject().put("pk", it.pk).put("u", it.username).put("n", it.name).put("e", it.emoji).put("v", it.version).put("j", it.joined).put("s", it.lastSeen)
                }))
            file().writeText(o.toString())
        }
    }

    private fun loadLocal() {
        runCatching {
            val o = JSONObject(file().readText())
            o.optJSONObject("doc")?.let { _doc.value = Doc.parse(it, it.optLong("at")) }
            o.optJSONArray("inbox")?.let { a -> _inbox.value = (0 until a.length()).map { Msg.fromJson(a.getJSONObject(it)) } }
            o.optJSONArray("users")?.let { a ->
                _users.value = (0 until a.length()).map { a.getJSONObject(it) }.map {
                    User(it.optString("pk"), it.optString("u"), it.optString("n"), it.optString("e"), it.optString("b"), it.optString("v"), it.optLong("j"), it.optLong("s"))
                }
            }
            _usersAt.value = o.optLong("usersAt")
            o.optJSONObject("devices")?.let { d -> _devices.value = d.keys().asSequence().associateWith { DeviceInfo.fromJson(d.getJSONObject(it)) } }
            o.optJSONArray("gone")?.let { a ->
                _gone.value = (0 until a.length()).map { a.getJSONObject(it) }.associate {
                    it.optString("pk") to User(it.optString("pk"), it.optString("u"), it.optString("n"), it.optString("e"), "", it.optString("v"), it.optLong("j"), it.optLong("s"))
                }
            }
        }
    }
}

/** keeps the developer key encrypted with a key of the phone's keystore */
class KeyVault(ctx: Context) {
    private val sp = ctx.getSharedPreferences("vault", Context.MODE_PRIVATE)
    private val alias = "monolith_dev_key"

    fun load(): Keys? = runCatching {
        val enc = sp.getString("sk", null) ?: return null
        val sk = decrypt(enc)
        Keys(sk, Hex.encode(Secp256k1.publicKey(sk)))
    }.getOrNull()

    fun save(sk: ByteArray) { sp.edit().putString("sk", encrypt(sk)).apply() }
    fun clear() { sp.edit().clear().apply() }

    private fun secretKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
        )
        return gen.generateKey()
    }

    private fun encrypt(data: ByteArray): String {
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, secretKey())
        return Base64.encodeToString(c.iv + c.doFinal(data), Base64.NO_WRAP)
    }

    private fun decrypt(s: String): ByteArray {
        val all = Base64.decode(s, Base64.NO_WRAP)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, all.copyOfRange(0, 12)))
        return c.doFinal(all.copyOfRange(12, all.size))
    }
}

class DevApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Dev.init(this)
    }
}
