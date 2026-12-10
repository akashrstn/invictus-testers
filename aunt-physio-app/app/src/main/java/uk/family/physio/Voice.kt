package uk.family.physio

import android.content.Context
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.ToneGenerator
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume

/**
 * Speaks cues. Order of preference:
 *  1. a recorded clip in assets/audio/<key>.mp3 (the hook for a family member's own voice),
 *  2. the phone's Malayalam text-to-speech,
 *  3. a short beep, if no Malayalam voice is installed.
 */
class Voice(private val ctx: Context) {
    enum class State { STARTING, MALAYALAM_OK, NO_MALAYALAM }

    private val _state = MutableStateFlow(State.STARTING)
    val state: StateFlow<State> = _state

    private val pending = ConcurrentHashMap<String, CompletableDeferred<Unit>>()
    private var counter = 0
    private val clips: Set<String> =
        (ctx.assets.list("audio") ?: emptyArray()).filter { it.endsWith(".mp3") }
            .map { it.removeSuffix(".mp3") }.toSet()

    // Prefer Google's engine (it has Malayalam); otherwise the phone's default engine.
    private val tts: TextToSpeech = run {
        val hasGoogle = runCatching { ctx.packageManager.getPackageInfo(GOOGLE_TTS, 0) }.isSuccess
        if (hasGoogle) TextToSpeech(ctx, { status -> onInit(status) }, GOOGLE_TTS)
        else TextToSpeech(ctx) { status -> onInit(status) }
    }

    private fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) { _state.value = State.NO_MALAYALAM; return }
        val r = tts.setLanguage(Locale.forLanguageTag("ml-IN"))
        _state.value = if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED)
            State.NO_MALAYALAM else State.MALAYALAM_OK
        tts.setSpeechRate(0.85f)
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String) {}
            override fun onDone(id: String) { pending.remove(id)?.complete(Unit) }
            override fun onStop(id: String, interrupted: Boolean) { pending.remove(id)?.complete(Unit) }
            @Deprecated("Deprecated in Java")
            override fun onError(id: String) { pending.remove(id)?.complete(Unit) }
        })
    }

    /** Speak and wait until finished (or a sensible timeout). */
    suspend fun say(key: String, text: String) {
        if (key in clips) {
            // A bad recording must never crash a session: fall back to the voice below.
            if (runCatching { playClip(key) }.isSuccess) return
        }
        if (_state.value != State.MALAYALAM_OK) { beep(); return }
        val id = "u${counter++}"
        val done = CompletableDeferred<Unit>()
        pending[id] = done
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, id)
        withTimeoutOrNull(2000L + text.length * 120L) { done.await() }
        pending.remove(id)
    }

    fun stop() {
        tts.stop()
        pending.values.forEach { it.complete(Unit) }
        pending.clear()
    }

    fun shutdown() { stop(); tts.shutdown() }

    private suspend fun playClip(key: String) = suspendCancellableCoroutine { cont ->
        val afd = ctx.assets.openFd("audio/$key.mp3")
        val mp = MediaPlayer()
        mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
        afd.close()
        mp.setOnCompletionListener { it.release(); if (cont.isActive) cont.resume(Unit) }
        mp.setOnErrorListener { p, _, _ -> p.release(); if (cont.isActive) cont.resume(Unit); true }
        mp.prepare()
        mp.start()
        cont.invokeOnCancellation { runCatching { mp.stop(); mp.release() } }
    }

    private fun beep() {
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 200)
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({ tg.release() }, 400)
        }
    }

    companion object { const val GOOGLE_TTS = "com.google.android.tts" }
}
