package com.monolith.app.net

import android.content.Context
import com.monolith.app.Graph
import com.monolith.app.core.I18n
import com.monolith.app.core.now
import com.monolith.app.core.t
import com.monolith.app.ui.components.GroupStone
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date

/** Everything "the month of the group" shows: one group, one month, counted on this phone only. */
data class MonthRecap(
    val gid: String,
    val name: String,
    val emoji: String,
    val from: Long,
    val to: Long,
    /** the month is still going on */
    val ongoing: Boolean,
    val messages: Int,
    val photos: Int,
    val videos: Int,
    val voices: Int,
    val calls: Int,
    val callMs: Long,
    /** who wrote the most (me too) */
    val people: List<WeekPerson>,
    /** how many people wrote at least once */
    val writers: Int,
    val emojis: List<Pair<String, Int>>,
    /** the liveliest day: its start and its messages */
    val bestDay: Pair<Long, Int>?,
    /** hour with the most messages, -1 if none */
    val hour: Int,
    /** the month's photos, newest first (at most six) */
    val photoPaths: List<String>,
    /** events, places and positions shared */
    val plans: Int,
    /** the group's monolith now */
    val stoneLevel: Int,
) {
    val quiet get() = messages < 5
    val callMinutes get() = ((callMs + 59_999) / 60_000).toInt()
    val monthName: String get() = SimpleDateFormat("LLLL yyyy", I18n.locale).format(Date(from)).replaceFirstChar { it.titlecase(I18n.locale) }

    /** a short text for the group chat */
    fun shareText(): String = buildString {
        append("✦ ").append(t("Il mese del gruppo")).append(": ").append(monthName).append('\n')
        append(t("{0} messaggi", messages))
        if (photos > 0) append(" · ").append(t("{0} foto", photos))
        if (calls > 0) append(" · ").append(t("{0} chiamate", calls))
        append('\n')
        people.firstOrNull()?.let { append(t("Ha scritto di più: {0}", it.name)).append('\n') }
        emojis.firstOrNull()?.let { append(t("Emoji del mese: {0}", it.first)).append('\n') }
        append(t("Il vostro monolite: {0}", t(GroupStone.LEVELS[stoneLevel].second)))
    }
}

/** The month of each group: computed from the chat on this phone, announced on the first day of the month. */
object GroupMonth {
    private const val DAY = 86_400_000L
    /** notifications for at most this many groups each month */
    private const val MAX_NOTICES = 3
    const val HOUR = 10

    private fun sp(ctx: Context) = ctx.getSharedPreferences("group_month", Context.MODE_PRIVATE)

    /** the start of the month [back] months ago (0 = this month) and the start of the next one */
    fun bounds(back: Int): Pair<Long, Long> {
        val c = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, -back)
        }
        val from = c.timeInMillis
        c.add(Calendar.MONTH, 1)
        return from to c.timeInMillis
    }

    fun monthName(back: Int): String =
        SimpleDateFormat("LLLL", I18n.locale).format(Date(bounds(back).first)).replaceFirstChar { it.titlecase(I18n.locale) }

    suspend fun compute(gid: String, back: Int): MonthRecap? {
        val db = Graph.db
        val g = db.groups().get(gid) ?: return null
        val conv = "g:$gid"
        val (from, end) = bounds(back)
        val to = minOf(end, now())
        // the monolith looks at 60 days, the month at its own: read once from the earliest
        val all = db.messages().since(minOf(from, now() - 60 * DAY)).filter { it.convId == conv }
        val month = all.filter { it.ts in from until to && it.kind != "system" && it.kind != "deleted" }
        val chat = month.filter { it.kind != "call" }
        val me = Graph.identity.keys?.pub ?: ""
        val myName = Graph.identity.profile.value?.displayName ?: t("Tu")
        val myEmoji = Graph.identity.profile.value?.emoji ?: "🙂"
        val friends = db.friends().allNow().associateBy { it.pubkey }

        val bySender = chat.groupingBy { it.sender }.eachCount()
        val people = bySender.entries.sortedByDescending { it.value }.take(3).map { (pk, n) ->
            if (pk == me) WeekPerson(pk, myName, myEmoji, n)
            else WeekPerson(pk, friends[pk]?.displayName ?: t("Qualcuno"), friends[pk]?.emoji ?: "🙂", n)
        }

        val emo = HashMap<String, Int>()
        chat.filter { it.kind == "text" }.forEach { m -> Weekly.emojisIn(m.text).forEach { emo[it] = (emo[it] ?: 0) + 1 } }
        val emojis = emo.entries.sortedByDescending { it.value }.take(3).map { it.key to it.value }

        val dur = Regex("(\\d+):(\\d{2})\\s*$")
        var calls = 0
        var callMs = 0L
        month.filter { it.kind == "call" }.forEach { m ->
            val d = dur.find(m.text) ?: return@forEach
            calls++
            callMs += (d.groupValues[1].toLong() * 60 + d.groupValues[2].toLong()) * 1000
        }

        val cal = Calendar.getInstance()
        val byDay = chat.groupBy { m -> cal.timeInMillis = m.ts; cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0); cal.timeInMillis }
        val bestDay = byDay.maxByOrNull { it.value.size }?.let { it.key to it.value.size }
        val hours = IntArray(24)
        chat.forEach { cal.timeInMillis = it.ts; hours[cal.get(Calendar.HOUR_OF_DAY)]++ }
        val hour = if (hours.all { it == 0 }) -1 else hours.indices.maxBy { hours[it] }

        val photos = chat.filter { it.kind == "photo" && it.extra?.contains("\"once\":true") != true }
        val photoPaths = photos.sortedByDescending { it.ts }.mapNotNull { it.mediaPath?.takeIf { p -> File(p).exists() } }.take(6)

        val stone = GroupStone.level(GroupStone.score(GroupStone.stats(all)))
        return MonthRecap(
            gid, g.name, g.emoji, from, to, back == 0,
            chat.size, photos.size, chat.count { it.kind == "video" }, chat.count { it.kind == "voice" },
            calls, callMs, people, bySender.size, emojis, bestDay, hour, photoPaths,
            chat.count { it.kind == "event" || it.kind == "place" || it.kind == "loc" }, stone,
        )
    }

    /** groups to tell about: real groups (not the rooms of shards, albums or stories) */
    private suspend fun groupIds(): List<String> = Graph.db.groups().allNow().map { it.id }.filter { !Shard.isHiddenGroup(it) }

    private fun monthKey(): String = SimpleDateFormat("yyyy-MM", java.util.Locale.ROOT).format(Date())

    /** on the first day of the month: the month just ended, for the liveliest groups */
    suspend fun announce(ctx: Context) {
        if (Graph.identity.keys == null || Graph.dev.isOff("groupmonth")) return
        if (sp(ctx).getString("month", "") == monthKey()) return
        sp(ctx).edit().putString("month", monthKey()).apply()
        val (from, to) = bounds(1)
        val counts = Graph.db.messages().since(from).filter { it.ts < to && it.convId.startsWith("g:") && it.kind != "system" }
            .groupingBy { it.convId.removePrefix("g:") }.eachCount()
        val ids = groupIds().toSet()
        counts.filter { it.key in ids && it.value >= 20 }.entries.sortedByDescending { it.value }.take(MAX_NOTICES).forEach { (gid, n) ->
            val g = Graph.db.groups().get(gid) ?: return@forEach
            Graph.notifier.groupMonth(gid, t("Il mese di {0}", g.name), monthName(1) + " · " + t("{0} messaggi", n))
        }
    }
}
