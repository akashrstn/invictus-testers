package uk.family.physio

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var voice: Voice

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        voice = Voice(applicationContext)
        Reminders.ensureChannel(this)
        Reminders.scheduleAll(this)

        val exercises = ExerciseRepo.load(this)
        val store = DoneStore(this)

        // Screenshot/demo hooks used only by the CI emulator run.
        val demoScreen = intent.getStringExtra("demo_screen")
        val demoDone = intent.getIntExtra("demo_done", -1)
        if (demoDone >= 0) {
            val today = LocalDate.now()
            exercises.forEachIndexed { i, e -> store.setDone(today, e.id, i < demoDone) }
        }

        setContent {
            PhysioTheme {
                App(exercises, store, voice, demoScreen,
                    onShare = { done, total -> shareStatus(done, total) },
                    onInstallVoice = { installVoice() })
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) voice.shutdown()
        super.onDestroy()
    }

    private fun shareStatus(done: Int, total: Int) {
        val date = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM", Locale.UK))
        val text = if (done >= total)
            "✅ ഇന്നത്തെ എല്ലാ വ്യായാമങ്ങളും ചെയ്തു ($done/$total)\n✅ All physio exercises done today, $date."
        else "ഇന്ന് $total-ൽ $done വ്യായാമങ്ങൾ ചെയ്തു.\nDid $done of $total physio exercises today, $date."
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        // Straight to WhatsApp when it is installed; otherwise the normal share sheet.
        val wa = Intent(send).setPackage("com.whatsapp")
        try { startActivity(wa) } catch (_: ActivityNotFoundException) {
            startActivity(Intent.createChooser(send, "വീട്ടുകാരെ അറിയിക്കാം"))
        }
    }

    private fun installVoice() {
        val i = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(i) } catch (_: ActivityNotFoundException) {
            runCatching { startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
        }
    }
}

/** Screens, one thing at a time. */
sealed interface Screen {
    data object Home : Screen
    data class Detail(val index: Int) : Screen
    data class Guided(val index: Int) : Screen
    data object AllDone : Screen
}

private fun encode(s: Screen): String = when (s) {
    Screen.Home -> "home"
    is Screen.Detail -> "detail:${s.index}"
    is Screen.Guided -> "detail:${s.index}" // never restore into a running timer
    Screen.AllDone -> "alldone"
}

private fun decode(v: String): Screen = when {
    v.startsWith("detail:") -> Screen.Detail(v.removePrefix("detail:").toIntOrNull() ?: 0)
    v.startsWith("guided:") -> Screen.Guided(v.removePrefix("guided:").toIntOrNull() ?: 0)
    v == "alldone" -> Screen.AllDone
    else -> Screen.Home
}

@Composable
fun App(
    exercises: List<Exercise>,
    store: DoneStore,
    voice: Voice,
    demoScreen: String?,
    onShare: (Int, Int) -> Unit,
    onInstallVoice: () -> Unit,
) {
    var saved by rememberSaveable { mutableStateOf(demoScreen ?: "home") }
    val screen = decode(saved)
    fun go(s: Screen) { saved = if (s is Screen.Guided) "guided:${s.index}" else encode(s) }

    // Re-read the date whenever the app comes back to the front, so an app left open
    // overnight starts the new day with no ticks.
    var today by remember { mutableStateOf(LocalDate.now()) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_RESUME) today = LocalDate.now()
        }
        lifecycle.lifecycle.addObserver(obs)
        onDispose { lifecycle.lifecycle.removeObserver(obs) }
    }
    var done by remember(today) { mutableStateOf(store.doneOn(today)) }
    fun setDone(id: String, value: Boolean) { store.setDone(today, id, value); done = store.doneOn(today) }
    fun nextIndex(after: Int = -1): Int? =
        (exercises.indices.filter { it > after } + exercises.indices.filter { it <= after })
            .firstOrNull { exercises[it].id !in done }

    val voiceState by voice.state.collectAsState()

    // Ask once for notification permission (Android 13+), so reminders can show.
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        store.setFirstRunDone()
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !store.firstRunDone() && demoScreen == null) {
            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = screen != Screen.Home) {
        when (screen) {
            is Screen.Guided -> { voice.stop(); go(Screen.Detail(screen.index)) }
            else -> go(Screen.Home)
        }
    }

    val doneCount = exercises.count { it.id in done }
    // This week, Monday to Sunday: a day is inked in when every exercise was done.
    val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
    val week = (0..6).map { d ->
        val day = monday.plusDays(d.toLong())
        DayMark(day, when {
            day.isAfter(today) -> null
            day == today -> doneCount == exercises.size
            else -> exercises.all { it.id in store.doneOn(day) }
        })
    }
    when (screen) {
        Screen.Home -> HomeScreen(
            exercises, done, today, voiceState, week,
            onOpen = { go(Screen.Detail(it)) },
            onStart = { nextIndex()?.let { go(Screen.Detail(it)) } ?: go(Screen.AllDone) },
            onShare = { onShare(doneCount, exercises.size) },
            onInstallVoice = onInstallVoice,
        )
        is Screen.Detail -> {
            val i = screen.index.coerceIn(exercises.indices)
            DetailScreen(
                exercises[i], i, exercises.size, exercises[i].id in done,
                onGuided = { go(Screen.Guided(i)) },
                onDone = {
                    setDone(exercises[i].id, true)
                    nextIndex(i)?.let { go(Screen.Detail(it)) } ?: go(Screen.AllDone)
                },
                onUndo = { setDone(exercises[i].id, false) },
                onHome = { go(Screen.Home) },
            )
        }
        is Screen.Guided -> {
            val i = screen.index.coerceIn(exercises.indices)
            GuidedScreen(
                exercises[i], voice, praiseIndex = doneCount,
                onFinished = {
                    setDone(exercises[i].id, true)
                    nextIndex(i)?.let { go(Screen.Detail(it)) } ?: go(Screen.AllDone)
                },
                onStop = { voice.stop(); go(Screen.Detail(i)) },
            )
        }
        Screen.AllDone -> AllDoneScreen(
            doneCount, exercises.size, voice, week, today,
            onShare = { onShare(doneCount, exercises.size) },
            onHome = { go(Screen.Home) },
        )
    }
}
