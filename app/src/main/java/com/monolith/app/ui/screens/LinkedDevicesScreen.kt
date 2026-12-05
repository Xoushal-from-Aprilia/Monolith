package com.monolith.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.journeyapps.barcodescanner.ScanContract
import com.monolith.app.Graph
import com.monolith.app.core.Fmt
import com.monolith.app.core.t
import com.monolith.app.net.LinkedDevice
import com.monolith.app.net.LinkedDevices
import com.monolith.app.ui.back
import com.monolith.app.ui.components.SectionLabel
import com.monolith.app.ui.components.qrScanOptions
import kotlinx.coroutines.launch

/** Monolith on a computer or an iPhone, with this account: link with a QR code, unlink */
@Composable
fun LinkedDevicesScreen(nav: NavHostController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val devices by Graph.linked.all.collectAsState()
    var ask by remember { mutableStateOf<Pair<String, String>?>(null) }
    var sending by remember { mutableStateOf(false) }
    var unlink by remember { mutableStateOf<LinkedDevice?>(null) }

    val scanner = rememberLauncherForActivityResult(ScanContract()) { res ->
        val code = res.contents ?: return@rememberLauncherForActivityResult
        val parsed = LinkedDevices.parse(code)
        if (parsed == null) {
            Toast.makeText(ctx, t("Questo non è il codice per collegare un dispositivo"), Toast.LENGTH_LONG).show()
            return@rememberLauncherForActivityResult
        }
        ask = parsed
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Indietro")) }
            Text(t("Dispositivi collegati"), style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp)) {
            Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp), contentAlignment = Alignment.Center) {
                DevicesArt(Modifier.size(width = 240.dp, height = 140.dp))
            }
            Text(
                t("Monolith anche sul computer e su iPhone"),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Text(
                t("Le stesse chat, gli stessi amici e gli stessi gruppi, sempre in pari con questo telefono."),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(22.dp))
            Step(1, t("Sul computer o sull'iPhone apri monolith.support/app.html"))
            Step(2, t("Scegli «Collega il telefono»: compare un codice QR"))
            Step(3, t("Tocca qui sotto e inquadra il codice"))
            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { scanner.launch(qrScanOptions(t("Inquadra il codice sullo schermo del computer"))) },
                enabled = !sending,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                if (sending) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(10.dp))
                    Text(t("Collego…"))
                } else Text(t("Collega un dispositivo"))
            }

            if (devices.isNotEmpty()) {
                SectionLabel(t("Collegati"), Modifier.padding(top = 26.dp))
                devices.sortedByDescending { it.seen }.forEach { d ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(14.dp), color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.size(46.dp)) {
                            Box(contentAlignment = Alignment.Center) { ScreenGlyph(Modifier.size(26.dp), MaterialTheme.colorScheme.onSurface) }
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                t("Collegato il {0}", Fmt.date(d.at)) + if (d.seen > d.at + 60_000) " · " + t("attivo il {0}", Fmt.date(d.seen)) else "",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        OutlinedButton(onClick = { unlink = d }) { Text(t("Scollega")) }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                t("I dispositivi collegati leggono e inviano messaggi a tuo nome. Foto e file vecchi restano solo sul telefono; quelli nuovi arrivano ovunque."),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(30.dp))
        }
    }

    ask?.let { (key, name) ->
        AlertDialog(
            onDismissRequest = { ask = null },
            title = { Text(t("Collegare {0}?", name)) },
            text = { Text(t("Potrà leggere e inviare messaggi a tuo nome, con i tuoi amici e nei tuoi gruppi. Collega solo un computer o un iPhone tuo.")) },
            confirmButton = {
                TextButton(onClick = {
                    ask = null
                    sending = true
                    scope.launch {
                        runCatching { Graph.messenger.linkDevice(key, name) }
                        sending = false
                        Toast.makeText(ctx, t("{0} collegato", name), Toast.LENGTH_SHORT).show()
                    }
                }) { Text(t("Collega")) }
            },
            dismissButton = { TextButton(onClick = { ask = null }) { Text(t("Annulla")) } },
        )
    }
    unlink?.let { d ->
        AlertDialog(
            onDismissRequest = { unlink = null },
            title = { Text(t("Scollegare {0}?", d.name)) },
            text = { Text(t("Il dispositivo esce dall'account e cancella le chat che aveva salvato.")) },
            confirmButton = {
                TextButton(onClick = {
                    unlink = null
                    scope.launch { Graph.messenger.unlinkDevice(d.id) }
                }) { Text(t("Scollega")) }
            },
            dismissButton = { TextButton(onClick = { unlink = null }) { Text(t("Annulla")) } },
        )
    }
}

@Composable
private fun Step(n: Int, text: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Box(Modifier.size(30.dp).background(MaterialTheme.colorScheme.primary, CircleShape), contentAlignment = Alignment.Center) {
            Text("$n", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
        }
        Text(text, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
    }
}

/** a computer and a phone side by side, the same monolith on both screens */
@Composable
private fun DevicesArt(modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    val soft = MaterialTheme.colorScheme.surfaceVariant
    Canvas(modifier) {
        val u = size.height / 140f
        // the computer
        val lw = 150f * u
        val lh = 96f * u
        val lx = size.width / 2 - 100f * u
        val ly = 14f * u
        drawRoundRect(soft, Offset(lx, ly), Size(lw, lh), CornerRadius(10f * u))
        drawRoundRect(ink, Offset(lx, ly), Size(lw, lh), CornerRadius(10f * u), style = Stroke(3f * u))
        drawRoundRect(ink, Offset(lx - 14f * u, ly + lh + 4f * u), Size(lw + 28f * u, 8f * u), CornerRadius(4f * u))
        monolith(ink, Offset(lx + lw / 2, ly + lh / 2), 0.9f * u)
        // the phone
        val pw = 54f * u
        val ph = 100f * u
        val px = lx + lw - 6f * u
        val py = size.height - ph - 8f * u
        drawRoundRect(soft, Offset(px, py), Size(pw, ph), CornerRadius(11f * u))
        drawRoundRect(ink, Offset(px, py), Size(pw, ph), CornerRadius(11f * u), style = Stroke(3f * u))
        monolith(ink, Offset(px + pw / 2, py + ph / 2), 0.62f * u)
        // the link between them
        val dots = 3
        for (i in 0 until dots) drawCircle(ink.copy(alpha = 0.35f + 0.2f * i), 2.6f * u, Offset(lx + lw * 0.78f + i * 9f * u, ly + lh + 22f * u))
    }
}

private fun DrawScope.monolith(ink: Color, center: Offset, k: Float) {
    val w = 22f * k
    val h = 46f * k
    val x = center.x - w / 2
    val y = center.y - h / 2
    drawRect(ink.copy(alpha = 0.55f), Offset(x + 4f * k, y - 4f * k), Size(w, 4f * k))
    drawRect(ink.copy(alpha = 0.78f), Offset(x + w, y - 4f * k), Size(4f * k, h))
    drawRect(ink, Offset(x, y), Size(w, h))
}

/** a small screen with a stand */
@Composable
private fun ScreenGlyph(modifier: Modifier, ink: Color) {
    Canvas(modifier) {
        val s = size.width
        drawRoundRect(ink, Offset(s * 0.06f, s * 0.14f), Size(s * 0.88f, s * 0.58f), CornerRadius(s * 0.08f), style = Stroke(s * 0.09f))
        drawLine(ink, Offset(s * 0.5f, s * 0.74f), Offset(s * 0.5f, s * 0.86f), s * 0.09f)
        drawLine(ink, Offset(s * 0.3f, s * 0.88f), Offset(s * 0.7f, s * 0.88f), s * 0.09f)
    }
}
