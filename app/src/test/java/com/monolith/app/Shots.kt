package com.monolith.app

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.monolith.app.core.Keys
import com.monolith.app.core.Profile
import com.monolith.app.data.Birthday
import com.monolith.app.data.Friend
import com.monolith.app.data.FriendStatus
import com.monolith.app.data.Message
import com.monolith.app.data.MsgStatus
import com.monolith.app.data.Status
import com.monolith.app.ui.theme.MonolithTheme
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Screenshots of the main screens with sample data, rendered on the JVM (no phone needed).
 * Run by CI when the commit message contains [shots]; the pictures are published as a release.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "it-rIT-w400dp-h860dp-xxhdpi")
class Shots {
    @get:Rule val compose = createComposeRule()

    private val meSk = com.monolith.app.crypto.Secp256k1.generatePrivateKey()
    private fun pub(sk: ByteArray) = com.monolith.app.crypto.Hex.encode(com.monolith.app.crypto.Secp256k1.publicKey(sk))
    private fun newPub() = pub(com.monolith.app.crypto.Secp256k1.generatePrivateKey())
    private val me = pub(meSk)
    private val ada = newPub()
    private val leo = newPub()
    private val mia = newPub()
    private val tom = newPub()

    @Before
    fun seed() = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        com.monolith.app.kids.Kids.preview(com.monolith.app.kids.KidRole.NONE)
        Graph.identity.previewAs(Keys(meSk, me), Profile("christian", "Christian", "🗿", "Costruisco cose. Monolith ogni giorno."))
        val day = 86_400_000L
        val now = System.currentTimeMillis()
        val db = Graph.db
        db.friends().upsert(Friend(ada, "ada", "Ada Rossi", "🦊", "Fotografa, caffè e montagne", FriendStatus.FRIEND, now - 400 * day, lastSeen = now))
        db.friends().upsert(Friend(leo, "leo", "Leo Bianchi", "🐻", "", FriendStatus.FRIEND, now - 40 * day, lastSeen = now - 3_600_000))
        db.friends().upsert(Friend(mia, "mia", "Mia Verdi", "🌙", "Musica sempre", FriendStatus.FRIEND, now - 120 * day))
        db.friends().upsert(Friend(tom, "tom", "Tommaso", "🚲", "", FriendStatus.INCOMING, now - day))
        val texts = listOf(
            true to "Ci vediamo domani alle 9 al solito posto?",
            false to "Sì! Porto anche le foto della gita",
            true to "Perfetto 🙌",
            false to "Hai visto il tramonto ieri sera? Era incredibile, sembrava dipinto",
            true to "Sì, l'ho fotografato dal tetto",
        )
        texts.forEachIndexed { i, (out, tx) ->
            db.messages().upsert(
                Message(
                    "m$i", ada, if (out) me else ada, out, now - (texts.size - i) * 600_000L, "text", tx,
                    status = if (out) MsgStatus.READ else MsgStatus.DELIVERED,
                ),
            )
        }
        db.messages().upsert(Message("l1", leo, leo, false, now - 2 * 3_600_000L, "text", "Stasera partita?", status = MsgStatus.DELIVERED))
        db.messages().upsert(Message("n1", mia, me, true, now - day, "text", "Grazie per ieri!", status = MsgStatus.READ))
        // a long streak with Ada
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val days = (0 until 120).map { fmt.format(java.util.Date(now - it * day)) }.toSet()
        Graph.bondDays.add(ada, days)
        Graph.statuses.setMine(Status("☕", "In pausa caffè", now + 3_600_000))
        Graph.statuses.setFriend(ada, Status("📷", "In giro a fotografare", now + 3_600_000))
        Graph.birthdays.setMine(Birthday(3, 14))
        val earned = JSONObject()
        listOf("first_word", "night_owl", "first_call", "friends5", "streak7", "streak30", "streak100", "monolith", "founder", "storyteller", "winner", "pioneer")
            .forEachIndexed { i, id -> earned.put(id, now - i * day) }
        ctx.getSharedPreferences("badges", Context.MODE_PRIVATE).edit().putString("earned", earned.toString()).putBoolean("primed", true).apply()
        com.monolith.app.net.Badges.init(ctx)
        Graph.profileExtras.read(ada, JSONObject().put("cv", "mountains").put("bg", "first_word,photographer,streak100,explorer,artist,anniversary"))
        Graph.profileExtras.setCover("stars")
        Graph.profileExtras.setFeatured(listOf("streak100", "monolith", "pioneer"))
        Graph.profileExtras.read(ada, JSONObject().put("bf", "streak100,photographer"))
        val today = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
        db.agenda().upsert(com.monolith.app.data.AgendaEvent("e1", "Caffè con Ada", start = today + 9 * 3_600_000L, end = today + 10 * 3_600_000L, emoji = "☕", createdAt = now, updatedAt = now))
        db.agenda().upsert(com.monolith.app.data.AgendaEvent("e2", "Palestra", start = today + 18 * 3_600_000L + 1_800_000L, emoji = "🏋️", createdAt = now, updatedAt = now))
        db.agenda().upsert(com.monolith.app.data.AgendaEvent("e3", "Compleanno di Leo", start = today + 2 * day, allDay = true, emoji = "🎂", createdAt = now, updatedAt = now))
        // a shard with rooms, messages and a board
        val sh = JSONObject().put("id", "s1").put("n", "Montagna").put("e", "🏔️").put("o", me).put("u", now)
            .put("m", org.json.JSONArray().put(me).put(ada).put(leo).put(mia)).put("md", org.json.JSONArray().put(ada))
            .put("r", org.json.JSONArray()
                .put(JSONObject().put("id", "gen").put("n", "generale").put("v", false).put("sl", 30))
                .put(JSONObject().put("id", "gite").put("n", "gite").put("v", false).put("cat", "Uscite"))
                .put(JSONObject().put("id", "staff").put("n", "organizzatori").put("v", false).put("pm", org.json.JSONArray().put(me).put(ada)))
                .put(JSONObject().put("id", "voce").put("n", "chiacchiere").put("v", true))
                .put(JSONObject().put("id", "diario").put("n", "diario").put("v", false).put("fo", true).put("cat", "Uscite")))
            .put("wl", "Benvenuti! Qui organizziamo le uscite in montagna.")
            .put("rl", org.json.JSONArray()
                .put(JSONObject().put("id", "r1").put("n", "Guida").put("c", "forest").put("m", true).put("a", true))
                .put(JSONObject().put("id", "r2").put("n", "Fotografa").put("c", "sunset").put("m", false).put("a", false)))
            .put("rof", JSONObject().put(ada, org.json.JSONArray().put("r1")).put(mia, org.json.JSONArray().put("r2")))
            .put("rules", "1. Gentilezza prima di tutto\n2. Niente pubblicità\n3. Le uscite si confermano in #gite")
            .put("wd", org.json.JSONArray().put("spam")).put("sp", true)
            .put("lg", org.json.JSONArray()
                .put(JSONObject().put("id", "l1").put("at", now - 3_600_000L).put("by", ada).put("k", "del").put("w", tom).put("x", "#generale"))
                .put(JSONObject().put("id", "l2").put("at", now - 2 * day).put("by", me).put("k", "role").put("w", mia).put("x", "Fotografa"))
                .put(JSONObject().put("id", "l3").put("at", now - 3 * day).put("by", me).put("k", "slow").put("x", "30 s"))
                .put(JSONObject().put("id", "l4").put("at", now - 4 * day).put("by", me).put("k", "mod").put("w", ada)))
            .put("tt", JSONObject().put(ada, "Guida"))
            .put("nb", org.json.JSONArray().put(JSONObject().put("id", "n1").put("x", "Sabato: ritrovo alle 7 al parcheggio").put("by", ada).put("at", now)))
        java.io.File(ctx.filesDir, "shards.json").writeText(org.json.JSONArray().put(sh).toString())
        Graph.shards = com.monolith.app.net.ShardManager(ctx, Graph.scope)
        s1Extras(now, day)
        val gid = "shard.s1.gen"
        db.groups().upsert(com.monolith.app.data.Group(gid, "Montagna · #generale", "🏔️", listOf(me, ada, leo, mia).joinToString(","), me, now))
        listOf(ada to "Chi viene sabato?", leo to "Io ci sono!", me to "Porto il thermos ☕", mia to "Ci sono anche io, ma arrivo alle 8").forEachIndexed { i, (who, tx) ->
            db.messages().upsert(Message("g$i", "g:$gid", who, who == me, now - (4 - i) * 300_000L, "text", tx, status = MsgStatus.READ))
        }
        // a shard for everyone, made by Ada (verified developer): I'm a member like everyone else
        val hub = JSONObject().put("id", "hub1").put("n", "Monolith").put("e", "🗿").put("o", ada).put("u", now)
            .put("m", org.json.JSONArray().put(ada)).put("op", true).put("k", "ab".repeat(32))
            .put("ds", "Lo Shard di tutta la community: annunci, idee e chiacchiere.")
            .put("r", org.json.JSONArray()
                .put(JSONObject().put("id", "ann").put("n", "annunci").put("v", false).put("ro", true))
                .put(JSONObject().put("id", "gen").put("n", "generale").put("v", false))
                .put(JSONObject().put("id", "idee").put("n", "idee").put("v", false)))
            .put("wl", "Benvenuti! Leggete #annunci per le novità.")
            .put("nb", org.json.JSONArray().put(JSONObject().put("id", "n1").put("x", "Regole: gentilezza prima di tutto, niente spam").put("by", ada).put("at", now)))
        java.io.File(ctx.filesDir, "shards.json").writeText(org.json.JSONArray().put(sh).put(hub).toString())
        Graph.shards = com.monolith.app.net.ShardManager(ctx, Graph.scope)
        ctx.getSharedPreferences("shard_tab", Context.MODE_PRIVATE).edit().putString("last", "s1").commit()
        listOf("ann" to "annunci", "gen" to "generale", "idee" to "idee").forEach { (rid, rn) ->
            db.groups().upsert(com.monolith.app.data.Group("shard.hub1.$rid", "Monolith · #$rn", "🗿", ada, ada, now))
        }
        db.messages().upsert(Message("h1", "g:shard.hub1.ann", ada, false, now - 7_200_000L, "text", "Benvenuti nello Shard di Monolith! Qui trovate le novità di ogni versione.", status = MsgStatus.READ))
        db.messages().upsert(Message("h2", "g:shard.hub1.ann", ada, false, now - 600_000L, "text", "@tutti è uscita la 2.8.0: gruppi con link, colori e i tag evidenziati. Raccontatemi cosa ne pensate in #generale", extra = JSONObject().put("all", true).toString(), status = MsgStatus.DELIVERED))
        db.messages().upsert(Message("h3", "g:shard.hub1.gen", mia, false, now - 300_000L, "text", "Il colore del gruppo è bellissimo 😍", status = MsgStatus.DELIVERED))
        // a group with description, administrators, a link and its own colours
        db.groups().upsert(com.monolith.app.data.Group("g1", "Calcetto del giovedì", "⚽", listOf(me, ada, leo, mia).joinToString(","), me, now - 30 * day))
        Graph.groupMeta.put(com.monolith.app.data.GroupMeta(
            "g1", desc = "Ogni giovedì alle 21 al campo comunale. Chi non può lo scrive entro mercoledì!",
            admins = listOf(ada), addAll = true, link = "Qx7Lm2Pa9Rt4Kw8N", approve = true, color = "ocean", cover = "grid",
            titles = mapOf(leo to "Portiere"), reactions = listOf("⚽", "🔥", "👍", "😂", "🙌", "😢", "🍕"), updatedAt = now,
        ))
        listOf(
            Triple(ada, "@Christian porti tu il pallone?", JSONObject().put("mn", org.json.JSONArray().put(me))),
            Triple(leo, "Ci sono! Il campo 2 è libero, ho prenotato", null),
            Triple(me, "Perfetto, porto anche le pettorine", null),
            Triple(mia, "@tutti stasera si gioca alle 21 in punto", JSONObject().put("all", true)),
        ).forEachIndexed { i, (who, tx, ex) ->
            db.messages().upsert(Message("c$i", "g:g1", who, who == me, now - (4 - i) * 400_000L, "text", tx, extra = ex?.toString(), status = if (who == me) MsgStatus.READ else MsgStatus.DELIVERED))
        }
        Graph.joinAsks.add("g:g1", tom, "Tommaso", "🚲", "⚽ Calcetto del giovedì")
        Thread.sleep(300)
    }

    /** a small picture, as a base64 JPEG (for video thumbnails) */
    private fun thumb(w: Int, h: Int): String {
        val b = android.graphics.Bitmap.createBitmap(w, h, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(b)
        val p = android.graphics.Paint()
        p.shader = android.graphics.LinearGradient(0f, 0f, 0f, h.toFloat(), 0xFF2B4C7E.toInt(), 0xFFE9A15B.toInt(), android.graphics.Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), p)
        p.shader = null; p.color = 0xFF1C2B22.toInt()
        val path = android.graphics.Path().apply { moveTo(0f, h * 0.8f); lineTo(w * 0.3f, h * 0.45f); lineTo(w * 0.5f, h * 0.65f); lineTo(w * 0.75f, h * 0.35f); lineTo(w.toFloat(), h * 0.7f); lineTo(w.toFloat(), h.toFloat()); lineTo(0f, h.toFloat()); close() }
        c.drawPath(path, p)
        val out = java.io.ByteArrayOutputStream()
        b.compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, out)
        return java.util.Base64.getEncoder().encodeToString(out.toByteArray())
    }

    /** 2.9.0: forum posts in the shard, and a rich chat with Leo: formatting, a file, a video, a thread */
    private fun s1Extras(now: Long, day: Long) = runBlocking {
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        val db = Graph.db
        db.groups().upsert(com.monolith.app.data.Group("shard.s1.diario", "Montagna · #diario", "🏔️", listOf(me, ada, leo, mia).joinToString(","), me, now))
        listOf(
            Triple("p1", ada, "Monte Rosa, giro dei rifugi" to "Due giorni, 1800 m di dislivello. Foto e traccia qui sotto."),
            Triple("p2", leo, "Lago di Braies all'alba" to "Partenza alle 4, ma ne vale la pena."),
            Triple("p3", mia, "Consigli per gli scarponi?" to "Cerco qualcosa di leggero per l'estate."),
        ).forEachIndexed { i, (id, who, tp) ->
            db.messages().upsert(Message(id, "g:shard.s1.diario", who, who == me, now - (3 - i) * day, "text", tp.second, extra = JSONObject().put("tt", tp.first).toString(), status = MsgStatus.READ))
        }
        listOf(leo to "Che spettacolo!", me to "La prossima volta vengo anche io", mia to "Salvata la traccia 🙌").forEachIndexed { i, (who, tx) ->
            db.messages().upsert(Message("p1r$i", "g:shard.s1.diario", who, who == me, now - 2 * day + (i + 1) * 3_600_000L, "text", tx, extra = JSONObject().put("th", "p1").toString(), status = MsgStatus.READ))
        }
        val dir = java.io.File(ctx.filesDir, "media").apply { mkdirs() }
        val pdf = java.io.File(dir, "percorso.pdf").apply { writeBytes(ByteArray(2048)) }
        val vid = java.io.File(dir, "cascata.mp4").apply { writeBytes(ByteArray(2048)) }
        val t0 = now - 3 * 3_600_000L
        db.messages().upsert(Message("r1", leo, leo, false, t0, "text", "*Sabato* si parte alle _7 in punto_: porta ~la tenda~ il sacco a pelo. Ritrovo in `piazza Duomo`, poi ||sorpresa sul lago||", status = MsgStatus.READ))
        db.messages().upsert(Message("r2", leo, me, true, t0 + 60_000L, "file", "", mediaPath = pdf.path, extra = JSONObject().put("name", "Percorso-sentiero.pdf").put("size", 482_000).put("mime", "application/pdf").toString(), status = MsgStatus.READ))
        db.messages().upsert(Message("r3", leo, leo, false, t0 + 120_000L, "video", "La cascata dell'anno scorso", mediaPath = vid.path, extra = JSONObject().put("w", 1280).put("h", 720).put("dur", 42_000).put("size", 5_200_000).put("tb", thumb(360, 202)).toString(), status = MsgStatus.READ))
        db.messages().upsert(Message("r4", leo, me, true, t0 + 180_000L, "text", "Chi porta il fornelletto?", status = MsgStatus.READ))
        db.messages().upsert(Message("r5", leo, leo, false, t0 + 240_000L, "text", "Ci penso io 🔥", extra = JSONObject().put("th", "r4").toString(), status = MsgStatus.READ))
        db.messages().upsert(Message("r6", leo, me, true, t0 + 300_000L, "text", "Grande, allora io porto il caffè", extra = JSONObject().put("th", "r4").toString(), status = MsgStatus.READ))
        db.messages().upsert(Message("r7", leo, leo, false, t0 + 360_000L, "text", "Ok! Ci vediamo sabato", status = MsgStatus.DELIVERED))
    }

    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun shot(name: String, dark: Boolean = false, palette: String = "mono", act: (() -> Unit)? = null, content: @Composable (NavHostController) -> Unit) {
        compose.setContent {
            MonolithTheme(if (dark) 2 else 1, palette) {
                // like MainActivity: a surface gives the right text colour in dark mode
                androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    val nav = rememberNavController()
                    NavHost(nav, "s") {
                        composable("s") { content(nav) }
                        composable("x") { }
                    }
                }
            }
        }
        // room loads on its own threads: give it time, then let the animations end
        settle()
        if (act != null) {
            act()
            settle()
        }
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/shots/$name.png")
    }

    private fun settle() {
        repeat(4) { Thread.sleep(250); compose.waitForIdle() }
        compose.mainClock.advanceTimeBy(3000)
        compose.waitForIdle()
    }

    private fun click(text: String) = compose.onAllNodesWithText(text, substring = false, useUnmergedTree = true).onFirst().performClick()

    @Test fun home_agenda() = shot("01_home_agenda") { com.monolith.app.ui.HomeScreen(it, 0) {} }
    @Test fun home_chat() = shot("02_home_chat") { com.monolith.app.ui.HomeScreen(it, 1) {} }
    @Test fun home_friends() = shot("03_home_friends") { com.monolith.app.ui.HomeScreen(it, 3) {} }
    @Test fun home_shards() = shot("04_home_shards") { com.monolith.app.ui.HomeScreen(it, 4) {} }
    @Config(qualifiers = "+h1500dp") @Test fun profile_mine() = shot("05_profile_mine") { com.monolith.app.ui.screens.ProfileScreen(it, me) }
    @Config(qualifiers = "+h1500dp") @Test fun profile_friend() = shot("06_profile_friend") { com.monolith.app.ui.screens.ProfileScreen(it, ada) }
    @Test fun profile_friend_dark() = shot("07_profile_friend_dark", dark = true) { com.monolith.app.ui.screens.ProfileScreen(it, ada) }
    @Config(qualifiers = "+h2900dp") @Test fun settings() = shot("08_settings") { com.monolith.app.ui.screens.SettingsScreen(it) }
    @Config(qualifiers = "+h1900dp") @Test fun edit_profile() = shot("12_edit_profile") { com.monolith.app.ui.screens.EditProfileScreen(it) }
    @Test fun story_sheet() = shot("13_story_sheet", act = { click("Nuova storia") }) { com.monolith.app.ui.screens.ProfileScreen(it, me) }
    @Test fun badges_sheet() = shot("14_badges_sheet", act = { click("Vedi tutti") }) { com.monolith.app.ui.screens.ProfileScreen(it, me) }
    @Test fun agenda_lists() = shot("15_agenda_lists", act = { click("Liste") }) { com.monolith.app.ui.HomeScreen(it, 0) {} }
    @Test fun agenda_expenses() = shot("16_agenda_expenses", act = { click("Spese") }) { com.monolith.app.ui.HomeScreen(it, 0) {} }
    @Test fun agenda_albums() = shot("17_agenda_albums", act = { click("Album") }) { com.monolith.app.ui.HomeScreen(it, 0) {} }
    @Test fun agenda_habits() = shot("18_agenda_habits", act = { click("Abitudini") }) { com.monolith.app.ui.HomeScreen(it, 0) {} }
    @Test fun agenda_month() = shot("19_agenda_dark", dark = true) { com.monolith.app.ui.HomeScreen(it, 0) {} }
    @Test fun chat_dark() = shot("20_chat_dark", dark = true) { com.monolith.app.ui.screens.ChatScreen(it, ada) }
    @Test fun chat_attach() = shot("21_chat_attach", act = { compose.onAllNodesWithContentDescription("Allega").onFirst().performClick() }) { com.monolith.app.ui.screens.ChatScreen(it, ada) }
    @Test fun event_editor() = shot("22_event_editor") { com.monolith.app.ui.screens.EventEditorScreen(it, "e1", 0L) }
    @Test fun shard() = shot("25_shard") { com.monolith.app.ui.HomeScreen(it, 4) {} }
    @Test fun onboarding() = shot("26_onboarding") { com.monolith.app.ui.screens.OnboardingFlow() }
    @Test fun film() = shot("27_film", act = { compose.mainClock.advanceTimeBy(4300L * 6) }) { com.monolith.app.ui.screens.FeatureFilm(onDone = {}) }
    @Test fun credits() = shot("28_credits") { com.monolith.app.ui.screens.CreditsScreen(it) }
    @Test fun list_new() = shot("29_list_new") { com.monolith.app.ui.screens.ListDetailScreen(it, "new") }
    @Test fun new_group() = shot("30_new_group") { com.monolith.app.ui.screens.NewGroupScreen(it) }
    @Test fun diary() = shot("31_diary") { com.monolith.app.ui.screens.DiaryScreen(it) }
    @Test fun permissions() = shot("32_permissions") { com.monolith.app.ui.screens.PermissionsScreen(first = true) {} }
    @Test fun chat_list_dark() = shot("33_chat_list_dark", dark = true) { com.monolith.app.ui.HomeScreen(it, 1) {} }
    @Test fun friends_dark() = shot("34_friends_dark", dark = true) { com.monolith.app.ui.HomeScreen(it, 3) {} }
    @Test fun group_chat() = shot("35_shard_room") { com.monolith.app.ui.screens.ChatScreen(it, "g:shard.s1.gen") }
    @Test fun journal() = shot("23_journal") { com.monolith.app.ui.screens.JournalScreen(it) }
    @Test fun sounds() = shot("24_sounds") { com.monolith.app.ui.screens.SoundsScreen(it) }
    @Test fun badges() = shot("10_badges") { BadgeBoard(false) }
    @Test fun badges_dark() = shot("11_badges_dark", dark = true) { BadgeBoard(true) }
    @Test fun chat() = shot("09_chat") { com.monolith.app.ui.screens.ChatScreen(it, ada) }

    // ---- 2.4.0: colours, calls, audio, developer channel
    @Config(qualifiers = "+h1300dp") @Test fun themes() = shot("36_themes") { ThemeBoard() }
    @Config(qualifiers = "+h1300dp") @Test fun themes_dark() = shot("37_themes_dark", dark = true) { ThemeBoard() }
    @Test fun home_ocean() = shot("38_home_ocean", palette = "ocean") { com.monolith.app.ui.HomeScreen(it, 1) {} }
    @Test fun chat_rose_dark() = shot("39_chat_rose_dark", dark = true, palette = "rose") { com.monolith.app.ui.screens.ChatScreen(it, ada) }
    @Test fun agenda_forest() = shot("40_agenda_forest", palette = "forest") { com.monolith.app.ui.HomeScreen(it, 0) {} }
    @Config(qualifiers = "+h2900dp") @Test fun settings_sunset() = shot("41_settings_sunset", palette = "sunset") { com.monolith.app.ui.screens.SettingsScreen(it) }
    @Test fun call_voice() = shot("42_call_voice") { voiceCall(); com.monolith.app.ui.screens.CallContent(Graph.calls.state.value) }
    @Test fun call_audio_sheet() = shot("43_call_audio", act = { click("AirPods Pro") }) { voiceCall(); com.monolith.app.ui.screens.CallContent(Graph.calls.state.value) }
    @Test fun call_more() = shot("44_call_more", act = { click("Altro") }) { voiceCall(); com.monolith.app.ui.screens.CallContent(Graph.calls.state.value) }
    @Test fun call_room() = shot("45_call_room") { roomCall(); com.monolith.app.ui.screens.CallContent(Graph.calls.state.value) }
    @Test fun call_incoming() = shot("46_call_incoming") {
        Graph.calls.preview(com.monolith.app.rtc.CallUi(phase = com.monolith.app.rtc.CallPhase.INCOMING, cid = "c1", caller = ada, members = listOf(me, ada), peer = ada, video = true))
        com.monolith.app.ui.screens.CallContent(Graph.calls.state.value)
    }
    @Test fun dev_news() = shot("47_dev_news") {
        Graph.dev.preview(com.monolith.app.net.DevState(active = true, news = com.monolith.app.net.DevNews("n1", "Benvenuti nella 2.4", "Temi di colore, chiamate nuove e cuffie Bluetooth. Grazie a tutti per le idee!", "")))
        com.monolith.app.ui.HomeScreen(it, 1) {}
        com.monolith.app.ui.screens.DevOverlays()
    }
    @Test fun dev_update() = shot("48_dev_update") {
        Graph.dev.preview(com.monolith.app.net.DevState(active = true, latest = "9.0.0", min = "9.0.0"))
        com.monolith.app.ui.screens.DevOverlays()
    }

    @Test fun verified_profile() = shot("49_verified_profile") { verified(); com.monolith.app.ui.screens.ProfileScreen(it, ada) }
    @Test fun verified_chats() = shot("50_verified_chats") { verified(); com.monolith.app.ui.HomeScreen(it, 1) {} }
    // ---- Monolith Kids
    @Test fun kids_roles() = shot("52_kids_roles") { com.monolith.app.kids.RoleChoice {} }
    @Test fun kids_pair() = shot("53_kids_pair") { kidsKid(paired = false); com.monolith.app.kids.KidPairScreen() }
    @Test fun kids_parent_home() = shot("54_kids_parent_home") { kidsParent(); com.monolith.app.ui.HomeScreen(it, 5) {} }
    @Config(qualifiers = "+h1500dp") @Test fun kids_child_messages() = shot("55_kids_child_messages") { kidsParent(); com.monolith.app.kids.ChildScreen(it, kid, 0) }
    @Config(qualifiers = "+h1500dp") @Test fun kids_child_agenda() = shot("56_kids_child_agenda") { kidsParent(); com.monolith.app.kids.ChildScreen(it, kid, 1) }
    @Config(qualifiers = "+h1500dp") @Test fun kids_child_contacts() = shot("57_kids_child_contacts") { kidsParent(); com.monolith.app.kids.ChildScreen(it, kid, 2) }
    @Config(qualifiers = "+h1700dp") @Test fun kids_child_rules() = shot("58_kids_child_rules") { kidsParent(); com.monolith.app.kids.ChildScreen(it, kid, 3) }
    @Test fun kids_child_chat() = shot("59_kids_child_chat", act = { click("Ada Rossi") }) { kidsParent(); com.monolith.app.kids.ChildScreen(it, kid, 0) }
    @Test fun kids_kid_friends() = shot("60_kids_kid_friends") { kidsKid(); com.monolith.app.ui.HomeScreen(it, 3) {} }
    @Test fun kids_kid_chat_paused() = shot("61_kids_kid_paused") { kidsKid(com.monolith.app.kids.KidRules(chat = false)); com.monolith.app.ui.screens.ChatScreen(it, ada) }
    @Test fun kids_kid_quiet() = shot("62_kids_kid_quiet") { com.monolith.app.kids.QuietWall("Mamma", 7 * 60) {} }
    @Config(qualifiers = "+h2200dp") @Test fun kids_kid_settings() = shot("63_kids_kid_settings") { kidsKid(); com.monolith.app.ui.screens.SettingsScreen(it) }

    // ---- the developer's powers, on the phones that receive them
    @Test fun dev_message() = shot("64_dev_message") {
        com.monolith.app.ui.screens.DevMessageDialog(com.monolith.app.net.DevMsg("1", "Grazie!", "Il tema viola arriva nella prossima versione. Intanto prova Lavanda in Impostazioni → Colori.", System.currentTimeMillis())) {}
    }
    @Config(qualifiers = "+h2400dp") @Test fun group_info() = shot("70_group_info") { com.monolith.app.ui.screens.GroupInfoScreen(it, "g1") }
    @Test fun group_tags() = shot("71_group_tags") { com.monolith.app.ui.screens.ChatScreen(it, "g:g1") }
    @Test fun open_shard() = shot("72_open_shard") { com.monolith.app.ui.screens.ShardScreen(it, "hub1") }
    @Test fun open_room() = shot("73_open_room") { com.monolith.app.ui.screens.ChatScreen(it, "g:shard.hub1.ann") }
    @Test fun join_card() = shot("74_join_card") {
        androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize().padding(24.dp)) {
            androidx.compose.material3.Surface(shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp), color = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHigh) {
                androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(24.dp)) {
                    com.monolith.app.ui.screens.JoinCardContent(
                        com.monolith.app.net.InviteCard("g", "g9", "Fotografi di Roma", "📷", "Uscite fotografiche ogni domenica mattina, per tutti i livelli.", 23, listOf(ada), true, "city", "sunset"),
                        inside = false, sent = false,
                    )
                }
            }
        }
    }
    @Test fun new_shard_dev() = shot("75_new_shard_dev") {
        Graph.dev.preview(com.monolith.app.net.DevState(active = true, verified = mapOf(me to com.monolith.app.net.Verified("Sviluppatore", "seal", "blue"))))
        com.monolith.app.ui.screens.ShardEditSheet(null, onClose = {})
    }
    @Config(qualifiers = "+h2400dp") @Test fun group_info_dark() = shot("76_group_info_dark", dark = true) { com.monolith.app.ui.screens.GroupInfoScreen(it, "g1") }
    // ---- 2.9.0
    @Config(qualifiers = "+h1100dp") @Test fun chat_rich() = shot("77_chat_rich") { com.monolith.app.ui.screens.ChatScreen(it, leo) }
    @Test fun chat_thread() = shot("78_chat_thread") { com.monolith.app.ui.screens.ThreadScreen(it, leo, "r4") }
    @Test fun chat_folders() = shot("79_chat_folders") {
        Graph.chatOrg.setPinned(ada, true); Graph.chatOrg.setUnread(mia, true); Graph.drafts.set(leo, "Ci vediamo dopo la partita")
        com.monolith.app.ui.HomeScreen(it, 1) {}
    }
    @Test fun chat_media() = shot("80_chat_media", act = { click("File · 1") }) { com.monolith.app.ui.screens.ChatMediaScreen(it, leo, false) }
    @Test fun chat_search() = shot("81_chat_search") { com.monolith.app.ui.screens.ChatMediaScreen(it, leo, true) }
    @Test fun forum() = shot("82_forum") { com.monolith.app.ui.screens.ChatScreen(it, "g:shard.s1.diario") }
    @Config(qualifiers = "+h1500dp") @Test fun shard_new() = shot("83_shard_new") { com.monolith.app.ui.screens.ShardScreen(it, "s1") }
    @Test fun shard_stats() = shot("84_shard_stats") { ShardSheet { s, names -> com.monolith.app.ui.screens.ShardStatsSheet(s, names) {} } }
    @Test fun shard_log() = shot("85_shard_log") { ShardSheet { s, names -> com.monolith.app.ui.screens.ModLogSheet(s, names) {} } }
    @Test fun shard_roles() = shot("86_shard_roles") { ShardSheet { s, _ -> com.monolith.app.ui.screens.RolesSheet(s) {} } }
    @Test fun duo_left() = shot("87_duo_left", dark = true) {
        com.monolith.app.net.Duo.preview(com.monolith.app.net.Duo.State(ada, true, 68f, 148f, com.monolith.app.net.Duo.Layout(63.5f, 6f, 68f, 148f, true)))
        com.monolith.app.ui.screens.DuoScreen(it, ada)
    }
    @Test fun duo_right() = shot("88_duo_right", dark = true) {
        com.monolith.app.net.Duo.preview(com.monolith.app.net.Duo.State(ada, true, 63.5f, 136f, com.monolith.app.net.Duo.Layout(-63.5f, -6f, 63.5f, 136f, false)))
        com.monolith.app.ui.screens.DuoScreen(it, ada)
    }
    @Test fun concert_lobby() = shot("89_concert_lobby") {
        com.monolith.app.net.Concert.preview(com.monolith.app.net.Concert.State("g:g1", me, 1, listOf(me, ada, leo, mia)))
        com.monolith.app.ui.screens.ConcertScreen(it, "g:g1")
    }
    @Test fun concert_stage() = shot("90_concert_stage") {
        com.monolith.app.net.Concert.preview(com.monolith.app.net.Concert.State("g:g1", ada, 0, listOf(ada, me, leo), System.currentTimeMillis() - 6_050L, true))
        com.monolith.app.ui.screens.ConcertScreen(it, "g:g1")
    }
    @Test fun monolith_levels() = shot("91_monolith_levels") { StoneBoard() }
    @Test fun film_chatorg() = shot("92_film_chat") { com.monolith.app.ui.screens.FeatureFilm(onDone = {}, preview = 3) }
    @Test fun film_duo() = shot("93_film_duo") { com.monolith.app.ui.screens.FeatureFilm(onDone = {}, preview = 13) }
    @Test fun film_concert() = shot("94_film_concert") { com.monolith.app.ui.screens.FeatureFilm(onDone = {}, preview = 14) }

    @Composable
    private fun ShardSheet(content: @Composable (com.monolith.app.net.Shard, Map<String, Friend>) -> Unit) {
        val people by androidx.compose.runtime.remember { Graph.db.friends().all() }.collectAsState(initial = emptyList())
        val s = Graph.shards.get("s1") ?: return
        com.monolith.app.ui.screens.ShardScreen(rememberNavController(), "s1")
        content(s, people.associateBy { it.pubkey })
    }

    @Composable
    private fun StoneBoard() {
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.fillMaxSize().padding(16.dp)) {
            androidx.compose.material3.Text("Il monolite del gruppo", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            for (row in listOf(0..3, 4..6)) androidx.compose.foundation.layout.Row {
                for (l in row) androidx.compose.foundation.layout.Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                    com.monolith.app.ui.components.MonolithFigure(l, if (l == 5) 0.9f else 0.3f, 0, androidx.compose.ui.Modifier.padding(4.dp).height(140.dp).width(84.dp))
                    androidx.compose.material3.Text(com.monolith.app.ui.components.GroupStone.LEVELS[l].second, style = androidx.compose.material3.MaterialTheme.typography.labelMedium)
                }
            }
            androidx.compose.foundation.layout.Row {
                for (c in 1..3) com.monolith.app.ui.components.MonolithFigure(4, 0f, c, androidx.compose.ui.Modifier.padding(4.dp).height(140.dp).width(84.dp))
            }
            com.monolith.app.ui.components.GroupMonolithCard("g:g1")
        }
    }
    // ---- 2.10.0
    @Test fun translate() {
        val now = System.currentTimeMillis()
        runBlocking { Graph.db.messages().upsert(Message("tr1", leo, leo, false, now - 60_000L, "text", "Are you coming tonight? We'll be at the lake around 8, bring the guitar!", status = MsgStatus.READ)) }
        com.monolith.app.net.Translate.shown["tr1"] = com.monolith.app.net.Translate.Outcome.Done("Vieni stasera? Saremo al lago verso le 8, porta la chitarra!", "en")
        shot("95_translate") { com.monolith.app.ui.screens.ChatScreen(it, leo) }
        com.monolith.app.net.Translate.clear()
    }
    @Test fun group_month() = shot("96_group_month") { com.monolith.app.ui.screens.GroupMonthScreen(it, "g1", 0) }
    @Config(qualifiers = "+h1300dp") @Test fun missions_kid() = shot("97_missions_kid") {
        kidsKid()
        val now = System.currentTimeMillis()
        com.monolith.app.kids.Kids.preview(
            com.monolith.app.kids.KidRole.KID, parent = com.monolith.app.kids.KContact(mom, "Mamma", "👩"),
            missions = listOf(
                com.monolith.app.kids.Mission("m1", "Riordinare la camera", 3, "daily", createdAt = now),
                com.monolith.app.kids.Mission("m2", "Fare i compiti", 2, "daily", doneAt = now - 600_000L, createdAt = now),
                com.monolith.app.kids.Mission("m3", "Leggere per 20 minuti", 1, "daily", doneAt = now - 7_200_000L, okAt = now - 3_600_000L, createdAt = now),
            ),
            stars = 14, reward = com.monolith.app.kids.Reward("Gita al parco acquatico", 20),
        )
        com.monolith.app.kids.MissionsScreen(it)
    }
    @Config(qualifiers = "+h1300dp") @Test fun missions_parent() = shot("98_missions_parent") { kidsParent(); com.monolith.app.kids.KidMissionsScreen(it, kid) }
    @Test fun kids_agenda_missions() = shot("99_kids_agenda_missions") {
        kidsKid()
        val now = System.currentTimeMillis()
        com.monolith.app.kids.Kids.preview(
            com.monolith.app.kids.KidRole.KID, parent = com.monolith.app.kids.KContact(mom, "Mamma", "👩"),
            missions = listOf(com.monolith.app.kids.Mission("m1", "Riordinare la camera", 3, "daily", createdAt = now), com.monolith.app.kids.Mission("m2", "Fare i compiti", 2, "daily", createdAt = now)),
            stars = 14,
        )
        com.monolith.app.ui.HomeScreen(it, 0) {}
    }
    @Test fun feature_off() {
        Graph.dev.preview(com.monolith.app.net.DevState(active = true, off = setOf("duo")))
        shot("100_feature_off") { com.monolith.app.ui.screens.DuoScreen(it, ada) }
        Graph.dev.preview(com.monolith.app.net.DevState())
    }
    @Test fun film_month() = shot("101_film_month") { com.monolith.app.ui.screens.FeatureFilm(onDone = {}, preview = 12) }
    @Test fun film_web() = shot("102_film_web") { com.monolith.app.ui.screens.FeatureFilm(onDone = {}, preview = 15) }
    @Test fun linked_devices() {
        Graph.linked.clear()
        Graph.linked.add("a1b2c3d4e5f60718", "Chrome · Windows")
        Graph.linked.add("0f1e2d3c4b5a6978", "Safari · iPhone")
        shot("103_linked_devices") { com.monolith.app.ui.screens.LinkedDevicesScreen(it) }
        Graph.linked.clear()
    }
    @Test fun linked_devices_empty() { Graph.linked.clear(); shot("104_linked_empty", dark = true) { com.monolith.app.ui.screens.LinkedDevicesScreen(it) } }
    @Test fun dev_update_wall() = shot("69_update_wall") { com.monolith.app.ui.screens.UpdateWallContent(onBackup = {}) {} }
    @Test fun dev_device_wall() = shot("65_device_wall") { com.monolith.app.ui.screens.DeviceWallContent("Account multipli per spam", true) {} }
    @Test fun dev_deleted() = shot("66_dev_deleted") { com.monolith.app.ui.screens.DeletedNoticeDialog("Spam ripetuto nei gruppi") {} }
    @Test fun kids_pair_confirm() = shot("67_kids_pair_confirm") {
        kidsKid(paired = false)
        com.monolith.app.kids.Kids.preview(com.monolith.app.kids.KidRole.KID, pending = com.monolith.app.kids.PairAsk(mom, "Mamma", "👩", ""))
        com.monolith.app.kids.KidPairScreen()
    }
    @Test fun kids_code() = shot("68_kids_code") { kidsParent(); com.monolith.app.kids.PairCodeDialog(com.monolith.app.kids.PairAsk(kid, "Sofia", "🐰", "")) {} }

    private val kid = newPub()
    private val mom = newPub()

    private fun kidsParent() {
        val now = System.currentTimeMillis()
        val day = 86_400_000L
        val today = java.util.Calendar.getInstance().apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
        val child = com.monolith.app.kids.Child(
            kid, "Sofia", "🐰", now - 30 * day,
            rules = com.monolith.app.kids.KidRules(video = false, quietFrom = 21 * 60, quietTo = 7 * 60),
            contacts = listOf(com.monolith.app.kids.KContact(ada, "Ada Rossi", "🦊", "ada"), com.monolith.app.kids.KContact(leo, "Leo Bianchi", "🐻", "leo")),
            pending = listOf(com.monolith.app.kids.KContact(mia, "Mia Verdi", "🌙", "mia", "qr")),
            events = listOf(
                com.monolith.app.kids.KidEvent("k1", "Scuola", "🏫", today + day + 8 * 3_600_000L, null, false, ""),
                com.monolith.app.kids.KidEvent("k2", "Lezione di piano", "🎹", today + day + 17 * 3_600_000L, null, false, ""),
                com.monolith.app.kids.KidEvent("k3", "Festa di Leo", "🎂", today + 3 * day, null, true, ""),
            ),
            battery = 76, charging = false, seenAt = now - 120_000, version = "1.0.0",
            missions = listOf(
                com.monolith.app.kids.Mission("m1", "Riordinare la camera", 3, "daily", doneAt = now - 20 * 60_000L, createdAt = now - 5 * day),
                com.monolith.app.kids.Mission("m2", "Fare i compiti", 2, "daily", createdAt = now - 5 * day),
                com.monolith.app.kids.Mission("m3", "Leggere per 20 minuti", 1, "daily", doneAt = now - 3 * 3_600_000L, okAt = now - 2 * 3_600_000L, createdAt = now - 5 * day),
                com.monolith.app.kids.Mission("m4", "Aiutare a sistemare il garage", 5, "once", createdAt = now - day),
            ),
            stars = 14, reward = com.monolith.app.kids.Reward("Gita al parco acquatico", 20), given = 1,
        )
        val m = 60_000L
        val mirror = listOf(
            com.monolith.app.kids.MirrorMsg("x1", ada, "Ada Rossi", ada, false, now - 50 * m, "text", "Ciao Sofia! Domani vieni al parco?"),
            com.monolith.app.kids.MirrorMsg("x2", ada, "Ada Rossi", kid, true, now - 48 * m, "text", "Sì! Chiedo alla mamma"),
            com.monolith.app.kids.MirrorMsg("x3", ada, "Ada Rossi", ada, false, now - 40 * m, "photo", "Guarda il mio disegno"),
            com.monolith.app.kids.MirrorMsg("x4", ada, "Ada Rossi", kid, true, now - 39 * m, "voice", ""),
            com.monolith.app.kids.MirrorMsg("x5", ada, "Ada Rossi", ada, false, now - 30 * m, "text", "Allora alle 4 allo scivolo!"),
            com.monolith.app.kids.MirrorMsg("x6", leo, "Leo Bianchi", leo, false, now - 180 * m, "text", "Hai fatto i compiti di mate?"),
            com.monolith.app.kids.MirrorMsg("x7", leo, "Leo Bianchi", kid, true, now - 170 * m, "text", "Quasi, mi manca l'ultimo"),
        )
        com.monolith.app.kids.Kids.preview(com.monolith.app.kids.KidRole.PARENT, children = listOf(child), mirror = mapOf(kid to mirror))
        runBlocking { Graph.db.friends().upsert(Friend(kid, "", "Sofia", "🐰", "", FriendStatus.FRIEND, now - 30 * day, lat = 45.46, lon = 9.19, locAt = now - 300_000)) }
    }

    private fun kidsKid(rules: com.monolith.app.kids.KidRules = com.monolith.app.kids.KidRules(), paired: Boolean = true) {
        Graph.identity.previewAs(Keys(meSk, me), Profile("kids_a1b2c3d4", "Sofia", "🐰"))
        runBlocking { Graph.db.friends().delete(tom) }
        com.monolith.app.kids.Kids.preview(
            com.monolith.app.kids.KidRole.KID,
            parent = if (paired) com.monolith.app.kids.KContact(mom, "Mamma", "👩") else null,
            rules = rules,
            asks = listOf(com.monolith.app.kids.KContact(newPub(), "Giulia", "🦋", "giulia", "qr")),
        )
    }

    @Config(qualifiers = "+h1400dp") @Test fun verify_settings() = shot("51_verify_settings") { Graph.dev.preview(com.monolith.app.net.DevState(active = true)); com.monolith.app.ui.screens.SettingsScreen(it) }

    private fun verified() {
        Graph.dev.preview(com.monolith.app.net.DevState(active = true, verified = mapOf(
            ada to com.monolith.app.net.Verified("Creator", "seal", "blue"),
            leo to com.monolith.app.net.Verified("Sviluppatore", "mono", "ink"),
        )))
    }

    private fun voiceCall() {
        val bt = com.monolith.app.rtc.AudioRoute("BT:AirPods Pro", com.monolith.app.rtc.RouteKind.BLUETOOTH, "AirPods Pro")
        Graph.calls.routes.preview(
            listOf(bt, com.monolith.app.rtc.AudioRoute("EARPIECE", com.monolith.app.rtc.RouteKind.EARPIECE, "Telefono"), com.monolith.app.rtc.AudioRoute("SPEAKER", com.monolith.app.rtc.RouteKind.SPEAKER, "Vivavoce")),
            bt,
            listOf(com.monolith.app.rtc.AudioRoute("BT:AirPods Pro", com.monolith.app.rtc.RouteKind.BLUETOOTH, "Microfono di AirPods Pro"), com.monolith.app.rtc.AudioRoute("MIC", com.monolith.app.rtc.RouteKind.EARPIECE, "Microfono del telefono")),
        )
        Graph.calls.preview(com.monolith.app.rtc.CallUi(
            phase = com.monolith.app.rtc.CallPhase.ACTIVE, cid = "c1", caller = me, members = listOf(me, ada), peer = ada,
            participants = mapOf(ada to com.monolith.app.rtc.Participant(ada, connected = true)), since = System.currentTimeMillis() - 754_000,
        ))
    }

    private fun roomCall() {
        Graph.calls.routes.preview(listOf(com.monolith.app.rtc.AudioRoute("SPEAKER", com.monolith.app.rtc.RouteKind.SPEAKER, "Vivavoce")), com.monolith.app.rtc.AudioRoute("SPEAKER", com.monolith.app.rtc.RouteKind.SPEAKER, "Vivavoce"), emptyList())
        Graph.calls.preview(com.monolith.app.rtc.CallUi(
            phase = com.monolith.app.rtc.CallPhase.ACTIVE, cid = "room.s1.voice", caller = me, members = listOf(me, ada, leo, mia),
            participants = listOf(ada, leo, mia).associateWith { com.monolith.app.rtc.Participant(it, connected = true) }, since = System.currentTimeMillis() - 1_830_000,
        ))
    }

    @Composable
    private fun ThemeBoard() {
        androidx.compose.foundation.layout.Column(androidx.compose.ui.Modifier.padding(20.dp)) {
            androidx.compose.material3.Text("Colori", style = androidx.compose.material3.MaterialTheme.typography.titleLarge)
            androidx.compose.foundation.layout.Spacer(androidx.compose.ui.Modifier.height(16.dp))
            com.monolith.app.ui.screens.ThemeGrid()
        }
    }

    @Composable
    private fun BadgeBoard(dark: Boolean) {
        androidx.compose.foundation.layout.FlowRow(
            androidx.compose.ui.Modifier.fillMaxSize().background(androidx.compose.material3.MaterialTheme.colorScheme.background).padding(8.dp),
            maxItemsInEachRow = 6,
        ) {
            com.monolith.app.net.Badges.ALL.forEachIndexed { i, d ->
                com.monolith.app.ui.components.BadgeEmblem(d, i % 9 != 8, 62.dp, androidx.compose.ui.Modifier.padding(2.dp))
            }
        }
    }
}
