package com.monolith.app.kids

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import com.monolith.app.Graph
import com.monolith.app.core.Fmt
import com.monolith.app.core.newId
import com.monolith.app.core.now
import com.monolith.app.core.t
import com.monolith.app.ui.back
import com.monolith.app.ui.components.MonoDialog
import com.monolith.app.ui.components.bounceClick
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

// ====================================================================== the data

enum class MissionState { TODO, WAITING, DONE }

/**
 * Something the parent asks of the child, worth some stars. The child says it is done, the parent confirms
 * and the stars are added. A daily or weekly mission comes back each day or each week.
 */
data class Mission(
    val id: String,
    val title: String,
    val stars: Int,
    /** "once", "daily" or "weekly" */
    val repeat: String,
    /** when the child said it was done (0 = not yet) */
    val doneAt: Long = 0,
    /** when the parent confirmed it (0 = not yet) */
    val okAt: Long = 0,
    val createdAt: Long = 0,
) {
    fun state(at: Long = now()): MissionState {
        val start = periodStart(repeat, at)
        return when {
            okAt > 0 && okAt >= start && okAt >= doneAt -> MissionState.DONE
            doneAt > 0 && doneAt >= start -> MissionState.WAITING
            else -> MissionState.TODO
        }
    }

    fun toJson(): JSONObject = JSONObject().put("id", id).put("t", title).put("s", stars).put("r", repeat).put("d", doneAt).put("o", okAt).put("c", createdAt)

    companion object {
        fun fromJson(o: JSONObject) = Mission(
            o.getString("id"), o.optString("t").take(80), o.optInt("s", 1).coerceIn(1, 5), o.optString("r").ifBlank { "once" },
            o.optLong("d"), o.optLong("o"), o.optLong("c"),
        )

        /** the start of the current day or week; a mission done once stays done */
        fun periodStart(repeat: String, at: Long): Long = when (repeat) {
            "daily" -> Fmt.startOfDay(at)
            "weekly" -> Calendar.getInstance().apply {
                timeInMillis = Fmt.startOfDay(at)
                while (get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) add(Calendar.DAY_OF_YEAR, -1)
            }.timeInMillis
            else -> 0L
        }
    }
}

/** what the stars are for */
data class Reward(val title: String, val stars: Int) {
    fun toJson(): JSONObject = JSONObject().put("t", title).put("s", stars)
    companion object {
        fun fromJson(o: JSONObject) = Reward(o.optString("t").take(80), o.optInt("s", 10).coerceIn(1, 500))
    }
}

private val Gold = Color(0xFFFFC23D)

private fun repeatLabel(r: String) = when (r) {
    "daily" -> t("Ogni giorno")
    "weekly" -> t("Ogni settimana")
    else -> t("Una volta")
}

/** ideas for a new mission, one tap away */
private val IDEAS = listOf(
    "Riordinare la camera" /*i18n*/, "Fare i compiti" /*i18n*/, "Apparecchiare la tavola" /*i18n*/, "Leggere per 20 minuti" /*i18n*/,
    "Lavarsi i denti" /*i18n*/, "Preparare lo zaino" /*i18n*/, "Dare da mangiare al gatto" /*i18n*/, "Aiutare in cucina" /*i18n*/,
)

// ====================================================================== the star, drawn

/** a five-pointed star, drawn: full or empty */
@Composable
fun Star(size: Dp, filled: Boolean = true, color: Color = Gold) {
    Canvas(Modifier.size(size)) {
        val c = Offset(this.size.width / 2, this.size.height / 2 + this.size.height * 0.04f)
        val outer = this.size.minDimension / 2
        val inner = outer * 0.45f
        val p = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outer else inner
            val a = -PI / 2 + i * PI / 5
            val x = c.x + (r * cos(a)).toFloat()
            val y = c.y + (r * sin(a)).toFloat()
            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
        }
        p.close()
        if (filled) drawPath(p, color) else drawPath(p, color, style = Stroke(outer * 0.14f))
    }
}

/** n small stars in a row */
@Composable
private fun StarRow(n: Int, size: Dp = 14.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { repeat(n.coerceIn(0, 5)) { Star(size) } }
}

/** the big star with the count: it bounces when the count changes */
@Composable
private fun StarTotal(n: Int, label: String) {
    val bounce = remember { Animatable(1f) }
    LaunchedEffect(n) { bounce.snapTo(1.25f); bounce.animateTo(1f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessLow)) }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.graphicsLayer { scaleX = bounce.value; scaleY = bounce.value }, contentAlignment = Alignment.Center) {
            Star(110.dp)
            Text("$n", fontSize = 34.sp, fontWeight = FontWeight.Black, color = Color(0xFF3A2600), modifier = Modifier.padding(top = 10.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun RewardBar(reward: Reward, stars: Int, who: String?) {
    val f = (stars.toFloat() / reward.stars).coerceIn(0f, 1f)
    Surface(shape = RoundedCornerShape(24.dp), color = Gold.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(t("Il premio"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(reward.title, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().height(14.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                Box(Modifier.fillMaxWidth(f).height(14.dp).clip(CircleShape).background(Gold))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                when {
                    stars >= reward.stars && who != null -> t("Ce l'hai fatta! Dillo a {0}", who)
                    stars >= reward.stars -> t("Premio raggiunto")
                    else -> t("{0} stelle su {1}: ne mancano {2}", stars, reward.stars, reward.stars - stars)
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

// ====================================================================== the child's phone

/** in the child's agenda: today's missions and the stars */
@Composable
fun MissionsCard(nav: NavHostController) {
    if (!com.monolith.app.ui.components.featureOn("missions")) return
    val missions by Kids.missions.collectAsState()
    val stars by Kids.stars.collectAsState()
    if (missions.isEmpty()) return
    val todo = missions.filter { it.state() == MissionState.TODO }
    Surface(
        shape = RoundedCornerShape(24.dp), color = Gold.copy(alpha = 0.14f),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).bounceClick(0.98f) { nav.navigate("missions") },
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(contentAlignment = Alignment.Center) {
                Star(56.dp)
                Text("$stars", fontSize = 16.sp, fontWeight = FontWeight.Black, color = Color(0xFF3A2600), modifier = Modifier.padding(top = 4.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(t("Le tue missioni"), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (todo.isEmpty()) t("Tutto fatto, grande!") else todo.take(2).joinToString(" · ") { it.title } + if (todo.size > 2) " …" else "",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** the child's missions: the stars, the reward, and a big "Done!" for each mission */
@Composable
fun MissionsScreen(nav: NavHostController) {
    val missions by Kids.missions.collectAsState()
    val stars by Kids.stars.collectAsState()
    val reward by Kids.reward.collectAsState()
    val parent by Kids.parent.collectAsState()
    val who = parent?.name
    val todo = missions.filter { it.state() == MissionState.TODO }
    val waiting = missions.filter { it.state() == MissionState.WAITING }
    val done = missions.filter { it.state() == MissionState.DONE }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Indietro")) }
            Text(t("Le tue missioni"), style = MaterialTheme.typography.titleLarge)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { StarTotal(stars, if (stars == 1) t("stella") else t("stelle")) }
            reward?.let { RewardBar(it, stars, who) }
            if (missions.isEmpty()) {
                Text(
                    t("Ancora nessuna missione. Chiedi a {0} di dartene una!", who ?: t("il tuo genitore")),
                    style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                )
            }
            if (todo.isNotEmpty()) Text(t("Da fare"), style = MaterialTheme.typography.titleMedium)
            todo.forEach { m ->
                MissionRow(m) {
                    Button(
                        onClick = { Graph.scope.launch { Kids.markDone(m.id) } }, shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF3A2600)),
                    ) { Icon(Icons.Rounded.Check, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(t("Fatta!")) }
                }
            }
            if (waiting.isNotEmpty()) Text(if (who != null) t("Aspettano {0}", who) else t("Aspettano la conferma"), style = MaterialTheme.typography.titleMedium)
            waiting.forEach { m -> MissionRow(m) { Text(t("In attesa"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            if (done.isNotEmpty()) Text(t("Fatte"), style = MaterialTheme.typography.titleMedium)
            done.forEach { m -> MissionRow(m, faded = true) { Star(22.dp) } }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun MissionRow(m: Mission, faded: Boolean = false, trailing: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (faded) 0.6f else 1f }) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(m.title, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StarRow(m.stars)
                    Spacer(Modifier.width(8.dp))
                    Text(repeatLabel(m.repeat), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.width(10.dp))
            trailing()
        }
    }
}

// ====================================================================== the parent's phone

/** on the child's page: the stars, what waits for a yes, and the way to the missions */
@Composable
fun MissionsParentCard(child: Child, nav: NavHostController) {
    if (!com.monolith.app.ui.components.featureOn("missions")) return
    val waiting = child.missions.filter { it.state() == MissionState.WAITING }
    Surface(shape = RoundedCornerShape(24.dp), color = Gold.copy(alpha = 0.14f), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { nav.navigate("kidmissions/" + child.pk) }) {
                Box(contentAlignment = Alignment.Center) {
                    Star(52.dp)
                    Text("${child.stars}", fontSize = 15.sp, fontWeight = FontWeight.Black, color = Color(0xFF3A2600), modifier = Modifier.padding(top = 4.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(t("Missioni e stelle"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        when {
                            child.missions.isEmpty() -> t("Dai una missione: quando la finisce, conferma e prende le stelle")
                            waiting.isNotEmpty() -> t("{0} da confermare", waiting.size)
                            else -> t("{0} missioni", child.missions.size) + (child.reward?.let { " · " + t("premio: {0}", it.title) } ?: "")
                        },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(Icons.Rounded.Edit, t("Gestisci"), Modifier.size(20.dp))
            }
            waiting.forEach { m -> ConfirmRow(child.pk, m) }
        }
    }
}

@Composable
private fun ConfirmRow(childPk: String, m: Mission) {
    Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(m.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                StarRow(m.stars, 12.dp)
                Spacer(Modifier.width(6.dp))
                Text(Fmt.ago(m.doneAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        TextButton(onClick = { Graph.scope.launch { Kids.confirmMission(childPk, m.id, false) } }) { Text(t("Non ancora")) }
        Button(
            onClick = { Graph.scope.launch { Kids.confirmMission(childPk, m.id, true) } }, shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF3A2600)),
        ) { Text(t("Conferma")) }
    }
}

/** the parent's page for one child's missions: create, confirm, the reward, the stars by hand */
@Composable
fun KidMissionsScreen(nav: NavHostController, pk: String) {
    val kids by Kids.children.collectAsState()
    val child = kids.firstOrNull { it.pk == pk }
    if (child == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    var newOne by remember { mutableStateOf(false) }
    var editReward by remember { mutableStateOf(false) }
    var remove by remember { mutableStateOf<Mission?>(null) }
    val waiting = child.missions.filter { it.state() == MissionState.WAITING }
    val others = child.missions.filter { it.state() != MissionState.WAITING }.sortedBy { it.state().ordinal }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).statusBarsPadding().navigationBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Indietro")) }
            Text(t("Missioni di {0}", child.name), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                IconButton(onClick = { Graph.scope.launch { Kids.addStars(pk, -1) } }) { Icon(Icons.Rounded.Remove, t("Togli una stella")) }
                StarTotal(child.stars, if (child.stars == 1) t("stella") else t("stelle"))
                IconButton(onClick = { Graph.scope.launch { Kids.addStars(pk, 1) } }) { Icon(Icons.Rounded.Add, t("Aggiungi una stella")) }
            }
            val r = child.reward
            if (r != null) {
                RewardBar(r, child.stars, null)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (child.stars >= r.stars) Button(
                        onClick = { Graph.scope.launch { Kids.giveReward(pk) } }, shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color(0xFF3A2600)),
                    ) { Text(t("Premio consegnato")) }
                    OutlinedButton(onClick = { editReward = true }, shape = CircleShape) { Text(t("Cambia il premio")) }
                }
                if (child.given > 0) Text(t("Premi consegnati: {0}", child.given), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else OutlinedButton(onClick = { editReward = true }, shape = CircleShape, modifier = Modifier.fillMaxWidth()) {
                Star(18.dp); Spacer(Modifier.width(8.dp)); Text(t("Scegli un premio"))
            }
            if (waiting.isNotEmpty()) {
                Text(t("Da confermare"), style = MaterialTheme.typography.titleMedium)
                waiting.forEach { ConfirmRow(pk, it) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t("Missioni"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Button(onClick = { newOne = true }, shape = CircleShape) { Icon(Icons.Rounded.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)); Text(t("Nuova missione")) }
            }
            if (child.missions.isEmpty()) Text(
                t("Ancora nessuna. Una missione è una cosa da fare che vale delle stelle: {0} la segna come fatta, tu confermi.", child.name),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            others.forEach { m ->
                MissionRow(m, faded = m.state() == MissionState.DONE) {
                    IconButton(onClick = { remove = m }) { Icon(Icons.Rounded.DeleteOutline, t("Elimina")) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (newOne) NewMissionDialog(onDismiss = { newOne = false }) { m -> newOne = false; Graph.scope.launch { Kids.putMission(pk, m) } }
    if (editReward) RewardDialog(child.reward, onDismiss = { editReward = false }) { r -> editReward = false; Graph.scope.launch { Kids.setReward(pk, r) } }
    remove?.let { m ->
        MonoDialog(
            onDismissRequest = { remove = null },
            title = { Text(t("Eliminare la missione?")) },
            text = { Text(m.title) },
            confirmButton = { TextButton(onClick = { remove = null; Graph.scope.launch { Kids.deleteMission(pk, m.id) } }) { Text(t("Elimina"), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { remove = null }) { Text(t("Annulla")) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewMissionDialog(onDismiss: () -> Unit, onSave: (Mission) -> Unit) {
    var title by remember { mutableStateOf("") }
    var stars by remember { mutableIntStateOf(2) }
    var repeat by remember { mutableStateOf("once") }
    MonoDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Nuova missione")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it.take(80) }, label = { Text(t("Cosa deve fare")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IDEAS.forEach { idea -> FilterChip(selected = title == t(idea), onClick = { title = t(idea) }, label = { Text(t(idea)) }) }
                }
                Spacer(Modifier.height(14.dp))
                Text(t("Quante stelle vale"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..5).forEach { n -> Box(Modifier.clip(CircleShape).clickable { stars = n }.padding(4.dp)) { Star(32.dp, filled = n <= stars) } }
                }
                Spacer(Modifier.height(14.dp))
                Text(t("Quando"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("once", "daily", "weekly").forEach { r -> FilterChip(selected = repeat == r, onClick = { repeat = r }, label = { Text(repeatLabel(r)) }) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = title.isNotBlank(), onClick = { onSave(Mission(newId(), title.trim(), stars, repeat, createdAt = now())) }) { Text(t("Aggiungi")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Annulla")) } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RewardDialog(current: Reward?, onDismiss: () -> Unit, onSave: (Reward?) -> Unit) {
    var title by remember { mutableStateOf(current?.title ?: "") }
    var stars by remember { mutableIntStateOf(current?.stars ?: 20) }
    MonoDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Il premio")) },
        text = {
            Column {
                OutlinedTextField(title, { title = it.take(80) }, label = { Text(t("Che cosa vince")) }, placeholder = { Text(t("Una gita al parco")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                Text(t("Quante stelle servono"), style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(5, 10, 15, 20, 30, 50, 100).forEach { n -> FilterChip(selected = stars == n, onClick = { stars = n }, label = { Text("$n") }) }
                }
            }
        },
        confirmButton = { TextButton(enabled = title.isNotBlank(), onClick = { onSave(Reward(title.trim(), stars)) }) { Text(t("Salva")) } },
        dismissButton = {
            Row {
                if (current != null) TextButton(onClick = { onSave(null) }) { Text(t("Togli il premio")) }
                TextButton(onClick = onDismiss) { Text(t("Annulla")) }
            }
        },
    )
}
