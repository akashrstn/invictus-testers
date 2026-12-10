package uk.family.physio

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

private val ML = Locale.forLanguageTag("ml-IN")

/** One day in this week's row: null = still to come. */
data class DayMark(val day: LocalDate, val done: Boolean?)

// ---------- shared pieces ----------

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** The one main action on a screen: a big filled button, icon then label. */
@Composable
fun PillButton(
    text: String, @DrawableRes icon: Int, onClick: () -> Unit,
    modifier: Modifier = Modifier, sub: String? = null,
    container: Color = MaterialTheme.colorScheme.primary,
    content: Color = MaterialTheme.colorScheme.onPrimary,
    elevated: Boolean = true,
) {
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 80.dp),
        shape = RoundedCornerShape(40.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        elevation = if (elevated) ButtonDefaults.buttonElevation(defaultElevation = 2.dp) else null,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Icon(painterResource(icon), null, Modifier.size(34.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.labelLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelMedium, maxLines = 2,
                overflow = TextOverflow.Ellipsis, color = content)
        }
    }
}

/** A second action: outlined, still big. */
@Composable
fun OutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
                  @DrawableRes icon: Int? = null) {
    val c = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 72.dp),
        shape = RoundedCornerShape(36.dp),
        border = BorderStroke(2.dp, c.onBackground),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.onBackground),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
    ) {
        if (icon != null) { Icon(painterResource(icon), null, Modifier.size(28.dp)); Spacer(Modifier.width(10.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

@Composable
private fun BackBar(onBack: () -> Unit, trailing: String? = null) {
    val c = MaterialTheme.colorScheme
    Row(verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = onBack, modifier = Modifier.heightIn(min = 56.dp),
            contentPadding = PaddingValues(start = 4.dp, end = 16.dp)) {
            Icon(painterResource(R.drawable.ic_back), null, Modifier.size(30.dp), tint = c.onBackground)
            Spacer(Modifier.width(6.dp))
            Text("തിരികെ", style = MaterialTheme.typography.titleMedium, color = c.onBackground)
        }
        Spacer(Modifier.weight(1f))
        if (trailing != null) Text(trailing, style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
    }
}

@DrawableRes
private fun positionIcon(p: String) = when (p) {
    "sitting" -> R.drawable.ic_chair
    "standing" -> R.drawable.ic_stand
    else -> R.drawable.ic_bed
}

private fun positionMl(p: String) = when (p) {
    "sitting" -> "കസേരയിൽ ഇരുന്ന്"
    "standing" -> "പിടിച്ചു നിന്ന്"
    else -> "കട്ടിലിൽ കിടന്ന്"
}

private fun weekdayMl(d: LocalDate) = d.dayOfWeek.getDisplayName(JTextStyle.FULL, ML)
private fun weekdayNarrowMl(d: LocalDate) = d.dayOfWeek.getDisplayName(JTextStyle.NARROW, ML)
private fun monthMl(d: LocalDate) = d.month.getDisplayName(JTextStyle.FULL_STANDALONE, ML)

/** Round tick: filled when done, an empty ring when not. */
@Composable
private fun DoneTick(done: Boolean, size: Dp) {
    val c = MaterialTheme.colorScheme
    Box(
        Modifier.size(size).clip(CircleShape)
            .background(if (done) c.primary else Color.Transparent)
            .then(if (!done) Modifier.border(2.5.dp, c.outline, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (done) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(size * 0.6f), tint = c.onPrimary)
    }
}

/** The exercise's picture: a still from its video, or the drawn position icon. */
@Composable
private fun ExerciseThumb(e: Exercise, video: Uri?, modifier: Modifier) {
    val c = MaterialTheme.colorScheme
    val frame = rememberVideoFrame(video)
    Box(modifier.clip(RoundedCornerShape(20.dp)).background(c.surfaceVariant), contentAlignment = Alignment.Center) {
        if (frame != null) {
            Image(frame, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(painterResource(positionIcon(e.position)), null, Modifier.fillMaxSize(0.62f), tint = c.secondary)
        }
    }
}

/** This week, Monday to Sunday: a tick for each day she finished. */
@Composable
fun WeekStrip(week: List<DayMark>, today: LocalDate) {
    val c = MaterialTheme.colorScheme
    val doneDays = week.count { it.done == true }
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "ഈ ആഴ്ച $doneDays ദിവസം ചെയ്തു"
        },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        week.forEach { m ->
            val done = m.done == true
            val isToday = m.day == today
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(weekdayNarrowMl(m.day), style = MaterialTheme.typography.labelMedium,
                    color = if (isToday) c.primary else c.onSurfaceVariant, maxLines = 1)
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .background(if (done) c.primary else Color.Transparent)
                        .then(when {
                            done -> Modifier
                            isToday -> Modifier.border(2.5.dp, c.primary, CircleShape)
                            m.done == false -> Modifier.border(2.dp, c.outline, CircleShape)
                            else -> Modifier.border(1.5.dp, c.outlineVariant, CircleShape)
                        }),
                    contentAlignment = Alignment.Center,
                ) {
                    if (done) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(26.dp), tint = c.onPrimary)
                    else Text("${m.day.dayOfMonth}", style = MaterialTheme.typography.labelMedium,
                        color = if (isToday) c.primary else c.onSurfaceVariant, maxLines = 1)
                }
            }
        }
    }
}

// ---------- Today ----------

@Composable
fun TodayScreen(
    exercises: List<Exercise>,
    done: Set<String>,
    today: LocalDate,
    placeholder: Boolean,
    voiceState: Voice.State,
    videoFor: (String) -> Uri?,
    onOpen: (Int) -> Unit,
    onStart: () -> Unit,
    onCall: (() -> Unit)?,
    onInstallVoice: () -> Unit,
    onFamily: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val count = exercises.count { it.id in done }
    val allDone = exercises.isNotEmpty() && count == exercises.size
    val next = exercises.firstOrNull { it.id !in done }
    Page {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(weekdayMl(today), style = MaterialTheme.typography.headlineLarge, color = c.onBackground,
                    modifier = Modifier.semantics { heading() })
                Text("${monthMl(today)} ${today.dayOfMonth}", style = MaterialTheme.typography.titleMedium,
                    color = c.onSurfaceVariant)
            }
            if (onCall != null) {
                Spacer(Modifier.width(12.dp))
                FilledTonalButton(
                    onClick = onCall,
                    modifier = Modifier.heightIn(min = 64.dp)
                        .semantics { contentDescription = "വീട്ടുകാരെ വിളിക്കാം" },
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                ) {
                    Icon(painterResource(R.drawable.ic_phone), null, Modifier.size(30.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("വിളിക്കാം", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
        if (exercises.isNotEmpty()) {
            Text(
                if (allDone) "ഇന്നത്തേത് എല്ലാം കഴിഞ്ഞു" else "${Ml.of(count, exercises.size)} കഴിഞ്ഞു",
                style = MaterialTheme.typography.titleLarge, color = c.primary,
            )
        }
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            itemsIndexed(exercises, key = { _, e -> e.id }) { i, e ->
                ExerciseTile(e, e.id in done, videoFor(e.id)) { onOpen(i) }
            }
            if (exercises.isEmpty()) {
                item {
                    Text("ഇന്ന് വ്യായാമങ്ങളൊന്നുമില്ല.", style = MaterialTheme.typography.titleLarge,
                        color = c.onBackground, modifier = Modifier.padding(vertical = 24.dp))
                }
            }
            if (voiceState == Voice.State.NO_MALAYALAM) {
                item {
                    Text(
                        "മലയാളം ശബ്ദം ഫോണിൽ ഇല്ല. ചേർക്കാൻ ഇവിടെ തൊടുക.",
                        style = MaterialTheme.typography.bodyMedium, color = c.onTertiaryContainer,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.tertiaryContainer)
                            .clickable(role = Role.Button, onClick = onInstallVoice).heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    )
                }
            }
            if (placeholder) {
                item {
                    Text(
                        "ഈ വ്യായാമങ്ങൾ ഒരു ഫിസിയോ ഇതുവരെ പരിശോധിച്ചിട്ടില്ല. സംശയമുണ്ടെങ്കിൽ ഡോക്ടറോട് ചോദിക്കുക.",
                        style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            item { FamilySettingsEntry(onFamily) }
        }
        if (exercises.isNotEmpty()) {
            if (allDone) PillButton("ഇന്നത്തേത് കഴിഞ്ഞു", R.drawable.ic_check, onStart,
                container = c.secondary, content = c.onSecondary)
            else PillButton("തുടങ്ങാം", R.drawable.ic_play, onStart, sub = next?.let { "അടുത്തത്: ${it.nameMl}" })
        }
    }
}

@Composable
private fun ExerciseTile(e: Exercise, isDone: Boolean, video: Uri?, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val label = "${e.nameMl}. ${Ml.repsLabel(e)}. ${if (isDone) "ചെയ്തു" else "ചെയ്തിട്ടില്ല"}"
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) { contentDescription = label },
        shape = RoundedCornerShape(24.dp),
        color = c.surfaceContainer,
        border = BorderStroke(1.dp, c.outlineVariant),
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
            ExerciseThumb(e, video, Modifier.size(64.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(e.nameMl, style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                Spacer(Modifier.height(2.dp))
                Text(Ml.repsLabel(e), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            DoneTick(isDone, 48.dp)
        }
    }
}

/** Kept out of her way: a short tap only shows a hint; it opens after a 2-second hold. */
@Composable
private fun FamilySettingsEntry(onOpen: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val open by rememberUpdatedState(onOpen)
    var holding by remember { mutableStateOf(false) }
    val hint = "Hold to open family settings"
    fun showHint() { Toast.makeText(context, hint, Toast.LENGTH_SHORT).show() }
    Box(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(24.dp))
                .background(if (holding) c.surfaceVariant else Color.Transparent)
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown()
                        holding = true
                        var timedOut = true
                        val up = withTimeoutOrNull(FAMILY_HOLD_MS) {
                            waitForUpOrCancellation().also { timedOut = false }
                        }
                        holding = false
                        if (timedOut) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            open()
                        } else if (up != null) {
                            showHint()
                        }
                    }
                }
                .semantics {
                    role = Role.Button
                    onClick(label = hint) { showHint(); true }
                    onLongClick(label = "Open family settings") { open(); true }
                }
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text("Family settings", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
        }
    }
}

private const val FAMILY_HOLD_MS = 2000L

// ---------- One exercise ----------

@Composable
fun ExerciseScreen(
    e: Exercise, index: Int, total: Int, isDone: Boolean,
    video: Uri?, link: String?,
    onBack: () -> Unit, onGuided: () -> Unit, onSelfDone: () -> Unit, onNext: () -> Unit,
    onUndo: () -> Unit, onOpenLink: (String) -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var enlarged by rememberSaveable(e.id) { mutableStateOf(false) }
    if (enlarged && video != null) {
        BackHandler { enlarged = false }
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            LoopingVideo(video, Modifier.fillMaxSize().safeDrawingPadding())
            // Over the video so the tap reaches Compose, not the player view.
            Box(Modifier.fillMaxSize().clickable(onClickLabel = "ചെറുതാക്കാം") { enlarged = false })
        }
        return
    }
    Page {
        BackBar(onBack, "${index + 1} / $total")
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(e.nameMl, style = MaterialTheme.typography.headlineLarge, color = c.onBackground,
                modifier = Modifier.semantics { heading() })
            if (video != null) {
                Box(Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(24.dp)).background(Color.Black)) {
                    LoopingVideo(video, Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().clickable(onClickLabel = "വലുതാക്കാം") { enlarged = true })
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(10.dp).size(48.dp).clip(CircleShape)
                            .background(Color(0x99000000)),
                        contentAlignment = Alignment.Center,
                    ) { Icon(painterResource(R.drawable.ic_expand), null, Modifier.size(28.dp), tint = Color.White) }
                }
            } else {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(c.surfaceVariant)
                        .padding(vertical = 20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(painterResource(positionIcon(e.position)), null, Modifier.size(128.dp), tint = c.secondary)
                    Spacer(Modifier.height(8.dp))
                    Text(positionMl(e.position), style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                }
                if (link != null) OutlineButton("വീഡിയോ കാണാം", { onOpenLink(link) }, icon = R.drawable.ic_open)
            }

            val steps = e.steps.ifEmpty { listOf(e.howMl).filter { it.isNotBlank() } }
            if (steps.isNotEmpty()) {
                Text("ചെയ്യേണ്ട വിധം", style = MaterialTheme.typography.titleLarge, color = c.onBackground,
                    modifier = Modifier.semantics { heading() })
                steps.forEachIndexed { i, s ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(c.secondary),
                            contentAlignment = Alignment.Center) {
                            Text("${i + 1}", style = MaterialTheme.typography.titleMedium, color = c.onSecondary)
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(s, style = MaterialTheme.typography.bodyLarge, color = c.onBackground,
                            modifier = Modifier.weight(1f).padding(top = 4.dp))
                    }
                }
            }

            if (e.cautions.isNotEmpty()) {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(c.tertiaryContainer)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(painterResource(R.drawable.ic_caution), null, Modifier.size(30.dp),
                            tint = c.onTertiaryContainer)
                        Spacer(Modifier.width(10.dp))
                        Text("ശ്രദ്ധിക്കുക", style = MaterialTheme.typography.titleLarge, color = c.onTertiaryContainer,
                            modifier = Modifier.semantics { heading() })
                    }
                    e.cautions.forEach {
                        Text("•  $it", style = MaterialTheme.typography.bodyLarge, color = c.onTertiaryContainer)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(R.drawable.ic_repeat), null, Modifier.size(30.dp), tint = c.primary)
                Spacer(Modifier.width(12.dp))
                Text(Ml.repsLabel(e), style = MaterialTheme.typography.headlineSmall, color = c.onBackground)
            }

            if (isDone) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    DoneTick(true, 40.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("ഇന്ന് ചെയ്തു", style = MaterialTheme.typography.titleLarge, color = c.primary,
                        modifier = Modifier.weight(1f))
                    TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("തെറ്റി, ചെയ്തില്ല", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        PillButton("കൂടെ ചെയ്യാം", R.drawable.ic_play, onGuided)
        if (isDone) OutlineButton("അടുത്തത്", onNext)
        else OutlineButton("ഞാൻ തനിയെ ചെയ്തു", onSelfDone, icon = R.drawable.ic_check)
    }
}

// ---------- Do it with me ----------

@Composable
fun GuidedScreen(
    e: Exercise, voice: Voice, video: Uri?, praiseIndex: Int = 0,
    onFinished: () -> Unit, onStop: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val cues = remember(e.id) { GuidedSession.build(e, praiseIndex) }
    var step by remember { mutableIntStateOf(0) }
    var big by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val finished by rememberUpdatedState(onFinished)

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    // A phone call or the screen turning off pauses the session; she resumes with the button.
    val guidedLifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(guidedLifecycle) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, ev ->
            if (ev == androidx.lifecycle.Lifecycle.Event.ON_PAUSE && !paused) { paused = true; voice.stop() }
        }
        guidedLifecycle.lifecycle.addObserver(obs)
        onDispose { guidedLifecycle.lifecycle.removeObserver(obs) }
    }

    LaunchedEffect(e.id) {
        suspend fun waitWhilePaused() { while (paused) delay(150) }
        suspend fun hold(ms: Long, countdown: Boolean) {
            var left = ms
            while (left > 0) {
                waitWhilePaused()
                if (countdown) big = "${(left + 999) / 1000}"
                val tick = minOf(250L, left); delay(tick); left -= tick
            }
        }
        for ((i, cue) in cues.withIndex()) {
            waitWhilePaused()
            step = i
            big = if (cue.countdown) "${cue.waitMs / 1000}" else cue.big
            voice.say(cue.key, cue.speech)
            hold(cue.waitMs, cue.countdown)
        }
        finished()
    }

    val cue = cues[step]
    val repNow = cue.big.toIntOrNull() ?: 0
    Page {
        Text(e.nameMl, style = MaterialTheme.typography.titleLarge, color = c.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (video != null) {
                Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(20.dp)).background(Color.Black)) {
                    LoopingVideo(video, Modifier.fillMaxSize())
                }
            }
            if (cue.side != null) Text(cue.side, style = MaterialTheme.typography.headlineMedium, color = c.primary)
            Row(verticalAlignment = Alignment.Bottom) {
                Text(big, style = MaterialTheme.typography.displayLarge, color = c.onBackground, maxLines = 1,
                    modifier = Modifier.semantics { contentDescription = cue.caption })
                if (repNow > 0 && !cue.countdown) {
                    Spacer(Modifier.width(8.dp))
                    Text("/ ${e.reps}", style = MaterialTheme.typography.headlineLarge, color = c.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 28.dp))
                }
            }
            // "6 of 10" is already on screen as the big number; show the caption only for other cues.
            if (repNow == 0 || cue.countdown) Text(cue.caption, style = MaterialTheme.typography.titleLarge, color = c.onBackground)
            RepTrack(total = e.reps, current = repNow)
            Row(verticalAlignment = Alignment.Top) {
                Icon(painterResource(R.drawable.ic_voice), null, Modifier.size(28.dp).padding(top = 2.dp),
                    tint = c.secondary)
                Spacer(Modifier.width(10.dp))
                Text(cue.speech, style = MaterialTheme.typography.bodyLarge, color = c.onBackground,
                    maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton(if (paused) "തുടരാം" else "ഇടവേള", {
                paused = !paused
                if (paused) voice.stop()
            }, Modifier.weight(1f), icon = if (paused) R.drawable.ic_play else R.drawable.ic_pause)
            OutlineButton("വീണ്ടും പറയൂ", { scope.launch { voice.say(cue.key, cue.speech) } },
                Modifier.weight(1f), icon = R.drawable.ic_repeat)
        }
        Text("വേദന കൂടിയാൽ നിർത്തുക", style = MaterialTheme.typography.titleMedium, color = c.onTertiaryContainer,
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(c.tertiaryContainer)
                .padding(horizontal = 16.dp, vertical = 10.dp))
        PillButton("നിർത്തുക", R.drawable.ic_stop, onStop,
            container = c.inverseSurface, content = c.inverseOnSurface, elevated = false)
    }
}

@Composable
private fun RepTrack(total: Int, current: Int) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 1..total) {
            Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(7.dp)).background(
                when { i < current -> c.onBackground; i == current -> c.primary; else -> c.outline }))
        }
    }
}

// ---------- How did that feel ----------

/**
 * Three big choices. [onPick] records the answer (the caller moves on for better and same).
 * Worse stays here and shows the calm stop-for-today message.
 */
@Composable
fun FeelingScreen(
    e: Exercise,
    onPick: (Feeling) -> Unit,
    onCall: (() -> Unit)?,
    onAfterWorse: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var worse by rememberSaveable(e.id) { mutableStateOf(false) }
    var picked by remember(e.id) { mutableStateOf(false) }
    if (worse) {
        WorseMessage(onCall, onAfterWorse)
        return
    }
    fun pick(f: Feeling) {
        if (picked) return
        picked = true
        if (f == Feeling.WORSE) worse = true
        onPick(f)
    }
    Page {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(e.nameMl, style = MaterialTheme.typography.titleLarge, color = c.onSurfaceVariant)
            Text("ഇപ്പോൾ എങ്ങനെയുണ്ട്?", style = MaterialTheme.typography.headlineLarge, color = c.onBackground,
                modifier = Modifier.semantics { heading() })
            Spacer(Modifier.height(4.dp))
            FeelingChoice(R.drawable.ic_face_better, "ആശ്വാസം", c.secondary) { pick(Feeling.BETTER) }
            FeelingChoice(R.drawable.ic_face_same, "അതുപോലെ", c.onSurfaceVariant) { pick(Feeling.SAME) }
            FeelingChoice(R.drawable.ic_face_worse, "കൂടുതൽ വേദന", c.primary) { pick(Feeling.WORSE) }
        }
    }
}

@Composable
private fun FeelingChoice(@DrawableRes face: Int, label: String, tint: Color, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp),
        shape = RoundedCornerShape(28.dp),
        color = c.surfaceContainer,
        border = BorderStroke(2.dp, c.outlineVariant),
    ) {
        Row(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(face), null, Modifier.size(76.dp), tint = tint)
            Spacer(Modifier.width(20.dp))
            Text(label, style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
        }
    }
}

@Composable
private fun WorseMessage(onCall: (() -> Unit)?, onOk: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Page {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(12.dp))
            Icon(painterResource(R.drawable.ic_bed), null, Modifier.size(96.dp), tint = c.secondary)
            Text("ഇന്നത്തേക്ക് ഇത് മതി", style = MaterialTheme.typography.headlineLarge, color = c.onBackground,
                modifier = Modifier.semantics { heading() })
            Text("ഇന്ന് ഇനി വ്യായാമം ചെയ്യേണ്ട. കുറച്ചു നേരം വിശ്രമിക്കൂ.",
                style = MaterialTheme.typography.bodyLarge, color = c.onBackground)
            Text("വേദന കഠിനമാണെങ്കിലോ പുതിയ വേദനയാണെങ്കിലോ വീട്ടുകാരെ വിളിക്കൂ.",
                style = MaterialTheme.typography.bodyLarge, color = c.onBackground)
        }
        if (onCall != null) {
            PillButton("വീട്ടുകാരെ വിളിക്കാം", R.drawable.ic_phone, onCall)
            OutlineButton("ശരി", onOk)
        } else {
            PillButton("ശരി", R.drawable.ic_check, onOk)
        }
    }
}

// ---------- All done ----------

@Composable
fun AllDoneScreen(
    done: Int, total: Int, voice: Voice, week: List<DayMark>, today: LocalDate,
    onTell: () -> Unit, onHome: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    var spoken by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!spoken) { spoken = true; voice.say("all_done", Ml.ALL_DONE) } }
    Page {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.size(140.dp).clip(CircleShape).background(c.primaryContainer),
                contentAlignment = Alignment.Center) {
                Icon(painterResource(R.drawable.ic_check), null, Modifier.size(88.dp), tint = c.primary)
            }
            Text("നന്നായി ചെയ്തു!", style = MaterialTheme.typography.displaySmall, color = c.onBackground,
                textAlign = TextAlign.Center, modifier = Modifier.semantics { heading() })
            Text(
                if (total > 0 && done >= total) "ഇന്നത്തെ എല്ലാ വ്യായാമങ്ങളും ചെയ്തു"
                else "ഇന്ന് ${Ml.of(done, total)} വ്യായാമങ്ങൾ ചെയ്തു",
                style = MaterialTheme.typography.titleLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text("ഈ ആഴ്ച", style = MaterialTheme.typography.titleLarge, color = c.onBackground,
                modifier = Modifier.fillMaxWidth().semantics { heading() })
            WeekStrip(week, today)
        }
        PillButton("വീട്ടുകാരെ അറിയിക്കാം", R.drawable.ic_share, onTell,
            container = c.secondary, content = c.onSecondary)
        OutlineButton("ആദ്യ പേജിലേക്ക്", onHome)
    }
}
