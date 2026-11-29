package com.monolith.dev

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/** "Genitore", "Bambino" or "Da configurare" */
internal fun roleLabel(d: DeviceInfo?) = when (d?.role) {
    "parent" -> "Genitore"
    "kid" -> "Bambino"
    else -> "Da configurare"
}

/** the sign of Monolith Kids, drawn: a big monolith and a small one, side by side */
@Composable
internal fun KidsMark(size: Int = 18, tint: Color = Coral) {
    Canvas(Modifier.size(size.dp)) {
        val w = this.size.width
        val h = this.size.height
        drawRoundRect(tint, Offset(w * 0.12f, h * 0.08f), Size(w * 0.36f, h * 0.84f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
        drawRoundRect(tint, Offset(w * 0.58f, h * 0.44f), Size(w * 0.3f, h * 0.48f), androidx.compose.ui.geometry.CornerRadius(w * 0.06f))
    }
}

/** Monolith Kids: the families, their phones and versions, messages to the parents, the Kids announcement */
@Composable
internal fun KidsTab() {
    val ctx = LocalContext.current
    val devices by Dev.devices.collectAsState()
    val doc by Dev.doc.collectAsState()
    val scope = rememberCoroutineScope()
    val kids = Dev.kidsAccounts(devices, doc)
    val families = Dev.families(kids)
    val parents = kids.filter { it.value.role == "parent" }.keys.toList()
    val children = kids.filter { it.value.role == "kid" }
    val now = System.currentTimeMillis() / 1000
    var q by rememberSaveable { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    var writeAll by remember { mutableStateOf(false) }
    var news by remember { mutableStateOf(false) }
    var official by remember { mutableStateOf<Pair<String, Int>?>(null) }
    LaunchedEffect(Unit) { if (!Dev.previewing) official = Dev.officialKids() }
    fun match(pk: String) = q.isBlank() || (kids[pk]?.name?.contains(q.trim(), true) == true) || pk.startsWith(q.trim().lowercase())
    val shown = families.filter { f -> (listOfNotNull(f.parent) + f.kids).any { match(it) } }
    Column(Modifier.fillMaxSize()) {
        Title("Monolith Kids", "${families.count { it.parent != null }} famiglie · ${parents.size} genitori · ${children.size} bambini") {
            IconButton(onClick = { scope.launch { Dev.loadDoc(); official = Dev.officialKids() } }) { Icon(Icons.Rounded.Refresh, "Aggiorna") }
        }
        LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Stat("Account Kids", kids.size, Modifier.weight(1f))
                    Stat("Attivi in 7 giorni", kids.count { now - it.value.at < 7 * 86400 }, Modifier.weight(1f))
                }
            }
            item {
                Card {
                    Row(verticalAlignment = Alignment.CenterVertically) { KidsMark(); Spacer(Modifier.width(8.dp)); Label("Versioni di Monolith Kids") }
                    Spacer(Modifier.height(8.dp))
                    StatusLine("Ufficiale sul sito", official?.let { "${it.first} · build ${it.second}" } ?: "—")
                    val byV = kids.values.groupBy { it.version.ifBlank { "prima della 1.4.1" } }.mapValues { it.value.size }.toList().sortedByDescending { it.second }
                    Spacer(Modifier.height(6.dp))
                    if (byV.isEmpty()) Text("Nessuna app Kids si è ancora fatta sentire", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    byV.forEach { (v, n) -> RowBar(v, n, kids.size) }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Le app Kids si fanno sentire una volta al giorno e appena cambia qualcosa (collegamento, nome, versione). Dalla 1.4.1 dicono anche chi è genitore e chi è bambino.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item {
                Card {
                    Label("Annuncio per Monolith Kids")
                    Spacer(Modifier.height(4.dp))
                    if (doc.hasKidsNews) {
                        Text(doc.kidsNewsTitle.ifBlank { doc.kidsNewsBody.take(60) }, style = MaterialTheme.typography.titleSmall)
                        if (doc.kidsNewsTitle.isNotBlank() && doc.kidsNewsBody.isNotBlank()) Text(doc.kidsNewsBody, style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                    } else Text("Nessuno. Compare una volta, come notifica, sui telefoni con Monolith Kids (genitori e bambini).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { news = true }, shape = CircleShape, colors = ButtonDefaults.buttonColors(containerColor = Coral, contentColor = Color(0xFF140806))) {
                            Text(if (doc.hasKidsNews) "Cambia" else "Scrivi l'annuncio")
                        }
                        if (doc.hasKidsNews) OutlinedButton(onClick = {
                            scope.launch { published(ctx, Dev.publish(doc.copy(kidsNewsId = "", kidsNewsTitle = "", kidsNewsBody = "", kidsNewsLink = ""))) }
                        }, shape = CircleShape) { Text("Toglilo") }
                    }
                }
            }
            item {
                Card {
                    Label("Scrivi a tutti i genitori")
                    Spacer(Modifier.height(4.dp))
                    Text("Un messaggio cifrato a ciascuno dei ${parents.size} genitori: arriva come notifica e resta nelle Impostazioni della loro app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(enabled = parents.isNotEmpty(), onClick = { writeAll = true }, shape = CircleShape) {
                        Icon(Icons.Rounded.Mail, null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Scrivi ai genitori")
                    }
                }
            }
            item {
                OutlinedTextField(
                    q, { q = it }, placeholder = { Text("Cerca un genitore o un bambino") }, singleLine = true, leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    shape = CircleShape, modifier = Modifier.fillMaxWidth(),
                )
            }
            items(shown, key = { (it.parent ?: "x") + it.kids.joinToString() }) { f -> FamilyCard(f, kids, doc) { open = it } }
            if (shown.isEmpty()) item {
                Text(
                    if (kids.isEmpty()) "Ancora nessuna famiglia: compaiono qui quando le app Kids 1.4.1 si fanno sentire." else "Nessuna famiglia trovata",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(8.dp),
                )
            }
            val notSet = kids.filter { it.value.role.isBlank() }
            if (notSet.isNotEmpty()) item {
                Card {
                    Label("Da configurare")
                    Text("Non hanno ancora scelto genitore o bambino, oppure hanno una versione prima della 1.4.1, che non lo dice.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    notSet.forEach { (pk, d) -> MemberRow(pk, d, doc, indent = false) { open = pk } }
                }
            }
        }
    }
    open?.let { pk ->
        val u = Dev.userOf(pk) ?: User(pk, "", kids[pk]?.name?.ifBlank { null } ?: "Account Kids", kids[pk]?.emoji?.ifBlank { null } ?: "🙂", "", kids[pk]?.version ?: "", 0, kids[pk]?.at ?: 0)
        UserDialog(u) { open = null }
    }
    if (writeAll) BroadcastDialog(parents, "tutti i genitori") { writeAll = false }
    if (news) KidsNewsDialog(doc) { news = false }
}

@Composable
private fun FamilyCard(f: Family, kids: Map<String, DeviceInfo>, doc: Doc, onOpen: (String) -> Unit) {
    Card {
        if (f.parent != null) {
            MemberRow(f.parent, kids[f.parent], doc, indent = false) { onOpen(f.parent) }
        } else {
            Text("Genitore non ancora noto", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
        }
        f.kids.forEach { k -> MemberRow(k, kids[k], doc, indent = true) { onOpen(k) } }
        if (f.parent != null && f.kids.isEmpty()) Text("Nessun bambino collegato", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 56.dp, bottom = 4.dp))
    }
}

/** a parent or a child in a family; children are drawn joined to the parent by a line */
@Composable
private fun MemberRow(pk: String, d: DeviceInfo?, doc: Doc, indent: Boolean, onClick: () -> Unit) {
    val blocked = pk in doc.blocked
    val phoneBlocked = d != null && d.codes.any { it in doc.devices }
    val line = MaterialTheme.colorScheme.outlineVariant
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (indent) {
            Canvas(Modifier.width(28.dp).height(40.dp)) {
                drawLine(line, Offset(size.width * 0.45f, 0f), Offset(size.width * 0.45f, size.height / 2), 2.dp.toPx())
                drawLine(line, Offset(size.width * 0.45f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx())
            }
        }
        Box(Modifier.size(if (indent) 36.dp else 44.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
            Text(d?.emoji?.ifBlank { null } ?: "🙂", fontSize = if (indent) 18.sp else 22.sp)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(d?.name?.ifBlank { null } ?: pk.take(8) + "…", style = if (indent) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (blocked || phoneBlocked) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.Block, "Bloccato", tint = Danger, modifier = Modifier.size(15.dp)) }
            }
            Text(
                listOfNotNull(roleLabel(d), d?.version?.ifBlank { null }, d?.model?.ifBlank { null }).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(d?.let { ago(it.at) } ?: "—", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** the announcement only Monolith Kids shows */
@Composable
private fun KidsNewsDialog(doc: Doc, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf(doc.kidsNewsTitle) }
    var body by remember { mutableStateOf(doc.kidsNewsBody) }
    var link by remember { mutableStateOf(doc.kidsNewsLink) }
    var busy by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Annuncio per Monolith Kids") },
        text = {
            Column {
                Text("Lo vedono i genitori e i bambini. Scrivi in modo semplice: lo leggono anche i più piccoli.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(title, { title = it.take(120) }, label = { Text("Titolo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(body, { body = it.take(2000) }, label = { Text("Testo") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(link, { link = it }, label = { Text("Link (facoltativo)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && (title.isNotBlank() || body.isNotBlank()), onClick = {
                busy = true
                scope.launch {
                    val changed = title != doc.kidsNewsTitle || body != doc.kidsNewsBody || link != doc.kidsNewsLink
                    val n = Dev.publish(doc.copy(
                        kidsNewsId = if (changed || doc.kidsNewsId.isBlank()) "k" + System.currentTimeMillis() / 1000 else doc.kidsNewsId,
                        kidsNewsTitle = title.trim(), kidsNewsBody = body.trim(), kidsNewsLink = link.trim(),
                    ))
                    busy = false
                    published(ctx, n)
                    if (n > 0) onDismiss()
                }
            }) { Text(if (busy) "Pubblico…" else "Pubblica") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

/** the same message to many accounts: it says how many before sending, and counts while it goes */
@Composable
internal fun BroadcastDialog(pks: List<String>, who: String, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var sent by remember { mutableIntStateOf(-1) }
    val total = pks.distinct().size
    AlertDialog(
        onDismissRequest = { if (sent < 0) onDismiss() },
        title = { Text("Messaggio a $who") },
        text = {
            Column {
                Text("$total persone. Ognuna riceve la sua copia cifrata, come notifica; resta nelle Impostazioni della sua app.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(title, { title = it.take(120) }, label = { Text("Titolo (facoltativo)") }, singleLine = true, enabled = sent < 0, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(body, { body = it.take(4000) }, label = { Text("Testo") }, minLines = 3, enabled = sent < 0, modifier = Modifier.fillMaxWidth())
                if (sent >= 0) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(progress = { if (total > 0) sent.toFloat() / total else 1f }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text("Inviati $sent su $total", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = sent < 0 && body.isNotBlank() && total > 0, onClick = {
                sent = 0
                scope.launch {
                    val ok = Dev.broadcast(pks, title, body) { sent = it }
                    Toast.makeText(ctx, if (ok > 0) "Inviato a $ok su $total" else "Non inviato: controlla la connessione", Toast.LENGTH_SHORT).show()
                    onDismiss()
                }
            }) { Text(if (sent >= 0) "Invio…" else "Invia a $total") }
        },
        dismissButton = { if (sent < 0) TextButton(onClick = onDismiss) { Text("Annulla") } },
    )
}

/** the features the developer can turn off in every app, each with its switch */
@Composable
internal fun FeaturesCard() {
    val ctx = LocalContext.current
    val doc by Dev.doc.collectAsState()
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    Card {
        Label("Funzioni")
        Text(
            "Se una funzione dà problemi puoi spegnerla per tutti (Monolith e Kids, dalla 2.9.1 e dalla 1.4.1) senza una nuova versione: sparisce dall'app e chi la apre legge che torna presto. La riaccendi da qui.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Dev.FEATURES.forEach { (id, label) ->
            val on = id !in doc.off
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(label.first, style = MaterialTheme.typography.bodyLarge, color = if (on) MaterialTheme.colorScheme.onSurface else Danger)
                    Text(label.second, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (busy == id) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                else androidx.compose.material3.Switch(checked = on, enabled = busy == null, onCheckedChange = { v ->
                    busy = id
                    scope.launch { val n = Dev.setFeature(id, v); busy = null; published(ctx, n) }
                })
            }
        }
    }
}

/** a little ring that says how many of a total, for the overview */
@Composable
internal fun Ring(n: Int, total: Int, tint: Color, modifier: Modifier = Modifier) {
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    Canvas(modifier.size(46.dp)) {
        val st = Stroke(5.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
        val inset = st.width / 2
        val tl = Offset(inset, inset)
        val sz = Size(size.width - st.width, size.height - st.width)
        drawArc(track, 0f, 360f, false, tl, sz, style = st)
        if (total > 0 && n > 0) drawArc(tint, -90f, 360f * n / total, false, tl, sz, style = st)
    }
}

/** the Kids figures for the overview */
@Composable
internal fun KidsOverviewCard() {
    val devices by Dev.devices.collectAsState()
    val doc by Dev.doc.collectAsState()
    val kids = Dev.kidsAccounts(devices, doc)
    val now = System.currentTimeMillis() / 1000
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) { KidsMark(); Spacer(Modifier.width(8.dp)); Label("Monolith Kids") }
        Spacer(Modifier.height(10.dp))
        val active = kids.count { now - it.value.at < 7 * 86400 }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Ring(active, kids.size, Coral)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("${Dev.families(kids).count { it.parent != null }} famiglie", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${kids.count { it.value.role == "parent" }} genitori · ${kids.count { it.value.role == "kid" }} bambini · $active attivi in 7 giorni",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
