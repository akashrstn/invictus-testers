package uk.family.physio

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Created once per process, so the voice survives a dark-mode switch or other recreation. */
private var sharedServices: AppServices? = null

private fun servicesFor(ctx: Context): AppServices = sharedServices ?: AppServices(
    plan = JsonPlanRepo(ctx),
    media = FileMediaRepo(ctx),
    feelings = PrefsFeelingLog(ctx),
    settings = PrefsSettingsRepo(ctx),
    done = DoneStore(ctx),
    report = TextReportBuilder(),
    voice = Voice(ctx),
).also { sharedServices = it }

class MainActivity : ComponentActivity() {
    private lateinit var services: AppServices

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        services = servicesFor(applicationContext)
        Reminders.scheduleAll(this)

        // Screenshot/demo hooks used only by the CI emulator run.
        val demoScreen = intent.getStringExtra("demo_screen")
        val demoDone = intent.getIntExtra("demo_done", -1)
        if (demoDone >= 0) {
            val today = LocalDate.now()
            services.plan.todaysExercises().forEachIndexed { i, e ->
                services.done.setDone(today, e.id, i < demoDone)
            }
        }

        setContent {
            PhysioTheme {
                App(services, demoScreen, onInstallVoice = { installVoice() })
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) {
            services.voice.shutdown()
            sharedServices = null
        }
        super.onDestroy()
    }

    private fun installVoice() {
        val i = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try { startActivity(i) } catch (_: ActivityNotFoundException) {
            runCatching { startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
        }
    }
}

// ---------- outside the app: phone, web, WhatsApp ----------

private fun safeStart(ctx: Context, i: Intent): Boolean =
    try { ctx.startActivity(i); true } catch (_: ActivityNotFoundException) { false }

private fun dial(ctx: Context, number: String) {
    val n = number.filter { it.isDigit() || it == '+' }
    safeStart(ctx, Intent(Intent.ACTION_DIAL, Uri.parse("tel:$n")))
}

private fun openLink(ctx: Context, url: String) {
    val u = url.trim().let { if (it.startsWith("http://") || it.startsWith("https://")) it else "https://$it" }
    safeStart(ctx, Intent(Intent.ACTION_VIEW, Uri.parse(u)))
}

private fun statusText(done: Int, total: Int): String {
    val date = LocalDate.now().format(DateTimeFormatter.ofPattern("d MMM", Locale.UK))
    return if (total > 0 && done >= total)
        "ഇന്നത്തെ എല്ലാ വ്യായാമങ്ങളും ചെയ്തു ($done/$total)\nAll physio exercises done today, $date."
    else "ഇന്ന് $total-ൽ $done വ്യായാമങ്ങൾ ചെയ്തു.\nDid $done of $total physio exercises today, $date."
}

/** Straight into the family's WhatsApp chat when a number is set; otherwise WhatsApp or the share sheet. */
private fun tellFamily(ctx: Context, whatsAppNumber: String?, done: Int, total: Int) {
    val text = statusText(done, total)
    val digits = whatsAppNumber?.filter { it.isDigit() }.orEmpty()
    if (digits.isNotEmpty() &&
        safeStart(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits?text=" + Uri.encode(text))))
    ) return
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    if (!safeStart(ctx, Intent(send).setPackage("com.whatsapp"))) {
        safeStart(ctx, Intent.createChooser(send, "വീട്ടുകാരെ അറിയിക്കാം"))
    }
}

// ---------- navigation ----------

/** Screens, one thing at a time. */
sealed interface Screen {
    data object Today : Screen
    data class Detail(val index: Int) : Screen
    data class Guided(val index: Int) : Screen
    data class HowFelt(val index: Int) : Screen
    data object AllDone : Screen
    data object Family : Screen
}

/** Also the demo_screen values: home, exercise:N, guided:N, feeling:N, alldone, family. */
private fun encode(s: Screen): String = when (s) {
    Screen.Today -> "home"
    is Screen.Detail -> "exercise:${s.index}"
    is Screen.Guided -> "guided:${s.index}"
    is Screen.HowFelt -> "feeling:${s.index}"
    Screen.AllDone -> "alldone"
    Screen.Family -> "family"
}

private fun decode(v: String): Screen {
    fun idx(prefix: String) = v.removePrefix(prefix).toIntOrNull() ?: 0
    return when {
        v.startsWith("exercise:") -> Screen.Detail(idx("exercise:"))
        v.startsWith("detail:") -> Screen.Detail(idx("detail:"))
        v.startsWith("guided:") -> Screen.Guided(idx("guided:"))
        v.startsWith("feeling:") -> Screen.HowFelt(idx("feeling:"))
        v == "alldone" -> Screen.AllDone
        v == "family" -> Screen.Family
        else -> Screen.Today
    }
}

private const val UI_PREFS = "ui"
private const val ASKED_NOTIFY = "asked_notify"

@Composable
fun App(services: AppServices, demoScreen: String?, onInstallVoice: () -> Unit) {
    val ctx = LocalContext.current
    var saved by rememberSaveable { mutableStateOf(demoScreen ?: "home") }
    val screen = decode(saved)
    fun go(s: Screen) { saved = encode(s) }

    // Re-read the date (and the family's plan and settings) whenever the app comes back to the
    // front, so an app left open overnight starts the new day with no ticks.
    var today by remember { mutableStateOf(LocalDate.now()) }
    var refresh by remember { mutableIntStateOf(0) }
    val lifecycle = LocalLifecycleOwner.current
    DisposableEffect(lifecycle) {
        val obs = LifecycleEventObserver { _, ev ->
            if (ev == Lifecycle.Event.ON_RESUME) {
                val now = LocalDate.now()
                if (now != today) { today = now; go(Screen.Today) }
            }
        }
        lifecycle.lifecycle.addObserver(obs)
        onDispose { lifecycle.lifecycle.removeObserver(obs) }
    }

    val exercises = remember(today, refresh) { services.plan.todaysExercises() }
    val settings = remember(refresh) { services.settings.load() }
    val placeholder = remember(exercises) {
        val ids = exercises.map { it.id }.toSet()
        services.plan.library().any { it.id in ids && it.placeholder }
    }
    var done by remember(today, refresh) { mutableStateOf(services.done.doneOn(today)) }
    fun setDone(id: String, value: Boolean) {
        services.done.setDone(today, id, value)
        done = services.done.doneOn(today)
    }
    fun nextIndex(after: Int = -1): Int? =
        (exercises.indices.filter { it > after } + exercises.indices.filter { it <= after })
            .firstOrNull { exercises[it].id !in done }
    fun goNext(after: Int) { nextIndex(after)?.let { go(Screen.Detail(it)) } ?: go(Screen.AllDone) }

    val voice = services.voice
    val voiceState by voice.state.collectAsState()

    // Ask once for notification permission (Android 13+), so reminders can show.
    val prefs = remember { ctx.getSharedPreferences(UI_PREFS, Context.MODE_PRIVATE) }
    val askNotify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        prefs.edit().putBoolean(ASKED_NOTIFY, true).apply()
    }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && demoScreen == null && !prefs.getBoolean(ASKED_NOTIFY, false)) {
            askNotify.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val callNumber = settings.callNumber?.takeIf { it.isNotBlank() }
    val onCall: (() -> Unit)? = callNumber?.let { n -> { dial(ctx, n) } }

    BackHandler(enabled = screen != Screen.Today) {
        when (screen) {
            is Screen.Guided -> { voice.stop(); go(Screen.Detail(screen.index)) }
            Screen.Family -> { refresh++; go(Screen.Today) }
            else -> go(Screen.Today)
        }
    }

    val doneCount = exercises.count { it.id in done }
    // This week, Monday to Sunday: a day is ticked when every exercise in her plan was done.
    val week = remember(today, done, exercises) {
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        (0..6).map { d ->
            val day = monday.plusDays(d.toLong())
            DayMark(day, when {
                day.isAfter(today) -> null
                exercises.isEmpty() -> false
                else -> {
                    val ids = if (day == today) done else services.done.doneOn(day)
                    exercises.all { it.id in ids }
                }
            })
        }
    }

    // An exercise screen with no exercises (all turned off) falls back to Today.
    val needsExercise = screen is Screen.Detail || screen is Screen.Guided || screen is Screen.HowFelt
    val shown = if (needsExercise && exercises.isEmpty()) Screen.Today else screen

    when (shown) {
        Screen.Today -> TodayScreen(
            exercises = exercises, done = done, today = today, placeholder = placeholder,
            voiceState = voiceState,
            videoFor = { services.media.videoFor(it) },
            onOpen = { go(Screen.Detail(it)) },
            onStart = { goNext(-1) },
            onCall = onCall,
            onInstallVoice = onInstallVoice,
            onFamily = { go(Screen.Family) },
        )
        is Screen.Detail -> {
            val i = shown.index.coerceIn(0, exercises.lastIndex)
            val e = exercises[i]
            ExerciseScreen(
                e, i, exercises.size, e.id in done,
                video = services.media.videoFor(e.id),
                link = services.media.linkFor(e.id)?.takeIf { it.isNotBlank() },
                onBack = { go(Screen.Today) },
                onGuided = { go(Screen.Guided(i)) },
                onSelfDone = { setDone(e.id, true); go(Screen.HowFelt(i)) },
                onNext = { goNext(i) },
                onUndo = { setDone(e.id, false) },
                onOpenLink = { openLink(ctx, it) },
            )
        }
        is Screen.Guided -> {
            val i = shown.index.coerceIn(0, exercises.lastIndex)
            val e = exercises[i]
            GuidedScreen(
                e, voice, video = services.media.videoFor(e.id), praiseIndex = doneCount,
                onFinished = { setDone(e.id, true); go(Screen.HowFelt(i)) },
                onStop = { voice.stop(); go(Screen.Detail(i)) },
            )
        }
        is Screen.HowFelt -> {
            val i = shown.index.coerceIn(0, exercises.lastIndex)
            val e = exercises[i]
            FeelingScreen(
                e,
                onPick = { f ->
                    services.feelings.record(FeelingEntry(today, e.id, f))
                    if (f != Feeling.WORSE) goNext(i)
                },
                onCall = onCall,
                // Worse means stop for today, so she goes back to Today rather than on.
                onAfterWorse = { if (nextIndex() == null) go(Screen.AllDone) else go(Screen.Today) },
            )
        }
        Screen.AllDone -> AllDoneScreen(
            doneCount, exercises.size, voice, week, today,
            onTell = { tellFamily(ctx, settings.whatsAppNumber, doneCount, exercises.size) },
            onHome = { go(Screen.Today) },
        )
        Screen.Family -> FamilySettingsScreen(
            services = services,
            onClose = { refresh++; go(Screen.Today) },
        )
    }
}
