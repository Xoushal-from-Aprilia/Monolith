package com.monolith.app.ui.screens

import com.monolith.app.ui.back
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.LooksOne
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.MarkChatRead
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.navigation.NavHostController
import coil.compose.AsyncImage
import com.monolith.app.Graph
import com.monolith.app.ui.NavBus
import com.monolith.app.ui.NavRequest
import com.monolith.app.core.Fmt
import com.monolith.app.core.newId
import com.monolith.app.core.now
import com.monolith.app.core.t
import com.monolith.app.data.AgendaEvent
import com.monolith.app.data.Friend
import com.monolith.app.data.FriendStatus
import com.monolith.app.data.InviteState
import com.monolith.app.data.Message
import com.monolith.app.data.Reaction
import com.monolith.app.data.Vote
import com.monolith.app.net.Media
import com.monolith.app.net.Messenger
import com.monolith.app.net.ReplyRef
import com.monolith.app.net.VoicePlayer
import com.monolith.app.net.VoiceRecorder
import com.monolith.app.net.replyOf
import com.monolith.app.rtc.CallManager
import com.monolith.app.ui.Routes
import com.monolith.app.ui.components.Avatar
import com.monolith.app.ui.components.BigTitle
import com.monolith.app.ui.components.EmojiPickerSheet
import com.monolith.app.ui.components.EmptyState
import com.monolith.app.ui.components.PulseDot
import com.monolith.app.ui.components.SectionLabel
import com.monolith.app.ui.components.StatusTicks
import com.monolith.app.ui.components.TypingDots
import com.monolith.app.ui.components.bounceClick
import com.monolith.app.ui.components.sharedBoundsKey
import com.monolith.app.ui.components.sharedElementKey
import com.monolith.app.ui.theme.Motion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import com.monolith.app.ui.components.MonoSheet
import com.monolith.app.ui.components.MonoDialog
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.AutoAwesome

private data class ConvRow(
    val conv: String,
    val title: String,
    val emoji: String,
    val last: Message?,
    val unread: Int,
    val online: Boolean,
    val isGroup: Boolean,
    val sort: Long,
)

@Composable
private fun rememberTicker(periodMs: Long = 15_000): Int {
    val v by produceState(0) {
        while (true) {
            delay(periodMs)
            value++
        }
    }
    return v
}

@Composable
fun ChatListScreen(nav: NavHostController) {
    val last by remember { Graph.db.messages().lastMessages() }.collectAsState(initial = emptyList())
    val unread by remember { Graph.db.messages().unread() }.collectAsState(initial = emptyList())
    val friends by remember { Graph.db.friends().all() }.collectAsState(initial = emptyList())
    val groups by remember { Graph.db.groups().all() }.collectAsState(initial = emptyList())
    val online by Graph.messenger.online.collectAsState()
    val typing by Graph.messenger.typing.collectAsState()
    val profile by Graph.identity.profile.collectAsState()
    val tick = rememberTicker()
    var newChat by remember { mutableStateOf(false) }
    var statusSheet by remember { mutableStateOf(false) }
    var statusOf by remember { mutableStateOf<Pair<Friend, com.monolith.app.data.Status?>?>(null) }

    val favs by Graph.favorites.all.collectAsState()
    val mentions by Graph.mentions.convs.collectAsState()
    var pasteLink by remember { mutableStateOf(false) }
    val pinnedChats by Graph.chatOrg.pinned.collectAsState()
    val archived by Graph.chatOrg.archived.collectAsState()
    val markedUnread by Graph.chatOrg.unread.collectAsState()
    val drafts by Graph.drafts.all.collectAsState()
    var folder by rememberSaveable { mutableIntStateOf(0) }
    var rowMenu by remember { mutableStateOf<ConvRow?>(null) }
    val byPk = friends.associateBy { it.pubkey }
    val lastBy = last.associateBy { it.convId }
    val unreadBy = unread.associate { it.convId to it.n }
    val isOnline = { pk: String -> tick >= 0 && now() - (online[pk] ?: 0L) < 100_000L }
    val rows = buildList {
        friends.filter { it.status == FriendStatus.FRIEND && lastBy.containsKey(it.pubkey) }.forEach { f ->
            val m = lastBy[f.pubkey]
            add(ConvRow(f.pubkey, f.displayName, f.emoji, m, unreadBy[f.pubkey] ?: 0, isOnline(f.pubkey), false, m?.ts ?: 0))
        }
        groups.filter { !com.monolith.app.net.Shard.isHiddenGroup(it.id) }.forEach { g ->
            val c = "g:" + g.id
            val m = lastBy[c]
            add(ConvRow(c, g.name, g.emoji, m, unreadBy[c] ?: 0, false, true, m?.ts ?: g.createdAt))
        }
        // notes to myself
        lastBy[Messenger.SELF]?.let { m -> add(ConvRow(Messenger.SELF, t("Note per te"), "📝", m, 0, false, false, m.ts)) }
    }.sortedWith(compareByDescending<ConvRow> { it.conv in pinnedChats }.thenByDescending { !it.isGroup && it.conv in favs }.thenByDescending { it.sort })
    // folders: all, unread, friends, groups, archived
    val shown = rows.filter { r ->
        val arch = r.conv in archived
        when (folder) {
            1 -> !arch && (r.unread > 0 || r.conv in markedUnread)
            2 -> !arch && !r.isGroup
            3 -> !arch && r.isGroup
            4 -> arch
            else -> !arch
        }
    }
    val onlineFriends = friends.filter { it.status == FriendStatus.FRIEND && isOnline(it.pubkey) }

    Box(Modifier.fillMaxSize()) {
        val weeklyReady by com.monolith.app.net.Weekly.ready.collectAsState()
        LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(bottom = 110.dp)) {
            item(key = "head") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BigTitle(
                        t("Chat"), Modifier.weight(1f),
                        subtitle = if (onlineFriends.isEmpty()) t("Le tue conversazioni") else t("{0} amici online", onlineFriends.size),
                    )
                    IconButton(onClick = { nav.navigate("search") }) { Icon(Icons.Rounded.Search, t("Cerca nei messaggi")) }
                    Avatar(profile?.emoji ?: "🗿", 44.dp, Modifier.padding(start = 4.dp, end = 20.dp).bounceClick { nav.navigate("settings") })
                }
            }
            item(key = "statuses") {
                StatusStrip(
                    friends, isOnline,
                    onMine = { Graph.identity.keys?.pub?.let { nav.navigate(Routes.profile(it)) } },
                    onFriend = { f, _ -> nav.navigate(Routes.profile(f.pubkey)) },
                )
            }
            if (weeklyReady) item(key = "weekly") { WeeklyCard { nav.navigate("wrapped") } }
            if (rows.isNotEmpty()) item(key = "folders") {
                val archUnread = rows.filter { it.conv in archived }.sumOf { it.unread }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(t("Tutte"), t("Non lette"), t("Amici"), t("Gruppi"), t("Archiviate") + if (archUnread > 0) " · $archUnread" else "").forEachIndexed { i, label ->
                        androidx.compose.material3.FilterChip(
                            selected = folder == i, onClick = { folder = i }, label = { Text(label) },
                            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = MaterialTheme.colorScheme.onPrimary),
                        )
                    }
                }
            }
            if (rows.isEmpty()) {
                item(key = "empty") {
                    EmptyState(
                        t("Nessuna conversazione"),
                        if (friends.none { it.status == FriendStatus.FRIEND }) t("Aggiungi un amico dalla scheda Amici per iniziare a chattare.")
                        else t("Tocca «Nuova chat» per scrivere a un amico o creare un gruppo."),
                    )
                }
            }
            if (rows.isNotEmpty() && shown.isEmpty()) item(key = "folderEmpty") {
                Text(t("Niente qui."), color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(24.dp))
            }
            items(shown, key = { it.conv }) { r ->
                ConversationRow(
                    r, typing[r.conv]?.takeIf { it.second > now() }?.first, byPk, Modifier.animateItem(), mention = r.conv in mentions && r.unread > 0,
                    draft = drafts[r.conv], pinned = r.conv in pinnedChats, markedUnread = r.conv in markedUnread,
                    onLongClick = { rowMenu = r },
                ) { nav.navigate(Routes.chat(r.conv)) }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { newChat = true },
            icon = { Icon(Icons.Rounded.Add, null) },
            text = { Text(t("Nuova chat")) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp).sharedBoundsKey("group-new"),
        )
    }

    if (statusSheet) StatusSheet { statusSheet = false }
    if (pasteLink) PasteLinkDialog { pasteLink = false }
    rowMenu?.let { r ->
        MonoSheet(onDismissRequest = { rowMenu = null }, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Row(Modifier.padding(horizontal = 24.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Avatar(r.emoji, 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Text(r.title, style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                val pin = r.conv in pinnedChats
                ActionRow(Icons.Rounded.PushPin, if (pin) t("Togli dalla cima") else t("Fissa in alto")) { Graph.chatOrg.setPinned(r.conv, !pin); rowMenu = null }
                val arch = r.conv in archived
                ActionRow(if (arch) Icons.Rounded.Unarchive else Icons.Rounded.Archive, if (arch) t("Togli dall'archivio") else t("Archivia")) { Graph.chatOrg.setArchived(r.conv, !arch); rowMenu = null }
                if (r.unread > 0 || r.conv in markedUnread) {
                    ActionRow(Icons.Rounded.MarkChatRead, t("Segna come letta")) { Graph.chatOrg.setUnread(r.conv, false); Graph.scope.launch { Graph.messenger.markRead(r.conv) }; rowMenu = null }
                } else {
                    ActionRow(Icons.Rounded.MarkChatUnread, t("Segna come da leggere")) { Graph.chatOrg.setUnread(r.conv, true); rowMenu = null }
                }
            }
        }
    }
    statusOf?.let { (f, st) ->
        StatusDialog(f, st, onClose = { statusOf = null }, onWrite = { nav.navigate(Routes.chat(f.pubkey)) })
    }

    if (newChat) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        MonoSheet(onDismissRequest = { newChat = false }, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(bottom = 24.dp)) {
                Text(t("Nuova chat"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.fillMaxWidth().bounceClick(0.98f) { newChat = false; nav.navigate("group/new") }.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.GroupAdd, null, tint = MaterialTheme.colorScheme.onPrimary)
                    }
                    Spacer(Modifier.width(16.dp))
                    Text(t("Nuovo gruppo"), style = MaterialTheme.typography.titleMedium)
                }
                Row(
                    Modifier.fillMaxWidth().bounceClick(0.98f) { newChat = false; nav.navigate(Routes.chat(Messenger.SELF)) }.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) { Text("📝", fontSize = 22.sp) }
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(t("Note per te"), style = MaterialTheme.typography.titleMedium)
                        Text(t("Appunti, link e foto che restano solo sul tuo telefono"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (!com.monolith.app.kids.Kids.edition && com.monolith.app.ui.components.featureOn("invites")) Row(
                    Modifier.fillMaxWidth().bounceClick(0.98f) { newChat = false; pasteLink = true }.padding(horizontal = 24.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Link, null)
                    }
                    Spacer(Modifier.width(16.dp))
                    Text(t("Entra con un link"), style = MaterialTheme.typography.titleMedium)
                }
                SectionLabel(t("Amici"))
                val list = friends.filter { it.status == FriendStatus.FRIEND }
                if (list.isEmpty()) Text(t("Non hai ancora amici. Cercali per username nella scheda Amici."), Modifier.padding(horizontal = 24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(list, key = { it.pubkey }) { f ->
                        Row(
                            Modifier.fillMaxWidth().bounceClick(0.98f) { newChat = false; nav.navigate(Routes.chat(f.pubkey)) }.padding(horizontal = 24.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Avatar(f.emoji, 44.dp, online = isOnline(f.pubkey))
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(f.displayName, style = MaterialTheme.typography.titleMedium)
                                Text("@" + f.username, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConversationRow(
    r: ConvRow,
    typingPk: String?,
    people: Map<String, Friend>,
    modifier: Modifier,
    mention: Boolean = false,
    draft: String? = null,
    pinned: Boolean = false,
    markedUnread: Boolean = false,
    onLongClick: () -> Unit = {},
    onClick: () -> Unit,
) {
    Row(modifier.fillMaxWidth().combinedClickable(onClick = onClick, onLongClick = onLongClick).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(r.emoji, 54.dp, Modifier.sharedElementKey("avatar-" + r.conv), online = r.online)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (!r.isGroup) {
                    com.monolith.app.ui.components.FavStar(r.conv)
                    com.monolith.app.ui.components.VerifiedBadge(r.conv, 15.dp)
                    com.monolith.app.ui.components.BondBadge(r.conv)
                }
            }
            AnimatedContent(typingPk != null, label = "preview") { isTyping ->
                if (isTyping) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text((if (r.isGroup) (people[typingPk]?.displayName ?: "") + " " else "") + t("sta scrivendo"), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.width(6.dp))
                        TypingDots()
                    }
                } else if (!draft.isNullOrBlank()) {
                    Text(
                        t("Bozza") + ": " + draft.replace('\n', ' '), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val m = r.last
                        if (m != null && m.outgoing && m.kind != "system" && m.kind != "call") {
                            StatusTicks(m.status, MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(4.dp))
                        }
                        val prefix = if (r.isGroup && m != null && !m.outgoing && m.kind != "system") (people[m.sender]?.displayName?.substringBefore(' ') ?: "") + ": " else ""
                        Text(
                            if (m == null) t("Gruppo creato") else prefix + Graph.messenger.previewText(m),
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (r.unread > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (r.unread > 0) FontWeight.Medium else FontWeight.Normal,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (pinned) { Icon(Icons.Rounded.PushPin, t("Fissata"), Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant); Spacer(Modifier.width(4.dp)) }
                Text(r.last?.let { Fmt.chatStamp(it.ts) } ?: "", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.height(6.dp))
            // marked as unread by hand
            if (markedUnread && r.unread == 0) Box(Modifier.size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
            AnimatedVisibility(r.unread > 0, enter = scaleIn(Motion.bouncy()), exit = scaleOut()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // someone tagged me in there
                    if (mention) {
                        Box(
                            Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) { Text("@", color = MaterialTheme.colorScheme.onPrimaryContainer, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                        Spacer(Modifier.width(4.dp))
                    }
                    Box(
                        Modifier.heightIn(min = 22.dp).widthIn(min = 22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text(r.unread.toString(), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall) }
                }
            }
        }
    }
}

// ====================================================================== chat

/** what a group or shard room needs to highlight tags: names to look for, mine, the rooms, the titles next to names */
internal class TagCtx(
    val names: List<String>,
    val mine: List<String>,
    val rooms: Map<String, String>,
    val onRoom: (String) -> Unit,
    val titleOf: (String) -> String?,
    /** the colour of someone's role in a shard */
    val colorOf: (String) -> Color? = { null },
)

private sealed class ChatItem(val key: String) {
    class Msg(val m: Message, val showName: Boolean) : ChatItem(m.id)
    class Day(val label: String, k: String) : ChatItem(k)
}

private fun hasPerm(ctx: android.content.Context, p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatScreen(nav: NavHostController, conv: String, focus: String = "") {
    val ctx = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val uiScope = rememberCoroutineScope()
    val isGroup = conv.startsWith("g:")
    val isRoom = com.monolith.app.net.Shard.isRoomConv(conv)
    val messages by remember(conv) { Graph.db.messages().conversation(conv) }.collectAsState(initial = emptyList())
    val autoTr by com.monolith.app.net.Translate.auto.collectAsState()
    val translateOn = com.monolith.app.ui.components.featureOn("translate")
    val autoTranslate = translateOn && conv in autoTr
    LaunchedEffect(conv, autoTranslate, messages.size) {
        if (!autoTranslate) return@LaunchedEffect
        // the latest messages of the others, one at a time: those already in my language stay as they are
        messages.filter { !it.outgoing && (it.kind == "text") && it.text.isNotBlank() }.takeLast(40).forEach { m ->
            if (com.monolith.app.net.Translate.shown[m.id] == null) com.monolith.app.net.Translate.message(m.id, m.text)
        }
    }
    val downloadingLang by com.monolith.app.net.Translate.downloading.collectAsState()
    LaunchedEffect(downloadingLang) {
        downloadingLang?.let { Toast.makeText(ctx, t("Scarico la lingua {0} per tradurre sul telefono: serve solo la prima volta", com.monolith.app.net.Translate.nameOf(it)), Toast.LENGTH_LONG).show() }
    }
    val friend by remember(conv) { Graph.db.friends().observe(conv) }.collectAsState(initial = null)
    val group by remember(conv) { Graph.db.groups().observe(conv.removePrefix("g:")) }.collectAsState(initial = null)
    // a group that disappears while open (left from another screen, deleted by its creator): close the chat once
    var groupSeen by remember(conv) { mutableStateOf(false) }
    LaunchedEffect(group) { if (group != null) groupSeen = true else if (groupSeen && conv.startsWith("g:")) nav.back() }
    val people by remember { Graph.db.friends().all() }.collectAsState(initial = emptyList())
    val reactions by remember(conv) { Graph.db.social().reactions(conv) }.collectAsState(initial = emptyList())
    val votes by remember(conv) { Graph.db.social().votes(conv) }.collectAsState(initial = emptyList())
    val setting by remember(conv) { Graph.db.social().setting(conv) }.collectAsState(initial = null)
    val online by Graph.messenger.online.collectAsState()
    val typingMap by Graph.messenger.typing.collectAsState()
    val tick = rememberTicker(5_000)
    val myPub = Graph.identity.keys?.pub ?: ""
    val openedAt = remember { now() }
    // Monolith Kids: what the parent allows (the chat with the parent is always open)
    val kidRules by com.monolith.app.kids.Kids.rules.collectAsState()
    val kidParent by com.monolith.app.kids.Kids.parent.collectAsState()
    val kidLimit = com.monolith.app.kids.Kids.isKid && conv != kidParent?.pk
    val voiceOff by rememberUpdatedState(kidLimit && !kidRules.voice)
    // groups and shard rooms: who writes, who moderates, the look chosen by the administrators
    val shardsAll by Graph.shards.all.collectAsState()
    val metaAll by Graph.groupMeta.all.collectAsState()
    val roomOf = remember(conv, shardsAll) { Graph.shards.ofConv(conv) }
    val isHub = roomOf?.first?.open == true
    val gMeta = if (isGroup && !isRoom) metaAll[conv.removePrefix("g:")] else null
    // forum rooms have a page of their own: posts with a title, each with its thread
    roomOf?.let { (fs, fr) -> if (fr.forum) { ForumScreen(nav, conv, fs, fr); return } }
    val isSelf = conv == Messenger.SELF
    val dark = com.monolith.app.ui.theme.LocalDark.current

    var text by rememberSaveable(conv) { mutableStateOf(Graph.drafts.get(conv)) }
    var selecting by remember { mutableStateOf(setOf<String>()) }
    var forwardMany by remember { mutableStateOf<List<Message>>(emptyList()) }
    var readBy by remember { mutableStateOf<Message?>(null) }
    var remindFor by remember { mutableStateOf<Message?>(null) }
    var notifyDialog by remember { mutableStateOf(false) }
    var rulesOpen by remember { mutableStateOf(false) }
    var slowUntil by remember { mutableLongStateOf(0L) }
    var locked by remember { mutableStateOf(false) }
    var recPaused by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Pair<File, Long>?>(null) }
    // what you started writing stays here until you send it
    LaunchedEffect(text) { delay(400); Graph.drafts.set(conv, text) }
    var menu by remember { mutableStateOf(false) }
    var attach by remember { mutableStateOf(false) }
    var shareEvent by remember { mutableStateOf(false) }
    var pollDialog by remember { mutableStateOf(false) }
    var ttlDialog by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<String?>(null) }
    var actionsFor by remember { mutableStateOf<Message?>(null) }
    var reactPicker by remember { mutableStateOf<Message?>(null) }
    var replyTo by remember { mutableStateOf<Message?>(null) }
    var editing by remember { mutableStateOf<Message?>(null) }
    var recording by remember { mutableStateOf(false) }
    var recStart by remember { mutableLongStateOf(0L) }
    var recCancel by remember { mutableStateOf(false) }
    val recorder = remember { VoiceRecorder(ctx) }
    var scheduleDialog by remember { mutableStateOf(false) }
    var scratchDialog by remember { mutableStateOf(false) }
    var funSheet by remember { mutableStateOf(false) }
    var stickerSheet by remember { mutableStateOf(false) }
    var forwardOf by remember { mutableStateOf<Message?>(null) }
    var hangDialog by remember { mutableStateOf(false) }
    var wallSheet by remember { mutableStateOf(false) }
    val pins by Graph.pins.pins.collectAsState()
    val savedList by Graph.saved.all.collectAsState()
    val scheduledAll by Graph.scheduled.all.collectAsState()
    val scheduledHere = scheduledAll.filter { it.conv == conv }

    DisposableEffect(conv) {
        Graph.messenger.activeConv.value = conv
        onDispose {
            if (Graph.messenger.activeConv.value == conv) Graph.messenger.activeConv.value = null
            recorder.stop(cancel = true)
            VoicePlayer.stop()
        }
    }
    LaunchedEffect(conv) { if (!isGroup && !isSelf) Graph.rtc.ensureConnected(conv) }
    // slow mode: the time of my last message in the room
    LaunchedEffect(roomOf?.second?.slow, messages.firstOrNull { it.outgoing }?.id) {
        val r = roomOf ?: return@LaunchedEffect
        if (r.second.slow <= 0 || r.first.canManage(myPub)) { slowUntil = 0L; return@LaunchedEffect }
        val last = messages.firstOrNull { it.outgoing && it.kind != "system" }?.ts ?: 0L
        slowUntil = maxOf(slowUntil, last + r.second.slow * 1000L)
    }
    val recElapsed by produceState(0L, locked, recPaused) { while (locked) { value = recorder.elapsed(); delay(200) } }
    ShakeToNudge(conv)
    EarForVoice()
    val guarded by Graph.guard.blocked.collectAsState()
    SecureScreen(conv in guarded)
    ScreenshotWatcher(conv)
    LaunchedEffect(messages.firstOrNull()?.id) { Graph.scope.launch { Graph.messenger.markRead(conv) } }

    val names = people.associateBy { it.pubkey }
    val iAdmin = isGroup && !isRoom && Graph.groupMeta.isAdmin(group, myPub)
    val canModerate = roomOf?.first?.canManage(myPub) == true || iAdmin
    val canWrite = when {
        roomOf != null -> roomOf.first.canWrite(roomOf.second, myPub)
        gMeta?.sendAdmins == true -> iAdmin
        else -> true
    }
    val tagCtx = if (!isGroup) null else {
        val pool = if (isHub) people.filter { it.pubkey != myPub } else group?.memberList()?.mapNotNull { names[it] }.orEmpty()
        val mine = listOfNotNull(Graph.identity.profile.value?.displayName, Graph.identity.profile.value?.displayName?.substringBefore(' '))
        TagCtx(
            names = pool.flatMap { listOf(it.displayName, it.displayName.substringBefore(' ')) }.distinct(),
            mine = mine,
            rooms = roomOf?.first?.let { s -> s.rooms.filter { !it.voice && s.canSee(it, myPub) }.associate { it.name to s.conv(it) } } ?: emptyMap(),
            onRoom = { c -> if (c != conv) nav.navigate(Routes.chat(c)) },
            titleOf = { pk -> if (isRoom) Graph.shards.titleFor(conv, pk) else Graph.groupMeta.titleFor(group, pk) },
            colorOf = { pk ->
                if (!isRoom) null else Graph.shards.roleColorFor(conv, pk)?.let { key -> com.monolith.app.ui.theme.Palettes.byKey(key).let { Color(if (dark) it.dark else it.light) } }
            },
        )
    }
    val title = if (isSelf) t("Note per te") else if (isGroup) group?.name ?: t("Gruppo") else friend?.displayName ?: t("Chat")
    val emoji = if (isSelf) "📝" else if (isGroup) group?.emoji ?: "💬" else friend?.emoji ?: "🙂"
    val typing = typingMap[conv]?.takeIf { it.second > now() && tick >= 0 }
    val isOn = !isGroup && now() - (online[conv] ?: 0L) < 100_000L
    val ttl = setting?.ttlSec ?: 0L
    val subtitle = when {
        typing != null -> (if (isGroup) (names[typing.first]?.displayName ?: "") + " " else "") + t("sta scrivendo…")
        isSelf -> t("Solo sul tuo telefono")
        isHub -> t("Per tutti gli utenti di Monolith")
        isGroup -> group?.memberList()?.let { t("{0} membri", it.size) } ?: ""
        isOn -> t("online")
        (friend?.lastSeen ?: 0L) > 0L -> t("ultimo accesso {0}", Fmt.ago(friend?.lastSeen ?: 0L))
        else -> "@" + (friend?.username ?: "")
    }
    val canCall = !isRoom && !isSelf && if (isGroup) (group?.memberList()?.size ?: 99) <= CallManager.MAX_PEOPLE else friend?.status == FriendStatus.FRIEND
    val reactBy = remember(reactions) { reactions.groupBy { it.msgId } }
    val votesBy = remember(votes) { votes.groupBy { it.msgId } }

    val threadOf = remember(messages) { messages.associate { it.id to extraOf(it).optString("th") }.filterValues { it.isNotBlank() } }
    val threads = remember(threadOf, messages) { messages.filter { it.id in threadOf }.groupBy({ threadOf[it.id]!! }, { it.ts }) }
    val chatItems = remember(messages, names, threadOf) {
        val out = ArrayList<ChatItem>()
        val main = messages.filter { it.id !in threadOf }
        main.forEachIndexed { i, m ->
            val older = main.getOrNull(i + 1)
            val showName = isGroup && !m.outgoing && m.kind != "system" && (older == null || older.sender != m.sender || older.kind == "system")
            out.add(ChatItem.Msg(m, showName))
            if (older == null || !Fmt.sameDay(older.ts, m.ts)) {
                out.add(ChatItem.Day(if (Fmt.sameDay(m.ts, now())) t("Oggi") else Fmt.dayLong(m.ts), "day" + Fmt.startOfDay(m.ts)))
            }
        }
        out
    }

    fun replyRef(): ReplyRef? = replyTo?.let { ReplyRef(it.id, it.sender, Graph.messenger.previewText(it)) }

    // ---- launchers
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { PendingPhoto.set(uri, conv, replyRef()); replyTo = null; nav.navigate("photoedit") }
    }
    fun tooBig(ok: Boolean) {
        if (!ok) Graph.scope.launch(kotlinx.coroutines.Dispatchers.Main) { Toast.makeText(ctx, t("Troppo grande: al massimo 8 MB"), Toast.LENGTH_LONG).show() }
    }
    val pickVideo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) Graph.scope.launch { tooBig(Graph.messenger.sendVideo(conv, uri)) }
    }
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) Graph.scope.launch { tooBig(Graph.messenger.sendFile(conv, uri)) }
    }
    val pickOnce = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) { PendingPhoto.set(uri, conv, null, once = true); nav.navigate("photoedit") }
    }
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val u = cameraUri
        if (ok && u != null) { PendingPhoto.set(u, conv, replyRef()); replyTo = null; nav.navigate("photoedit") }
    }
    fun launchCamera() {
        val dir = File(ctx.cacheDir, "camera").apply { mkdirs() }
        val f = File(dir, "IMG_${System.currentTimeMillis()}.jpg")
        val u = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
        cameraUri = u
        takePhoto.launch(u)
    }
    val camPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> if (ok) launchCamera() }
    var pendingVideo by remember { mutableStateOf(false) }
    val callPerms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res[Manifest.permission.RECORD_AUDIO] == true || hasPerm(ctx, Manifest.permission.RECORD_AUDIO)) Graph.calls.startCall(conv, pendingVideo)
    }
    fun call(video: Boolean) {
        if (kidLimit && (!kidRules.calls || (video && !kidRules.video))) {
            Toast.makeText(ctx, t("Il tuo genitore ha messo in pausa le chiamate"), Toast.LENGTH_SHORT).show()
            return
        }
        pendingVideo = video
        val need = buildList {
            if (!hasPerm(ctx, Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
            if (video && !hasPerm(ctx, Manifest.permission.CAMERA)) add(Manifest.permission.CAMERA)
        }
        if (need.isEmpty()) Graph.calls.startCall(conv, video) else callPerms.launch(need.toTypedArray())
    }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val locPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.any { it }) {
            Graph.location.watch(true)
            Graph.scope.launch {
                var waited = 0
                while (Graph.location.me.value == null && waited < 15_000) { delay(500); waited += 500 }
                Graph.location.watch(false)
                Graph.location.me.value?.let { Graph.messenger.sendLocationPin(conv, it.latitude, it.longitude) }
            }
        }
    }

    GroupTheme(gMeta?.color.orEmpty()) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).imePadding()) {
        // ---- top bar (or the bar of the chosen messages)
        val chosen = messages.filter { it.id in selecting }
        if (selecting.isNotEmpty()) SelectionBar(
            chosen.size,
            canCopy = chosen.any { it.text.isNotBlank() },
            canDeleteForAll = !isSelf && chosen.all { it.outgoing && it.kind != "deleted" && it.kind != "system" },
            onClose = { selecting = emptySet() },
            onCopy = { copyMessages(ctx, chosen, names); selecting = emptySet() },
            onForward = { forwardMany = chosen.filter { it.kind != "system" && it.kind != "deleted" && it.kind != "call" }; selecting = emptySet() },
            onDeleteMe = { val l = chosen; selecting = emptySet(); Graph.scope.launch { l.forEach { Graph.messenger.deleteForMe(it) } } },
            onDeleteAll = { val l = chosen; selecting = emptySet(); Graph.scope.launch { l.forEach { Graph.messenger.deleteForEveryone(it) } } },
        ) else Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.back() }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, t("Indietro")) }
                fun openInfo() {
                    when {
                        isSelf -> {}
                        !isGroup -> nav.navigate(Routes.profile(conv))
                        roomOf != null -> nav.navigate(Routes.shard(roomOf.first.id))
                        !com.monolith.app.net.Shard.isHiddenGroup(conv.removePrefix("g:")) -> nav.navigate("groupinfo/" + Uri.encode(conv.removePrefix("g:")))
                    }
                }
                Avatar(
                    emoji, 42.dp,
                    Modifier.sharedElementKey("avatar-$conv").bounceClick(0.9f) { openInfo() },
                    online = isOn,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f).bounceClick(0.99f) { openInfo() }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        if (!isGroup) com.monolith.app.ui.components.VerifiedBadge(conv, 15.dp)
                        if (!isGroup) com.monolith.app.ui.components.BondBadge(conv)
                        if (friend?.verified == true) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.Verified, t("Verificato"), Modifier.size(16.dp))
                        }
                        if (ttl > 0) {
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Rounded.Timer, t("Messaggi effimeri"), Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    AnimatedContent(
                        subtitle,
                        transitionSpec = { (slideInVertically { it / 2 } + fadeIn()) togetherWith (slideOutVertically { -it / 2 } + fadeOut()) },
                        label = "sub",
                    ) { s -> Text(s, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1) }
                }
                if (canCall) {
                    IconButton(onClick = { call(true) }) { Icon(Icons.Rounded.Videocam, t("Videochiamata")) }
                    IconButton(onClick = { call(false) }) { Icon(Icons.Rounded.Call, t("Chiama")) }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, t("Altro")) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        if (isGroup && !isRoom && !com.monolith.app.net.Shard.isHiddenGroup(conv.removePrefix("g:"))) {
                            DropdownMenuItem(text = { Text(t("Info gruppo")) }, leadingIcon = { Icon(Icons.Rounded.Info, null) }, onClick = { menu = false; nav.navigate("groupinfo/" + Uri.encode(conv.removePrefix("g:"))) })
                        }
                        DropdownMenuItem(text = { Text(t("Media, link e file")) }, leadingIcon = { Icon(Icons.Rounded.PhotoLibrary, null) }, onClick = { menu = false; nav.navigate("media/" + Uri.encode(conv) + "?search=false") })
                        DropdownMenuItem(text = { Text(t("Cerca nella chat")) }, leadingIcon = { Icon(Icons.Rounded.Search, null) }, onClick = { menu = false; nav.navigate("media/" + Uri.encode(conv) + "?search=true") })
                        if (translateOn && !isSelf) DropdownMenuItem(
                            text = { Text(if (autoTranslate) t("Smetti di tradurre") else t("Traduci in automatico")) },
                            leadingIcon = { Icon(Icons.Rounded.Translate, null) },
                            onClick = {
                                menu = false
                                com.monolith.app.net.Translate.setAuto(conv, !autoTranslate)
                                if (autoTranslate) messages.forEach { com.monolith.app.net.Translate.hide(it.id) }
                            },
                        )
                        if (!isGroup && !isSelf && friend?.status == FriendStatus.FRIEND && com.monolith.app.ui.components.featureOn("duo")) {
                            DropdownMenuItem(text = { Text(t("Schermo unito")) }, leadingIcon = { Icon(Icons.Rounded.Devices, null) }, onClick = { menu = false; nav.navigate("duo/$conv") })
                        }
                        if (com.monolith.app.ui.components.featureOn("concert") && (!kidLimit || kidRules.games) && (isGroup && !isHub && !com.monolith.app.net.Shard.isHiddenGroup(conv.removePrefix("g:")) || (isRoom && !isHub))) {
                            DropdownMenuItem(text = { Text(t("Concerto")) }, leadingIcon = { Icon(Icons.Rounded.MusicNote, null) }, onClick = { menu = false; nav.navigate("concert/" + Uri.encode(conv)) })
                        }
                        if (!isSelf) DropdownMenuItem(text = { Text(t("Trillo")) }, leadingIcon = { Icon(Icons.Rounded.Vibration, null) }, onClick = {
                            menu = false
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            Graph.scope.launch { Graph.messenger.sendNudge(conv) }
                        })
                        DropdownMenuItem(text = { Text(t("Messaggi effimeri")) }, leadingIcon = { Icon(Icons.Rounded.Timer, null) }, onClick = { menu = false; ttlDialog = true })
                        DropdownMenuItem(text = { Text(t("Sfondo")) }, leadingIcon = { Icon(Icons.Rounded.Wallpaper, null) }, onClick = { menu = false; wallSheet = true })
                        val blocked = conv in guarded
                        if (!isSelf) DropdownMenuItem(
                            text = { Text(if (blocked) t("Riattiva gli screenshot") else t("Blocca gli screenshot")) },
                            leadingIcon = { Icon(Icons.Rounded.Screenshot, null) },
                            onClick = { menu = false; Graph.scope.launch { Graph.messenger.setScreenBlock(conv, !blocked) } },
                        )
                        if (isGroup) {
                            val muted = setting?.muted == true
                            DropdownMenuItem(
                                text = { Text(t("Notifiche")) },
                                leadingIcon = { Icon(if (muted) Icons.Rounded.NotificationsOff else Icons.Rounded.Notifications, null) },
                                onClick = { menu = false; notifyDialog = true },
                            )
                        }
                        DropdownMenuItem(text = { Text(t("Svuota chat")) }, onClick = { menu = false; confirm = "clear" })
                        if (isGroup && !isRoom) DropdownMenuItem(text = { Text(t("Lascia il gruppo")) }, onClick = { menu = false; confirm = "leave" })
                        else if (friend?.status == FriendStatus.FRIEND) DropdownMenuItem(text = { Text(t("Rimuovi amico")) }, onClick = { menu = false; confirm = "unfriend" })
                    }
                }
            }
        }

        // ---- messages
        val listState = rememberLazyListState()
        LaunchedEffect(messages.firstOrNull()?.id) { if (listState.firstVisibleItemIndex < 3) listState.animateScrollToItem(0) }
        fun scrollToMsg(id: String) {
            val idx = chatItems.indexOfFirst { it.key == id }
            if (idx >= 0) uiScope.launch { listState.animateScrollToItem(idx + if (typing != null) 1 else 0) }
        }
        // opened from search: go to that message once
        var focused by remember(conv) { mutableStateOf(false) }
        LaunchedEffect(chatItems.size, focus) {
            if (!focused && focus.isNotBlank() && chatItems.any { it.key == focus }) { focused = true; scrollToMsg(focus) }
        }
        val pinned = pins[conv]?.let { id -> messages.firstOrNull { it.id == id && it.kind != "deleted" } }
        PinnedBar(
            pinned?.let { Graph.messenger.previewText(it) },
            onOpen = { pinned?.let { scrollToMsg(it.id) } },
            onUnpin = { Graph.scope.launch { Graph.messenger.pin(conv, null) } },
        )
        Box(Modifier.weight(1f).fillMaxWidth()) {
        ChatWallpaper(conv, Modifier.matchParentSize())
        LazyColumn(Modifier.fillMaxSize(), state = listState, reverseLayout = true, contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)) {
            if (typing != null) {
                item(key = "typing") {
                    Row(Modifier.animateItem().padding(vertical = 4.dp)) {
                        Surface(shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            TypingDots(Modifier.padding(horizontal = 16.dp, vertical = 14.dp))
                        }
                    }
                }
            }
            items(chatItems, key = { it.key }) { item ->
                when (item) {
                    is ChatItem.Day -> Box(Modifier.fillMaxWidth().animateItem().padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(item.label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp))
                        }
                    }
                    is ChatItem.Msg -> Box(
                        Modifier.animateItem().clip(RoundedCornerShape(14.dp))
                            .background(if (item.m.id in selecting) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent),
                    ) {
                    MessageRow(
                        item.m, item.showName, names, myPub,
                        reactBy[item.m.id].orEmpty(), votesBy[item.m.id].orEmpty(),
                        isNew = item.m.ts > openedAt,
                        modifier = Modifier,
                        onLongPress = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            if (selecting.isNotEmpty()) selecting = if (it.id in selecting) selecting - it.id else selecting + it.id else actionsFor = it
                        },
                        onPhoto = { path -> nav.navigate(Routes.photo(path, "photo-" + item.m.id)) },
                        onAddEvent = { ev ->
                            Graph.scope.launch { Graph.messenger.saveEvent(ev, notifyInvitees = false) }
                            Toast.makeText(ctx, t("Aggiunto all'agenda"), Toast.LENGTH_SHORT).show()
                        },
                        onOpenMap = { lat, lon -> runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:$lat,$lon?q=$lat,$lon"))) } },
                        onQuote = { id -> scrollToMsg(id) },
                        onReact = { m, e -> Graph.scope.launch { Graph.messenger.react(m, e) } },
                        onRoute = { nav.navigate(it) },
                        tags = tagCtx,
                        thread = threads[item.m.id],
                        onThread = { nav.navigate("thread/" + Uri.encode(conv) + "/" + item.m.id) },
                    )
                    // choosing several messages: a tap adds or removes one
                    if (selecting.isNotEmpty() && item.m.kind != "system") Box(Modifier.matchParentSize().pointerInput(item.m.id) {
                        detectTapGestures { val id = item.m.id; selecting = if (id in selecting) selecting - id else selecting + id }
                    })
                    }
                }
            }
        }
        }

        ScheduledBar(scheduledHere) { sc -> com.monolith.app.service.ScheduledSender.cancel(ctx, sc.id) }

        // ---- reply / edit banner
        AnimatedVisibility(replyTo != null || editing != null, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
            val m = editing ?: replyTo
            Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(3.dp).height(36.dp).background(MaterialTheme.colorScheme.primary))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            if (editing != null) t("Modifica messaggio") else t("Rispondi a {0}", if (m?.outgoing == true) t("te") else names[m?.sender]?.displayName ?: ""),
                            style = MaterialTheme.typography.labelMedium,
                        )
                        Text(m?.let { Graph.messenger.previewText(it) } ?: "", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { if (editing != null) text = ""; replyTo = null; editing = null }) { Icon(Icons.Rounded.Close, t("Annulla")) }
                }
            }
        }

        if (isGroup && canWrite) {
            val members = if (isHub) people.filter { it.pubkey != myPub && it.displayName.isNotBlank() } else group?.memberList()?.filter { it != myPub }?.mapNotNull { names[it] }.orEmpty()
            MentionBar(text, members) { text = it }
        }

        // ---- composer
        if (kidLimit && !kidRules.chat) com.monolith.app.kids.KidPausedBar(t("Le chat sono in pausa. La chat con il tuo genitore resta sempre aperta."))
        else if (!canWrite) ReadOnlyBar(if (roomOf != null) t("Qui scrivono solo il fondatore e i moderatori") else t("In questo gruppo scrivono solo gli amministratori"))
        else if (preview != null) preview?.let { pv ->
            VoicePreviewBar(pv.first, pv.second, onDelete = { pv.first.delete(); preview = null }) {
                preview = null
                val r = replyRef(); replyTo = null
                Graph.scope.launch { Graph.messenger.sendVoice(conv, pv.first, pv.second, r) }
            }
        }
        else if (locked) VoiceLockedBar(
            recElapsed, recPaused,
            onPause = { if (recPaused) recorder.resume() else recorder.pause(); recPaused = !recPaused },
            onStop = { val res = recorder.stop(cancel = false); locked = false; recording = false; recPaused = false; preview = res },
            onCancel = { recorder.stop(cancel = true); locked = false; recording = false; recPaused = false },
            onSend = {
                val res = recorder.stop(cancel = false)
                locked = false; recording = false; recPaused = false
                if (res != null) { val r = replyRef(); replyTo = null; Graph.scope.launch { Graph.messenger.sendVoice(conv, res.first, res.second, r) } }
            },
        )
        else if (roomOf != null && Graph.shards.mustAcceptRules(roomOf.first)) RulesBar { rulesOpen = true }
        else if (slowUntil > now()) SlowBar(slowUntil) { slowUntil = 0L }
        else Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            Row(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
                AnimatedContent(recording, label = "composer", modifier = Modifier.weight(1f)) { rec ->
                    if (rec) {
                        val elapsed by produceState(0L, recStart) { while (true) { value = now() - recStart; delay(200) } }
                        Row(Modifier.fillMaxWidth().height(48.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            PulseDot(size = 12.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(Fmt.duration(elapsed), style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.width(12.dp))
                            Text(
                                if (recCancel) t("Rilascia per annullare") else t("← annulla · ↑ blocca"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Box {
                                IconButton(onClick = { attach = true }) { Icon(Icons.Rounded.Add, t("Allega")) }
                                DropdownMenu(expanded = attach, onDismissRequest = { attach = false }) {
                                    val photosOk = !kidLimit || kidRules.photos
                                    if (photosOk) DropdownMenuItem(text = { Text(t("Galleria")) }, leadingIcon = { Icon(Icons.Rounded.Image, null) }, onClick = {
                                        attach = false; pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    })
                                    if (photosOk) DropdownMenuItem(text = { Text(t("Fotocamera")) }, leadingIcon = { Icon(Icons.Rounded.PhotoCamera, null) }, onClick = {
                                        attach = false
                                        if (hasPerm(ctx, Manifest.permission.CAMERA)) launchCamera() else camPerm.launch(Manifest.permission.CAMERA)
                                    })
                                    if (photosOk) DropdownMenuItem(text = { Text(t("Video")) }, leadingIcon = { Icon(Icons.Rounded.Videocam, null) }, onClick = {
                                        attach = false; pickVideo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                                    })
                                    if (photosOk) DropdownMenuItem(text = { Text(t("File")) }, leadingIcon = { Icon(Icons.Rounded.AttachFile, null) }, onClick = {
                                        attach = false; pickFile.launch(arrayOf("*/*"))
                                    })
                                    DropdownMenuItem(text = { Text(t("Sondaggio")) }, leadingIcon = { Icon(Icons.Rounded.BarChart, null) }, onClick = { attach = false; pollDialog = true })
                                    DropdownMenuItem(text = { Text(t("Posizione attuale")) }, leadingIcon = { Icon(Icons.Rounded.LocationOn, null) }, onClick = {
                                        attach = false; locPerm.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                    })
                                    DropdownMenuItem(text = { Text(t("Evento dall'agenda")) }, leadingIcon = { Icon(Icons.Rounded.Event, null) }, onClick = { attach = false; shareEvent = true })
                                    // a photo that disappears could not be seen by the parent: never in Monolith Kids
                                    if (!com.monolith.app.kids.Kids.edition) DropdownMenuItem(text = { Text(t("Foto a vista unica")) }, leadingIcon = { Icon(Icons.Rounded.LooksOne, null) }, onClick = {
                                        attach = false; pickOnce.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                    })
                                    if (!kidLimit || kidRules.games) DropdownMenuItem(text = { Text(t("Giochi e dadi")) }, leadingIcon = { Icon(Icons.Rounded.SportsEsports, null) }, onClick = { attach = false; funSheet = true })
                                    if (photosOk) DropdownMenuItem(text = { Text(t("Sticker")) }, leadingIcon = { Icon(Icons.Rounded.EmojiEmotions, null) }, onClick = { attach = false; stickerSheet = true })
                                    DropdownMenuItem(text = { Text(t("Messaggio da grattare")) }, leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null) }, onClick = { attach = false; scratchDialog = true })
                                    DropdownMenuItem(text = { Text(t("Programma messaggio")) }, leadingIcon = { Icon(Icons.Rounded.Schedule, null) }, onClick = { attach = false; scheduleDialog = true })
                                }
                            }
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(24.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest).padding(horizontal = 16.dp, vertical = 12.dp),
                            ) {
                                BasicTextField(
                                    value = text,
                                    onValueChange = {
                                        text = it
                                        if (it.isNotBlank() && editing == null) Graph.scope.launch { Graph.messenger.typing(conv) }
                                    },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    visualTransformation = if (tagCtx != null) {
                                        val accent = MaterialTheme.colorScheme.primary
                                        remember(accent, tagCtx.names) { com.monolith.app.ui.components.TagHighlight(accent, tagCtx.names) }
                                    } else androidx.compose.ui.text.input.VisualTransformation.None,
                                    maxLines = 6,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                                    modifier = Modifier.fillMaxWidth(),
                                    decorationBox = { inner ->
                                        if (text.isEmpty()) Text(t("Messaggio"), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        inner()
                                    },
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                AnimatedContent(
                    text.isNotBlank() || editing != null,
                    transitionSpec = { (scaleIn(Motion.bouncy(), 0.5f) + fadeIn()) togetherWith (scaleOut(targetScale = 0.5f) + fadeOut()) },
                    label = "send",
                ) { canSend ->
                    if (canSend) {
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).bounceClick(0.85f) {
                                val tx = text
                                roomOf?.first?.let { s ->
                                    Graph.shards.badWord(s, tx)?.let { w -> Toast.makeText(ctx, t("Questa parola non è permessa qui: {0}", w), Toast.LENGTH_SHORT).show(); return@bounceClick }
                                }
                                text = ""
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                roomOf?.let { (s, r) -> if (r.slow > 0 && !s.canManage(myPub) && editing == null) slowUntil = now() + r.slow * 1000L }
                                val ed = editing
                                if (ed != null) {
                                    editing = null
                                    Graph.scope.launch { Graph.messenger.editMessage(ed, tx) }
                                } else {
                                    val r = replyRef()
                                    replyTo = null
                                    Graph.scope.launch { Graph.messenger.sendText(conv, tx, r) }
                                }
                            },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.AutoMirrored.Rounded.Send, t("Invia"), tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp)) }
                    } else {
                        val recScale by animateFloatAsState(if (recording) 1.35f else 1f, Motion.bouncy(), label = "mic")
                        Box(
                            Modifier.size(48.dp).graphicsLayer { scaleX = recScale; scaleY = recScale }.clip(CircleShape)
                                .background(if (recording) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                                .pointerInput(conv) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown()
                                        if (voiceOff) {
                                            Toast.makeText(ctx, t("Il tuo genitore ha messo in pausa i vocali"), Toast.LENGTH_SHORT).show()
                                            return@awaitEachGesture
                                        }
                                        if (!hasPerm(ctx, Manifest.permission.RECORD_AUDIO)) {
                                            micPerm.launch(Manifest.permission.RECORD_AUDIO)
                                            return@awaitEachGesture
                                        }
                                        if (!recorder.start()) return@awaitEachGesture
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        recStart = now()
                                        recCancel = false
                                        recording = true
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            recCancel = down.position.x - ch.position.x > 180f
                                            // slide up: the recording goes on without holding the button
                                            if (down.position.y - ch.position.y > 160f && !recCancel) {
                                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                recPaused = false
                                                locked = true
                                                break
                                            }
                                            if (!ch.pressed) break
                                        }
                                        if (locked) return@awaitEachGesture
                                        recording = false
                                        val res = recorder.stop(cancel = recCancel)
                                        if (res != null) {
                                            val r = replyRef()
                                            replyTo = null
                                            Graph.scope.launch { Graph.messenger.sendVoice(conv, res.first, res.second, r) }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Mic, t("Tieni premuto per registrare"),
                                tint = if (recording) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    }

    // ---- message actions
    actionsFor?.let { m ->
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val mine = reactions.firstOrNull { it.msgId == m.id && it.sender == myPub }?.emoji
        MonoSheet(onDismissRequest = { actionsFor = null }, sheetState = state, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Column(Modifier.padding(bottom = 24.dp)) {
                if (m.kind != "system" && m.kind != "call" && m.kind != "deleted") {
                    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        (gMeta?.reactions?.takeIf { it.isNotEmpty() } ?: Messenger.QUICK_REACTIONS).forEachIndexed { i, e ->
                            com.monolith.app.ui.components.PopIn(i * 35) {
                                Box(
                                    Modifier.size(50.dp).clip(CircleShape)
                                        .background(if (mine == e) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest)
                                        .bounceClick(0.8f) {
                                            actionsFor = null
                                            Graph.scope.launch { Graph.messenger.react(m, if (mine == e) "" else e) }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) { Text(e, fontSize = 24.sp) }
                            }
                        }
                        Box(
                            Modifier.size(50.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).bounceClick(0.8f) { reactPicker = m; actionsFor = null },
                            contentAlignment = Alignment.Center,
                        ) { Icon(Icons.Rounded.Add, t("Altre emoji")) }
                    }
                    Spacer(Modifier.height(12.dp))
                    ActionRow(Icons.AutoMirrored.Rounded.Reply, t("Rispondi")) { replyTo = m; editing = null; actionsFor = null }
                    if (!isSelf && extraOf(m).optString("th").isBlank()) {
                        ActionRow(Icons.Rounded.Forum, t("Rispondi nel thread")) { actionsFor = null; nav.navigate("thread/" + Uri.encode(conv) + "/" + m.id) }
                    }
                    ActionRow(Icons.Rounded.Checklist, t("Seleziona")) { actionsFor = null; selecting = setOf(m.id) }
                    if (translateOn && m.kind == "text" && m.text.isNotBlank()) {
                        val tr = com.monolith.app.net.Translate.shown[m.id]
                        ActionRow(Icons.Rounded.Translate, if (tr != null) t("Mostra l'originale") else t("Traduci")) {
                            actionsFor = null
                            if (tr != null) com.monolith.app.net.Translate.hide(m.id)
                            else uiScope.launch {
                                when (com.monolith.app.net.Translate.message(m.id, m.text)) {
                                    is com.monolith.app.net.Translate.Outcome.Same -> Toast.makeText(ctx, t("È già nella tua lingua"), Toast.LENGTH_SHORT).show()
                                    is com.monolith.app.net.Translate.Outcome.Unknown -> Toast.makeText(ctx, t("Non riconosco la lingua di questo messaggio"), Toast.LENGTH_SHORT).show()
                                    is com.monolith.app.net.Translate.Outcome.Failed -> Toast.makeText(ctx, t("Non riesco a tradurlo adesso: la prima volta serve la connessione"), Toast.LENGTH_LONG).show()
                                    else -> {}
                                }
                            }
                        }
                    }
                    ActionRow(Icons.Rounded.Alarm, t("Ricordamelo")) { actionsFor = null; remindFor = m }
                    if (m.outgoing && isGroup && !isHub) ActionRow(Icons.Rounded.Info, t("Letto da")) { actionsFor = null; readBy = m }
                }
                if (m.kind != "system" && m.kind != "call" && m.kind != "deleted" && (!isHub || canModerate)) {
                    val isPinned = pins[conv] == m.id
                    ActionRow(Icons.Rounded.PushPin, if (isPinned) t("Togli dalla cima") else t("Fissa in alto")) {
                        actionsFor = null
                        Graph.scope.launch { Graph.messenger.pin(conv, if (isPinned) null else m.id) }
                    }
                }
                val saveOwner = if (!conv.startsWith("g:")) conv else if (!m.outgoing) m.sender else null
                if (saveOwner != null && m.kind in setOf("text", "photo", "voice", "loc", "place", "scratch") && m.extra?.contains("\"once\":true") != true) {
                    val isSaved = savedList.any { it.msgId == m.id }
                    ActionRow(if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (isSaved) t("Togli dai salvati") else t("Salva nel profilo")) {
                        actionsFor = null
                        if (isSaved) Graph.saved.unsaveMessage(m.id) else Graph.saved.save(saveOwner, m)
                        android.widget.Toast.makeText(ctx, if (isSaved) t("Tolto dai salvati") else t("Salvato nel profilo"), android.widget.Toast.LENGTH_SHORT).show()
                    }
                }
                val isOnce = m.extra?.contains("\"once\":true") == true
                if (m.kind in setOf("text", "scratch", "photo", "voice", "sticker") && !isOnce && (m.mediaPath != null || m.kind == "text" || m.kind == "scratch")) {
                    ActionRow(Icons.AutoMirrored.Rounded.Forward, t("Inoltra")) { actionsFor = null; forwardOf = m }
                }
                if (m.kind == "sticker" && !m.outgoing && m.mediaPath != null) {
                    ActionRow(Icons.Rounded.EmojiEmotions, t("Salva tra i miei sticker")) {
                        actionsFor = null
                        val ok = Stickers.adopt(m.mediaPath)
                        Toast.makeText(ctx, if (ok) t("Sticker salvato") else t("Non è stato possibile salvarlo"), Toast.LENGTH_SHORT).show()
                    }
                }
                if (m.text.isNotBlank() && m.kind != "system") {
                    ActionRow(Icons.Rounded.ContentCopy, t("Copia")) {
                        ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("msg", m.text))
                        actionsFor = null
                    }
                }
                if (m.outgoing && (m.kind == "text")) {
                    ActionRow(Icons.Rounded.Edit, t("Modifica")) { editing = m; replyTo = null; text = m.text; actionsFor = null }
                }
                if (m.outgoing && m.kind != "deleted" && m.kind != "system" && m.kind != "call") {
                    ActionRow(Icons.Rounded.DeleteOutline, t("Elimina per tutti")) {
                        actionsFor = null
                        Graph.scope.launch { Graph.messenger.deleteForEveryone(m) }
                    }
                }
                // founder and moderators of a shard, administrators of a group
                if (!m.outgoing && canModerate && m.kind != "deleted" && m.kind != "system" && m.kind != "call") {
                    ActionRow(Icons.Rounded.DeleteOutline, t("Elimina per tutti")) {
                        actionsFor = null
                        Graph.scope.launch { Graph.messenger.moderatorDelete(m); if (isRoom) Graph.shards.logDelete(conv, m.sender) }
                    }
                    val who = names[m.sender]?.displayName ?: t("Qualcuno")
                    val shardOf = roomOf?.first
                    if (shardOf?.open == true && m.sender != shardOf.owner && m.sender !in shardOf.mods) {
                        ActionRow(Icons.Rounded.Block, t("Escludi {0} dallo Shard", who)) {
                            actionsFor = null
                            Graph.scope.launch { Graph.shards.setBanned(shardOf.id, m.sender, true) }
                            Toast.makeText(ctx, t("{0} non può più entrare", who), Toast.LENGTH_SHORT).show()
                        }
                    } else if (iAdmin && m.sender != group?.admin && m.sender in group?.memberList().orEmpty()) {
                        ActionRow(Icons.Rounded.PersonRemove, t("Togli {0} dal gruppo", who)) {
                            actionsFor = null
                            Graph.scope.launch { Graph.messenger.removeFromGroup(conv.removePrefix("g:"), m.sender) }
                        }
                    }
                }
                ActionRow(Icons.Rounded.DeleteOutline, t("Elimina per me")) {
                    actionsFor = null
                    Graph.scope.launch { Graph.messenger.deleteForMe(m) }
                }
            }
        }
    }
    readBy?.let { m -> ReadBySheet(m, group, names) { readBy = null } }
    remindFor?.let { m ->
        RemindDialog(onDismiss = { remindFor = null }) { at ->
            com.monolith.app.service.MessageReminders.add(ctx, conv, m.id, title + ": " + Graph.messenger.previewText(m), at)
            remindFor = null
            Toast.makeText(ctx, t("Te lo ricordo {0} alle {1}", Fmt.dayShort(at), Fmt.time(at)), Toast.LENGTH_SHORT).show()
        }
    }
    if (notifyDialog) NotifyDialog(conv) { notifyDialog = false }
    if (rulesOpen) roomOf?.let { (s, _) -> RulesDialog(s, onDismiss = { rulesOpen = false }) { rulesOpen = false } }
    if (forwardMany.isNotEmpty()) {
        val list = forwardMany
        ForwardSheet(onDismiss = { forwardMany = emptyList() }) { targets ->
            forwardMany = emptyList()
            Graph.scope.launch { list.sortedBy { it.ts }.forEach { m -> targets.forEach { Graph.messenger.forward(m, it) } } }
            Toast.makeText(ctx, t("Inoltrato"), Toast.LENGTH_SHORT).show()
        }
    }
    if (stickerSheet) StickerSheet(onDismiss = { stickerSheet = false }) { f ->
        stickerSheet = false
        val r = replyRef(); replyTo = null
        Graph.scope.launch { Graph.messenger.sendSticker(conv, f, r) }
    }
    forwardOf?.let { fm ->
        ForwardSheet(onDismiss = { forwardOf = null }) { targets ->
            forwardOf = null
            Graph.scope.launch { targets.forEach { Graph.messenger.forward(fm, it) } }
            Toast.makeText(ctx, t("Inoltrato"), Toast.LENGTH_SHORT).show()
        }
    }
    if (funSheet) FunSheet(onDismiss = { funSheet = false }) { id ->
        funSheet = false
        when (id) {
            "hang" -> hangDialog = true
            "board" -> {
                Graph.scope.launch { Graph.messenger.sendBoardInvite(conv) }
                nav.navigate("board/" + Uri.encode(conv))
            }
            "dice", "dice2", "coin" -> Graph.scope.launch { Graph.messenger.sendDice(conv, id) }
            else -> Graph.scope.launch { Graph.messenger.sendGame(conv, id) }
        }
    }
    if (hangDialog) HangmanDialog(onDismiss = { hangDialog = false }) { w ->
        hangDialog = false
        Graph.scope.launch { Graph.messenger.sendGame(conv, com.monolith.app.net.Games.HANG, w) }
    }
    if (wallSheet) WallpaperSheet(conv) { wallSheet = false }
    if (scratchDialog) {
        var sx by remember { mutableStateOf(text) }
        MonoDialog(
            onDismissRequest = { scratchDialog = false },
            icon = { Icon(Icons.Rounded.AutoAwesome, null) },
            title = { Text(t("Messaggio da grattare")) },
            text = {
                Column {
                    Text(t("Arriva coperto: si legge strisciando col dito."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.OutlinedTextField(sx, { sx = it.take(300) }, label = { Text(t("Messaggio")) }, modifier = Modifier.fillMaxWidth(), maxLines = 4)
                }
            },
            confirmButton = {
                TextButton(onClick = { scratchDialog = false; text = ""; Graph.scope.launch { Graph.messenger.sendScratch(conv, sx) } }, enabled = sx.isNotBlank()) { Text(t("Invia")) }
            },
            dismissButton = { TextButton(onClick = { scratchDialog = false }) { Text(t("Annulla")) } },
        )
    }
    if (scheduleDialog) {
        ScheduleDialog(text, onClose = { scheduleDialog = false }) { tx, at ->
            com.monolith.app.service.ScheduledSender.add(ctx, conv, tx, at)
            text = ""
            Toast.makeText(ctx, t("Messaggio programmato"), Toast.LENGTH_SHORT).show()
        }
    }
    reactPicker?.let { m ->
        EmojiPickerSheet(onDismiss = { reactPicker = null }) { e -> reactPicker = null; Graph.scope.launch { Graph.messenger.react(m, e) } }
    }

    if (shareEvent) {
        val events by remember { Graph.db.agenda().all() }.collectAsState(initial = emptyList())
        val upcoming = events.filter { it.start > now() - 86_400_000L && it.inviteState != InviteState.DECLINED }
        MonoSheet(onDismissRequest = { shareEvent = false }, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
            Text(t("Condividi un evento"), style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 24.dp))
            if (upcoming.isEmpty()) Text(t("Nessun evento in programma"), Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(Modifier.heightIn(max = 420.dp).padding(bottom = 24.dp)) {
                items(upcoming, key = { it.id }) { e ->
                    Row(
                        Modifier.fillMaxWidth().bounceClick(0.98f) { shareEvent = false; Graph.scope.launch { Graph.messenger.shareEventInChat(conv, e) } }
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(e.emoji, fontSize = 26.sp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(e.title, style = MaterialTheme.typography.titleMedium)
                            Text(Fmt.dayShort(e.start) + if (e.allDay) "" else " · " + Fmt.time(e.start), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (pollDialog) PollDialog(onDismiss = { pollDialog = false }) { q, opts, multi ->
        pollDialog = false
        Graph.scope.launch { Graph.messenger.sendPoll(conv, q, opts, multi) }
    }

    if (ttlDialog) {
        val options = listOf(0L to t("Disattivati"), 3600L to t("1 ora"), 86400L to t("24 ore"), 604800L to t("7 giorni"))
        MonoDialog(
            onDismissRequest = { ttlDialog = false },
            title = { Text(t("Messaggi effimeri")) },
            text = {
                Column {
                    Text(t("I nuovi messaggi spariranno dopo il tempo scelto, per tutti nella chat."), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    options.forEach { (sec, label) ->
                        Row(Modifier.fillMaxWidth().bounceClick(0.98f) {
                            ttlDialog = false
                            if (sec != ttl) Graph.scope.launch { Graph.messenger.setDisappearing(conv, sec) }
                        }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            RadioButton(selected = ttl == sec, onClick = null)
                            Spacer(Modifier.width(8.dp))
                            Text(label)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { ttlDialog = false }) { Text(t("Chiudi")) } },
        )
    }

    confirm?.let { what ->
        MonoDialog(
            onDismissRequest = { confirm = null },
            title = {
                Text(when (what) {
                    "leave" -> t("Lasciare il gruppo?")
                    "unfriend" -> t("Rimuovere {0} dagli amici?", title)
                    else -> t("Svuotare la chat?")
                })
            },
            text = { Text(if (what == "clear") t("I messaggi verranno cancellati solo da questo telefono.") else t("Non riceverai più i suoi messaggi.")) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    Graph.scope.launch {
                        when (what) {
                            "leave" -> Graph.messenger.leaveGroup(conv.removePrefix("g:"))
                            "unfriend" -> Graph.messenger.removeFriend(conv)
                            else -> Graph.db.messages().clear(conv)
                        }
                    }
                    if (what != "clear") nav.back()
                }) { Text(t("Conferma")) }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text(t("Annulla")) } },
        )
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().bounceClick(0.98f, onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null)
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PollDialog(onDismiss: () -> Unit, onSend: (String, List<String>, Boolean) -> Unit) {
    var q by remember { mutableStateOf("") }
    val opts = remember { mutableStateListOf("", "") }
    var multi by remember { mutableStateOf(false) }
    MonoDialog(
        onDismissRequest = onDismiss,
        title = { Text(t("Nuovo sondaggio")) },
        text = {
            Column(Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState())) {
                OutlinedTextField(q, { q = it.take(140) }, label = { Text(t("Domanda")) }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                opts.forEachIndexed { i, o ->
                    OutlinedTextField(o, { opts[i] = it.take(60) }, label = { Text(t("Opzione {0}", i + 1)) }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
                }
                if (opts.size < 6) TextButton(onClick = { opts.add("") }) { Text(t("+ Aggiungi opzione")) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(t("Risposte multiple"), modifier = Modifier.weight(1f))
                    Switch(checked = multi, onCheckedChange = { multi = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSend(q, opts.toList(), multi) },
                enabled = q.isNotBlank() && opts.count { it.isNotBlank() } >= 2,
            ) { Text(t("Invia")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(t("Annulla")) } },
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MessageRow(
    m: Message,
    showName: Boolean,
    names: Map<String, Friend>,
    myPub: String,
    reactions: List<Reaction>,
    votes: List<Vote>,
    isNew: Boolean,
    modifier: Modifier,
    onLongPress: (Message) -> Unit,
    onPhoto: (String) -> Unit,
    onAddEvent: (AgendaEvent) -> Unit,
    onOpenMap: (Double, Double) -> Unit,
    onQuote: (String) -> Unit,
    onReact: (Message, String) -> Unit,
    onRoute: (String) -> Unit = {},
    tags: TagCtx? = null,
    thread: List<Long>? = null,
    onThread: () -> Unit = {},
) {
    val appear = remember { Animatable(if (isNew) 0f else 1f) }
    LaunchedEffect(Unit) { if (appear.value < 1f) appear.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 500f)) }
    val anim = Modifier.graphicsLayer {
        val v = appear.value
        alpha = v.coerceIn(0f, 1f)
        scaleX = 0.85f + 0.15f * v
        scaleY = 0.85f + 0.15f * v
        translationY = (1f - v) * 30f
        transformOrigin = TransformOrigin(if (m.outgoing) 1f else 0f, 1f)
    }

    if (m.kind == "system" || m.kind == "call") {
        Box(modifier.fillMaxWidth().padding(vertical = 6.dp).then(anim), contentAlignment = Alignment.Center) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer) {
                Text(
                    (if (m.kind == "call") "📞  " else "") + m.text + if (m.kind == "call") "  ·  " + Fmt.time(m.ts) else "",
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                )
            }
        }
        return
    }

    val out = m.outgoing
    val bubbleColor = if (out) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh
    val textColor = if (out) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val shape = if (out) RoundedCornerShape(22.dp, 22.dp, 6.dp, 22.dp) else RoundedCornerShape(22.dp, 22.dp, 22.dp, 6.dp)
    val ex = remember(m.extra) { runCatching { JSONObject(m.extra ?: "{}") }.getOrDefault(JSONObject()) }
    val press = Modifier.combinedClickable(onClick = {}, onLongClick = { onLongPress(m) })
    val sender = names[m.sender]
    // a message that tags me (or everyone) stands out
    val tagsMe = tags != null && !out && (ex.optBoolean("all") || ex.optJSONArray("mn")?.let { a -> (0 until a.length()).any { a.optString(it) == myPub } } == true)
    val accentIn = if (out) textColor else MaterialTheme.colorScheme.primary
    var revealed by remember(m.id) { mutableStateOf(false) }
    // formatting, spoilers and, in groups and shards, the tags
    fun tagged(text: String): androidx.compose.ui.text.AnnotatedString = com.monolith.app.ui.components.Rich.annotate(
        text, textColor, accentIn, revealed, onSpoiler = { revealed = true },
        names = tags?.names.orEmpty(), mine = tags?.mine.orEmpty(), rooms = tags?.rooms.orEmpty(), tags = tags != null, onRoom = { c -> tags?.onRoom?.invoke(c) },
    )

    Column(modifier.fillMaxWidth().padding(vertical = 2.dp).then(anim), horizontalAlignment = if (out) Alignment.End else Alignment.Start) {
        if (showName) {
            val title = tags?.titleOf?.invoke(m.sender) ?: if (m.convId.startsWith("g:shard.")) Graph.shards.titleFor(m.convId, m.sender) else null
            Text((sender?.emoji ?: "") + " " + (sender?.displayName ?: t("Membro")) + (title?.let { "  ·  $it" } ?: ""), style = MaterialTheme.typography.labelMedium,
                color = tags?.colorOf?.invoke(m.sender) ?: MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 2.dp))
        }
        if (ex.optBoolean("fw")) {
            Text("↪  " + t("Inoltrato"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 2.dp))
        }
        if (tagsMe) {
            Text("@ " + t("Ti hanno taggato"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 12.dp, top = 2.dp, bottom = 2.dp))
        }
        val reply = replyOf(m)
        when (if (m.kind == "photo" && ex.optBoolean("once")) "once" else m.kind) {
            "once" -> OnceBubble(m, myPub, shape, onOpen = { onRoute("once/" + m.id) }, onLongPress = onLongPress)
            "game" -> GameBubble(m, myPub, names, shape, onLongPress)
            "dice" -> DiceBubble(m, isNew, shape, onLongPress)
            "board" -> BoardBubble(m, shape, onOpen = { onRoute("board/" + Uri.encode(m.convId)) }, onLongPress = onLongPress)
            "sticker" -> StickerBubble(m, shape, onLongPress)
            "file" -> FileBubble(m, ex, textColor, bubbleColor, shape, onLongPress)
            "video" -> VideoBubble(m, ex, shape, onOpen = { p -> onRoute("video?path=" + Uri.encode(p)) }, onLongPress = onLongPress)
            "deleted" -> Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainer, modifier = press) {
                Text("🚫 " + t("Messaggio eliminato"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp))
            }
            "nudge" -> {
                val shake = remember { Animatable(if (isNew) 1f else 0f) }
                LaunchedEffect(Unit) { if (shake.value > 0f) shake.animateTo(0f, spring(dampingRatio = 0.2f, stiffness = 300f)) }
                Surface(shape = shape, color = bubbleColor, modifier = Modifier.graphicsLayer { rotationZ = shake.value * 12f }.then(press)) {
                    Text(if (out) "📳  " + t("Hai mandato un trillo") else "📳  " + t("Trillo!"), color = textColor, style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                }
            }
            "photo" -> {
                val (w, h) = Media.approxSize(ex.optInt("w"), ex.optInt("h"), 250)
                val path = m.mediaPath
                val ready = path != null && (out || m.progress >= 1f)
                Column(horizontalAlignment = if (out) Alignment.End else Alignment.Start) {
                    if (reply != null) QuoteBox(reply, names, myPub, false, Modifier.widthIn(max = 250.dp)) { onQuote(reply.id) }
                    Box(
                        Modifier.size(w.dp, h.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                            .combinedClickable(onClick = { if (ready && path != null) onPhoto(path) }, onLongClick = { onLongPress(m) }),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (ready && path != null) {
                            AsyncImage(model = File(path), contentDescription = t("Foto"), contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().sharedBoundsKey("photo-" + m.id))
                        }
                        if (m.progress < 1f) {
                            Box(Modifier.size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(progress = { m.progress.coerceIn(0.02f, 1f) }, color = Color.White, strokeWidth = 3.dp, modifier = Modifier.size(36.dp))
                            }
                        }
                        Row(
                            Modifier.align(Alignment.BottomEnd).padding(8.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.4f)).padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(Fmt.time(m.ts), color = Color.White, style = MaterialTheme.typography.labelSmall)
                            if (out) { Spacer(Modifier.width(3.dp)); StatusTicks(m.status, Color.White) }
                        }
                    }
                    if (m.text.isNotBlank()) Text(tagged(m.text), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            }
            "voice" -> Surface(shape = shape, color = bubbleColor, modifier = Modifier.widthIn(min = 220.dp, max = 280.dp).then(press)) {
                Column(Modifier.padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)) {
                    if (reply != null) QuoteBox(reply, names, myPub, out, Modifier.fillMaxWidth()) { onQuote(reply.id) }
                    VoiceBubble(m, ex.optLong("dur"), textColor)
                    MetaLine(m, textColor)
                }
            }
            "poll" -> Surface(shape = shape, color = bubbleColor, modifier = Modifier.widthIn(min = 240.dp, max = 300.dp).then(press)) {
                PollBubble(m, ex, votes, myPub, textColor)
            }
            "event" -> Surface(shape = shape, color = bubbleColor, modifier = Modifier.widthIn(max = 280.dp).then(press)) {
                Column(Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(ex.optString("emoji", "📅"), fontSize = 28.sp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(ex.optString("title"), color = textColor, style = MaterialTheme.typography.titleMedium)
                            val start = ex.optLong("start")
                            Text(Fmt.dayShort(start) + if (ex.optBoolean("allDay")) "" else " · " + Fmt.time(start), color = textColor.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    if (!out) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(onClick = {
                            onAddEvent(AgendaEvent(
                                id = newId(), title = ex.optString("title"), description = ex.optString("desc"),
                                start = ex.optLong("start"), end = ex.optLong("end").takeIf { it > 0 },
                                allDay = ex.optBoolean("allDay"), emoji = ex.optString("emoji", "📌"),
                                repeat = ex.optInt("rep", 0), createdAt = now(), updatedAt = now(),
                            ))
                        }, shape = CircleShape) { Text(t("Aggiungi all'agenda")) }
                    }
                    MetaLine(m, textColor)
                }
            }
            "scratch" -> {
                Surface(
                    shape = shape, color = bubbleColor,
                    modifier = Modifier.widthIn(min = 180.dp, max = 280.dp).combinedClickable(onClick = {}, onLongClick = { onLongPress(m) }),
                ) {
                    Column {
                        ScratchCard(m, textColor, bubbleColor)
                        Box(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 8.dp)) { MetaLine(m, textColor) }
                    }
                }
            }
            "place" -> {
                val pid = ex.optString("id")
                Surface(
                    shape = shape, color = bubbleColor,
                    modifier = Modifier.widthIn(max = 280.dp).combinedClickable(
                        onClick = {
                            if (Graph.places.get(pid) != null) {
                                NavBus.focusPlace.value = pid
                                NavBus.requests.value = NavRequest(tab = 2)
                            }
                        },
                        onLongClick = { onLongPress(m) },
                    ),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(44.dp).clip(CircleShape).background(textColor.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
                                Text(ex.optString("e", "📍"), fontSize = 22.sp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(ex.optString("n").ifBlank { m.text }, color = textColor, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    if (out) t("Hai raggiunto questo luogo") else t("Ha raggiunto questo luogo"),
                                    color = textColor.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
                        MetaLine(m, textColor)
                    }
                }
            }
            "sos" -> {
                val lat = ex.optDouble("lat")
                val lon = ex.optDouble("lon")
                val hasPos = !lat.isNaN() && !lon.isNaN()
                Surface(
                    shape = shape, color = MaterialTheme.colorScheme.inverseSurface,
                    modifier = Modifier.widthIn(max = 280.dp).combinedClickable(
                        onClick = { if (hasPos) onOpenMap(lat, lon) },
                        onLongClick = { onLongPress(m) },
                    ),
                ) {
                    val ink = MaterialTheme.colorScheme.inverseOnSurface
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("🆘", fontSize = 26.sp)
                            Spacer(Modifier.width(10.dp))
                            Text("SOS", color = ink, style = MaterialTheme.typography.headlineSmall)
                        }
                        Text(
                            if (out) t("Hai chiesto aiuto a tutti i tuoi amici") else t("Ha bisogno di aiuto"),
                            color = ink, style = MaterialTheme.typography.bodyLarge,
                        )
                        if (hasPos) {
                            Spacer(Modifier.height(6.dp))
                            Text(t("Tocca per vedere dove si trova"), color = ink.copy(alpha = 0.75f), style = MaterialTheme.typography.labelMedium)
                        }
                        com.monolith.app.data.Medical.fromJson(ex.optJSONObject("med"))?.let { med -> MedicalBox(med, ink) }
                        MetaLine(m, ink)
                    }
                }
            }
            "loc" -> {
                val lat = ex.optDouble("lat")
                val lon = ex.optDouble("lon")
                Surface(shape = shape, color = bubbleColor, modifier = Modifier.widthIn(max = 260.dp).combinedClickable(onClick = { onOpenMap(lat, lon) }, onLongClick = { onLongPress(m) })) {
                    Column(Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocationOn, null, tint = textColor)
                            Spacer(Modifier.width(8.dp))
                            Text(t("Posizione condivisa"), color = textColor, style = MaterialTheme.typography.titleMedium)
                        }
                        Text(String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon), color = textColor.copy(alpha = 0.75f), style = MaterialTheme.typography.bodySmall)
                        Text(t("Tocca per aprire nelle mappe"), color = textColor.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                        MetaLine(m, textColor)
                    }
                }
            }
            else -> Surface(
                shape = shape, color = bubbleColor, modifier = Modifier.widthIn(max = 300.dp).then(press),
                border = if (tagsMe) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
            ) {
                Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 6.dp)) {
                    if (reply != null) QuoteBox(reply, names, myPub, out, Modifier) { onQuote(reply.id) }
                    val story = ex.optJSONObject("story")
                    if (story != null) StoryRefCard(story, out, textColor)
                    val react = story != null && ex.optBoolean("react")
                    Text(
                        tagged(m.text), color = textColor,
                        style = if (react) MaterialTheme.typography.displaySmall else MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 2.dp),
                    )
                    com.monolith.app.net.Invites.findIn(m.text)?.takeIf { com.monolith.app.ui.components.featureOn("invites") }?.let { secret -> InviteChip(secret, textColor) }
                    TranslationUnder(m.id, textColor)
                    if (!react) DateChip(m.text, textColor, onAddEvent)
                    MetaLine(m, textColor)
                }
            }
        }
        if (!thread.isNullOrEmpty()) ThreadChip(thread.size, thread.max(), onThread)
        if (reactions.isNotEmpty()) {
            Row(Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                reactions.groupBy { it.emoji }.forEach { (e, list) ->
                    val mine = list.any { it.sender == myPub }
                    com.monolith.app.ui.components.PopIn {
                        Surface(
                            shape = CircleShape,
                            color = if (mine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                            contentColor = if (mine) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.bounceClick(0.85f) { onReact(m, if (mine) "" else e) },
                        ) {
                            Text(e + if (list.size > 1) " ${list.size}" else "", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuoteBox(r: ReplyRef, names: Map<String, Friend>, myPub: String, onDark: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val c = if (onDark) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier.padding(bottom = 6.dp).clip(RoundedCornerShape(12.dp)).background(c.copy(alpha = 0.1f)).bounceClick(0.98f, onClick = onClick).padding(end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(3.dp).height(40.dp).background(c.copy(alpha = 0.7f)))
        Spacer(Modifier.width(8.dp))
        Column(Modifier.padding(vertical = 4.dp)) {
            Text(if (r.sender == myPub) t("Tu") else names[r.sender]?.displayName ?: "", style = MaterialTheme.typography.labelMedium, color = c)
            Text(r.preview, style = MaterialTheme.typography.bodySmall, color = c.copy(alpha = 0.75f), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun VoiceBubble(m: Message, durationMs: Long, color: Color) {
    val playing by VoicePlayer.playing.collectAsState()
    val progress by VoicePlayer.progress.collectAsState()
    val isMe = playing == m.id
    val path = m.mediaPath
    val ready = path != null && (m.outgoing || m.progress >= 1f)
    val bars = remember(m.id) { val r = java.util.Random(m.id.hashCode().toLong()); List(28) { 0.25f + r.nextFloat() * 0.75f } }
    val inf = rememberInfiniteTransition(label = "voice")
    val pulse by inf.animateFloat(0.85f, 1f, infiniteRepeatable(tween(500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)).bounceClick(0.85f, enabled = ready) { if (path != null) VoicePlayer.toggle(m.id, path) },
            contentAlignment = Alignment.Center,
        ) {
            if (!ready) CircularProgressIndicator(progress = { m.progress.coerceIn(0.02f, 1f) }, color = color, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            else Icon(if (isMe) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null, tint = color)
        }
        Spacer(Modifier.width(8.dp))
        Row(Modifier.weight(1f).height(32.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            bars.forEachIndexed { i, b ->
                val played = isMe && i.toFloat() / bars.size <= progress
                Box(
                    Modifier.weight(1f).fillMaxHeight(b * if (isMe) pulse else 1f).clip(CircleShape)
                        .background(color.copy(alpha = if (played) 1f else 0.4f))
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Text(Fmt.duration(if (isMe) (durationMs * progress).toLong() else durationMs), style = MaterialTheme.typography.labelSmall, color = color)
        if (isMe) {
            val speed by VoicePlayer.speed.collectAsState()
            Spacer(Modifier.width(6.dp))
            Box(
                Modifier.clip(CircleShape).background(color.copy(alpha = 0.18f)).bounceClick(0.85f) { VoicePlayer.cycleSpeed() }.padding(horizontal = 8.dp, vertical = 3.dp),
            ) { Text(if (speed == 1f) "1×" else if (speed == 1.5f) "1,5×" else "2×", style = MaterialTheme.typography.labelSmall, color = color) }
        }
    }
}

@Composable
private fun PollBubble(m: Message, ex: JSONObject, votes: List<Vote>, myPub: String, color: Color) {
    val q = ex.optString("q")
    val opts = remember(ex) { (0 until (ex.optJSONArray("o")?.length() ?: 0)).map { ex.optJSONArray("o")!!.optString(it) } }
    val multi = ex.optBoolean("m")
    val myVote = votes.firstOrNull { it.voter == myPub }?.list().orEmpty()
    val counts = opts.indices.map { i -> votes.count { i in it.list() } }
    val voters = votes.count { it.list().isNotEmpty() }.coerceAtLeast(1)
    Column(Modifier.padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.BarChart, null, tint = color, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(t("Sondaggio") + if (multi) " · " + t("più risposte") else "", style = MaterialTheme.typography.labelMedium, color = color.copy(alpha = 0.7f))
        }
        Spacer(Modifier.height(4.dp))
        Text(q, style = MaterialTheme.typography.titleMedium, color = color)
        Spacer(Modifier.height(8.dp))
        opts.forEachIndexed { i, o ->
            val sel = i in myVote
            val frac by animateFloatAsState(counts[i].toFloat() / voters, Motion.smooth(), label = "v$i")
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).bounceClick(0.98f) {
                    val next = if (multi) { if (sel) myVote - i else myVote + i } else { if (sel) emptyList() else listOf(i) }
                    Graph.scope.launch { Graph.messenger.vote(m, next) }
                }.padding(vertical = 6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = sel, onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = color, uncheckedColor = color.copy(alpha = 0.6f), checkmarkColor = if (color == MaterialTheme.colorScheme.onPrimary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimary))
                    Spacer(Modifier.width(8.dp))
                    Text(o, color = color, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text(counts[i].toString(), color = color.copy(alpha = 0.7f), style = MaterialTheme.typography.labelMedium)
                }
                LinearProgressIndicator(
                    progress = { frac }, modifier = Modifier.fillMaxWidth().padding(start = 32.dp, top = 2.dp).height(4.dp).clip(CircleShape),
                    color = color, trackColor = color.copy(alpha = 0.15f), drawStopIndicator = {},
                )
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 6.dp), color = color.copy(alpha = 0.15f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t("{0} voti", votes.count { it.list().isNotEmpty() }), color = color.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            MetaLine(m, color)
        }
    }
}

@Composable
internal fun MetaLine(m: Message, color: Color) {
    Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
        if (m.expiresAt > 0) {
            Icon(Icons.Rounded.Timer, null, Modifier.size(11.dp), tint = color.copy(alpha = 0.6f))
            Spacer(Modifier.width(3.dp))
        }
        if (m.edited) {
            Text(t("modificato") + " · ", color = color.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
        }
        Text(Fmt.time(m.ts), color = color.copy(alpha = 0.6f), style = MaterialTheme.typography.labelSmall)
        if (m.outgoing) {
            Spacer(Modifier.width(3.dp))
            StatusTicks(m.status, color)
        }
    }
}

// ====================================================================== new group

@Composable
fun NewGroupScreen(nav: NavHostController) {
    val friends by remember { Graph.db.friends().friends() }.collectAsState(initial = emptyList())
    var name by rememberSaveable { mutableStateOf("") }
    var desc by rememberSaveable { mutableStateOf("") }
    var emoji by rememberSaveable { mutableStateOf("💬") }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var picker by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }

    Surface(Modifier.fillMaxSize().sharedBoundsKey("group-new"), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { nav.back() }) { Icon(Icons.Rounded.Close, t("Chiudi")) }
                Text(t("Nuovo gruppo"), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Button(
                    onClick = {
                        creating = true
                        Graph.scope.launch {
                            val gid = Graph.messenger.createGroup(name, emoji, selected.toList(), desc = desc)
                            if (gid != null) {
                                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                    nav.back()
                                    nav.navigate(Routes.chat("g:$gid"))
                                }
                            }
                        }
                    },
                    enabled = name.isNotBlank() && selected.isNotEmpty() && !creating,
                    shape = CircleShape, modifier = Modifier.padding(end = 8.dp),
                ) { Text(t("Crea")) }
            }
            Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest).bounceClick(0.88f) { picker = true }, contentAlignment = Alignment.Center) {
                    Text(emoji, fontSize = 30.sp)
                }
                Spacer(Modifier.width(14.dp))
                OutlinedTextField(value = name, onValueChange = { name = it.take(40) }, label = { Text(t("Nome del gruppo")) },
                    singleLine = true, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium)
            }
            OutlinedTextField(
                value = desc, onValueChange = { desc = it.take(500) }, label = { Text(t("Descrizione (facoltativa)")) },
                maxLines = 3, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp), shape = MaterialTheme.shapes.medium,
            )
            SectionLabel(t("Membri") + " · ${selected.size}")
            if (friends.isEmpty()) EmptyState(t("Nessun amico"), t("Aggiungi amici per creare un gruppo."))
            LazyColumn(Modifier.weight(1f)) {
                items(friends, key = { it.pubkey }) { f ->
                    val sel = f.pubkey in selected
                    Row(
                        Modifier.fillMaxWidth().animateItem().bounceClick(0.98f) { selected = if (sel) selected - f.pubkey else selected + f.pubkey }.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(f.emoji, 46.dp, ring = sel)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(f.displayName, style = MaterialTheme.typography.titleMedium)
                            Text("@" + f.username, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Checkbox(checked = sel, onCheckedChange = { selected = if (sel) selected - f.pubkey else selected + f.pubkey },
                            colors = CheckboxDefaults.colors(checkedColor = MaterialTheme.colorScheme.primary))
                    }
                }
            }
            if (selected.size + 1 > CallManager.MAX_PEOPLE) {
                Text(t("Le chiamate di gruppo sono disponibili fino a 4 persone."), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp))
            }
        }
    }
    if (picker) EmojiPickerSheet(onDismiss = { picker = false }) { emoji = it; picker = false }
}

// ====================================================================== photo viewer

@Composable
fun PhotoViewer(nav: NavHostController, path: String, key: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    offset = if (scale <= 1f) Offset.Zero else offset + pan
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onDoubleTap = { if (scale > 1f) { scale = 1f; offset = Offset.Zero } else scale = 2.5f })
            },
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = File(path), contentDescription = t("Foto"), contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().sharedBoundsKey(key).graphicsLayer { scaleX = scale; scaleY = scale; translationX = offset.x; translationY = offset.y },
        )
        IconButton(onClick = { nav.back() }, modifier = Modifier.align(Alignment.TopStart).statusBarsPadding().padding(8.dp)) {
            Icon(Icons.Rounded.Close, t("Chiudi"), tint = Color.White)
        }
    }
}
