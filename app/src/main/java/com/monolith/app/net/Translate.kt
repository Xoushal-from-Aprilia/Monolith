package com.monolith.app.net

import android.content.Context
import android.util.Log
import androidx.compose.runtime.mutableStateMapOf
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.monolith.app.Graph
import com.monolith.app.core.I18n
import com.monolith.app.ui.components.Rich
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Translating a message, on the phone. The language of the message is recognised on the phone and the
 * translation is done on the phone too: the text never leaves it. The first time a language is needed its
 * dictionary is downloaded once (about 30 MB), then it works offline. The translation goes into the
 * language of the app.
 */
object Translate {
    private const val tag = "Translate"

    /** what came of a request */
    sealed interface Outcome {
        data class Done(val text: String, val from: String) : Outcome
        /** the message is already in my language */
        data object Same : Outcome
        /** the language could not be recognised, or cannot be translated */
        data object Unknown : Outcome
        data object Failed : Outcome
    }

    /** translations shown under the messages, by message id (read by the chat while drawing) */
    val shown = mutableStateMapOf<String, Outcome.Done>()
    /** messages being translated right now */
    val working = mutableStateMapOf<String, Boolean>()

    private val cache = java.util.concurrent.ConcurrentHashMap<String, Outcome>()
    private val lock = Mutex()
    private val _downloading = MutableStateFlow<String?>(null)
    /** the language being downloaded the first time, if any */
    val downloading: StateFlow<String?> = _downloading.asStateFlow()

    private fun sp(ctx: Context) = ctx.getSharedPreferences("translate", Context.MODE_PRIVATE)

    /** chats translated by themselves */
    private val _auto = MutableStateFlow<Set<String>>(emptySet())
    val auto: StateFlow<Set<String>> = _auto.asStateFlow()

    fun init(ctx: Context) {
        _auto.value = sp(ctx).getStringSet("auto", emptySet())?.toSet() ?: emptySet()
    }

    fun setAuto(conv: String, on: Boolean) {
        _auto.value = if (on) _auto.value + conv else _auto.value - conv
        sp(Graph.app).edit().putStringSet("auto", _auto.value).apply()
    }

    /** the language translations go into: the app's own */
    fun target(): String = TranslateLanguage.fromLanguageTag(I18n.lang) ?: TranslateLanguage.ITALIAN

    /** "inglese", "English"…: a language's name in the app's language */
    fun nameOf(code: String): String = Locale(code).getDisplayLanguage(I18n.locale).ifBlank { code }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { c ->
        addOnSuccessListener { c.resume(it) }
        addOnFailureListener { c.resumeWithException(it) }
        addOnCanceledListener { c.cancel() }
    }

    /** the text to translate: without formatting marks, spoilers kept hidden */
    private fun clean(text: String) = Rich.strip(text).trim()

    /** translates one message and shows the result under it; [quiet] = no answer when it is already in my language */
    suspend fun message(id: String, text: String): Outcome {
        val src = clean(text)
        if (src.length < 2) return Outcome.Unknown
        cache[id]?.let { return it.also { o -> if (o is Outcome.Done) withContext(Dispatchers.Main) { shown[id] = o } } }
        withContext(Dispatchers.Main) { working[id] = true }
        val out = try {
            lock.withLock { run(src) }
        } catch (e: Throwable) {
            Log.w(tag, "translate", e)
            Outcome.Failed
        } finally {
            withContext(Dispatchers.Main) { working.remove(id) }
        }
        if (out !is Outcome.Failed) cache[id] = out
        if (out is Outcome.Done) withContext(Dispatchers.Main) { shown[id] = out }
        return out
    }

    private suspend fun run(text: String): Outcome {
        val lang = LanguageIdentification.getClient().identifyLanguage(text).await()
        if (lang == "und") return Outcome.Unknown
        val from = TranslateLanguage.fromLanguageTag(lang) ?: return Outcome.Unknown
        val to = target()
        if (from == to) return Outcome.Same
        val tr = Translation.getClient(TranslatorOptions.Builder().setSourceLanguage(from).setTargetLanguage(to).build())
        try {
            _downloading.value = from
            tr.downloadModelIfNeeded(DownloadConditions.Builder().build()).await()
            _downloading.value = null
            return Outcome.Done(tr.translate(text).await(), from)
        } finally {
            _downloading.value = null
            tr.close()
        }
    }

    /** back to the original */
    fun hide(id: String) { shown.remove(id) }

    fun clear() { cache.clear(); shown.clear() }
}
