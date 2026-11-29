package com.monolith.dev

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.monolith.app.core.Keys
import com.monolith.app.crypto.Hex
import com.monolith.app.crypto.Secp256k1
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Screenshots of the developer dashboard with sample data. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "it-rIT-w400dp-h860dp-xxhdpi")
class DevShots {
    @get:Rule val compose = createComposeRule()

    private fun key(): Keys { val sk = Secp256k1.generatePrivateKey(); return Keys(sk, Hex.encode(Secp256k1.publicKey(sk))) }

    private fun seed() {
        val now = System.currentTimeMillis() / 1000
        val names = listOf("christian" to "Christian", "ada.rossi" to "Ada Rossi", "leo" to "Leo Bianchi", "mia" to "Mia Verdi", "tom" to "Tommaso", "giulia" to "Giulia", "sara.b" to "Sara", "marco" to "Marco")
        val emojis = listOf("🗿", "🦊", "🐻", "🌙", "🎸", "🌸", "☕", "🚲")
        val users = names.mapIndexed { i, (u, n) ->
            User(key().pub, u, n, emojis[i], if (i == 1) "Fotografa di tramonti" else "", if (i % 3 == 0) "2.3.1" else "2.4.0",
                if (i % 2 == 0) now - i * 3 * 86400L else 0, now - i * i * 9000L)
        }
        val reporter = users[2].pk
        // Monolith Kids: two families, a child whose parent never said hello, a phone not set up yet
        val laura = key().pub; val sofia = key().pub; val tommy = key().pub
        val paolo = key().pub; val emma = key().pub
        val lone = key().pub; val fresh = key().pub
        fun k(n: String, e: String, r: String, pa: String = "", ch: List<String> = emptyList(), v: String = "1.4.1", ago: Long = 3600, m: String = "Samsung Galaxy A15") =
            DeviceInfo(listOf(key().pub.take(32)), m, 34, "kids", now - ago, n, e, r, pa, ch, v, now - 40 * 86400)
        val kidsDevices = mapOf(
            laura to k("Laura", "🌻", "parent", ch = listOf(sofia, tommy), ago = 1800, m = "Google Pixel 7"),
            sofia to k("Sofia", "🦄", "kid", pa = laura, ago = 600, m = "Xiaomi Redmi 12"),
            tommy to k("Tommy", "🦖", "kid", pa = laura, ago = 5 * 86400, v = "1.4.0"),
            paolo to k("Paolo", "⚽", "parent", ch = listOf(emma), ago = 2 * 86400),
            emma to k("Emma", "🐱", "kid", pa = paolo, ago = 3 * 3600),
            lone to k("Luca", "🚀", "kid", pa = key().pub, ago = 20 * 3600),
            fresh to k("", "", "", ago = 7200, v = "1.4.1"),
        )
        Dev.preview(
            key(), users,
            Doc(newsId = "n1", newsTitle = "Benvenuti nella 2.4", newsBody = "Temi di colore e chiamate nuove.", latest = "2.4.0", latestUrl = "https://github.com/x/y", blocked = setOf(users[7].pk),
                verified = mapOf(users[0].pk to Ver("Sviluppatore", "mono", "ink"), users[1].pk to Ver("Creator", "seal", "blue")),
                deleted = mapOf(users[6].pk to "Spam ripetuto nei gruppi"),
                devices = mapOf("7c1e9a40b2d35f6e8a9b0c1d2e3f4a5b" to "Account multipli per spam"),
                kidsNewsId = "k1", kidsNewsTitle = "Nuovi sticker in arrivo", kidsNewsBody = "Tra pochi giorni trovi nuovi sticker da mandare ai tuoi amici.",
                off = setOf("concert"), at = now - 3600),
            listOf(
                Msg("m0", users[5].pk, now - 300, "verify", users[5].pk, "Giulia (@giulia)", "", "Sono Giulia, la sorella di Christian. Mi trovi anche su Instagram come @giulia.", "2.4.0", false),
                Msg("m1", reporter, now - 600, "report", users[7].pk, "Marco", "Spam", "Manda link strani nei gruppi", "2.4.0", false),
                Msg("m2", users[1].pk, now - 7200, "feedback", "", "", "", "Le cuffie funzionano benissimo! Si potrebbe avere un tema viola scuro?", "2.4.0", false),
                Msg("m3", users[1].pk, now - 3000, "out", users[1].pk, "Ada Rossi", "Grazie!", "Il tema viola arriva nella prossima versione.", "", true),
            ),
            devices = mapOf(
                users[1].pk to DeviceInfo(listOf("2b4d6f8a0c1e3a5b7d9f1a2b3c4d5e6f", "9e8d7c6b5a4f3e2d1c0b9a8f7e6d5c4b"), "Google Pixel 8", 34, "monolith", now - 600),
                users[7].pk to DeviceInfo(listOf("7c1e9a40b2d35f6e8a9b0c1d2e3f4a5b"), "Samsung Galaxy A14", 33, "monolith", now - 9000),
            ) + kidsDevices,
            gone = mapOf(users[6].pk to users[6]),
        )
    }

    private fun shot(name: String, act: (() -> Unit)? = null, content: @Composable () -> Unit) {
        compose.setContent { DevTheme { content() } }
        repeat(3) { Thread.sleep(200); compose.waitForIdle() }
        if (act != null) { act(); compose.waitForIdle(); compose.mainClock.advanceTimeBy(1500); compose.waitForIdle() }
        com.github.takahirom.roborazzi.captureScreenRoboImage("build/shots/$name.png")
    }

    @Test fun setup() = shot("d1_setup") { SetupScreen {} }
    @Test fun keyIntro() = shot("d2_key") { seed(); KeyIntro {} }
    @Config(qualifiers = "+h1500dp") @Test fun overview() = shot("d3_overview") { seed(); MainScreen(0) }
    @Test fun users() = shot("d4_users") { seed(); MainScreen(1) }
    @Test fun inbox() = shot("d5_inbox") { seed(); MainScreen(3) }
    @Config(qualifiers = "+h2500dp") @Test fun publish() = shot("d6_publish") { seed(); MainScreen(4) }
    @Config(qualifiers = "+h1600dp") @Test fun kids() = shot("d10_kids") { seed(); MainScreen(2) }
    @Config(qualifiers = "+h1100dp") @Test fun kidParent() = shot("d11_kid_parent", act = { compose.onAllNodesWithText("Laura").onFirst().performClick() }) { seed(); MainScreen(2) }
    @Test fun usersFilter() = shot("d12_users_filter", act = { compose.onAllNodesWithText("Verificati", substring = true).onFirst().performClick() }) { seed(); MainScreen(1) }
    @Test fun verifyDialog() = shot("d8_verify") { androidx.compose.runtime.remember { seed() }; VerifyDialog(Dev.users.value[5].pk, "Giulia", inline = true) {} }
    @Test fun unlinked() = shot("d9_unlinked") { androidx.compose.runtime.remember { seed(); Dev.previewLinked(false) }; MainScreen(0) }
    @Config(qualifiers = "+h1500dp") @Test fun userDialog() = shot("d7_user", act = { compose.onAllNodesWithText("Ada Rossi").onFirst().performClick() }) { seed(); MainScreen(1) }
}
