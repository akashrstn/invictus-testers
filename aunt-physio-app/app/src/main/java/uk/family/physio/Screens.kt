package uk.family.physio

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle as JTextStyle
import java.util.Locale

private val ML = Locale.forLanguageTag("ml-IN")

/** One day in this week's strip: null = still to come. */
data class DayMark(val day: LocalDate, val done: Boolean?)

// ---------- shared pieces ----------

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 18.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

/** Primary pill: label on the left, its icon in a round well flush right. */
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
        modifier = modifier.fillMaxWidth().heightIn(min = 80.dp)
            .then(if (elevated) Modifier.shadow(14.dp, RoundedCornerShape(40.dp), ambientColor = container,
                spotColor = container) else Modifier),
        shape = RoundedCornerShape(40.dp),
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 26.dp, end = 10.dp, top = 8.dp, bottom = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(text, style = MaterialTheme.typography.labelLarge)
            if (sub != null) Text(sub, style = MaterialTheme.typography.labelMedium, maxLines = 1,
                overflow = TextOverflow.Ellipsis, color = content.copy(alpha = 0.88f))
        }
        Box(Modifier.size(58.dp).clip(CircleShape).background(content.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), null, Modifier.size(26.dp))
        }
    }
}

@Composable
fun OutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
                  @DrawableRes icon: Int? = null) {
    val c = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 68.dp),
        shape = RoundedCornerShape(34.dp),
        border = BorderStroke(2.5.dp, c.onBackground),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = c.onBackground),
    ) {
        if (icon != null) { Icon(painterResource(icon), null, Modifier.size(24.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
    }
}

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
private fun weekdayShortMl(d: LocalDate) = d.dayOfWeek.getDisplayName(JTextStyle.SHORT, ML)
private fun monthMl(d: LocalDate) = d.month.getDisplayName(JTextStyle.FULL_STANDALONE, ML)

/**
 * The signature: a tear-off wall-calendar sheet. Raspberry binding strip with punched holes,
 * a huge date in ink, the day and month beside it, then whatever the sheet carries below.
 */
@Composable
fun CalendarSheet(today: LocalDate, status: String?, modifier: Modifier = Modifier,
                  below: @Composable ColumnScope.() -> Unit = {}) {
    val c = MaterialTheme.colorScheme
    Column(
        modifier.fillMaxWidth()
            .shadow(18.dp, RoundedCornerShape(26.dp), ambientColor = Color(0x3316161A), spotColor = Color(0x3316161A))
            .clip(RoundedCornerShape(26.dp)).background(c.surfaceContainer)
    ) {
        val hole = c.surfaceContainer
        Canvas(Modifier.fillMaxWidth().height(16.dp).background(c.primary)) {
            val n = 6
            for (i in 0 until n) {
                val x = size.width * (i + 0.5f) / n
                drawCircle(hole, radius = 4.5.dp.toPx(), center = Offset(x, size.height / 2))
            }
        }
        Row(Modifier.padding(start = 20.dp, end = 16.dp, top = 6.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("${today.dayOfMonth}", style = MaterialTheme.typography.displayMedium, color = c.onSurface,
                modifier = Modifier.semantics { heading() })
            Spacer(Modifier.width(14.dp))
            Column {
                Text(weekdayMl(today), style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
                Text(monthMl(today), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                if (status != null) Text(status, style = MaterialTheme.typography.titleMedium, color = c.primary)
            }
        }
        below()
    }
}

/** This week as a calendar row: finished days inked in, today ringed. */
@Composable
fun WeekStrip(week: List<DayMark>, today: LocalDate) {
    val c = MaterialTheme.colorScheme
    val doneDays = week.count { it.done == true }
    Row(
        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
            contentDescription = "ഈ ആഴ്ച $doneDays ദിവസം ചെയ്തു"
        },
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        week.forEach { m ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(weekdayShortMl(m.day), style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant,
                    maxLines = 1)
                Spacer(Modifier.height(4.dp))
                val done = m.done == true
                val isToday = m.day == today
                Box(
                    Modifier.size(42.dp).clip(CircleShape)
                        .background(if (done) c.onBackground else Color.Transparent)
                        .then(if (isToday && !done) Modifier.border(2.5.dp, c.primary, CircleShape) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${m.day.dayOfMonth}", style = MaterialTheme.typography.titleMedium,
                        color = when { done -> c.background; isToday -> c.primary; else -> c.onSurface })
                }
            }
        }
    }
}

// ---------- Home ----------

@Composable
fun HomeScreen(
    exercises: List<Exercise>,
    done: Set<String>,
    today: LocalDate,
    voiceState: Voice.State,
    week: List<DayMark>,
    onOpen: (Int) -> Unit,
    onStart: () -> Unit,
    onShare: () -> Unit,
    onInstallVoice: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val count = exercises.count { it.id in done }
    val allDone = count == exercises.size
    val next = exercises.firstOrNull { it.id !in done }
    Page {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(0.dp)) {
            item {
                CalendarSheet(today, if (allDone) "എല്ലാം കഴിഞ്ഞു" else "${Ml.of(count, exercises.size)} കഴിഞ്ഞു") {
                    Box(Modifier.fillMaxWidth().height(1.5.dp).background(c.outlineVariant))
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        exercises.forEachIndexed { i, e -> ExerciseRow(e, e.id in done) { onOpen(i) } }
                    }
                }
            }
            if (voiceState == Voice.State.NO_MALAYALAM) {
                item {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "മലയാളം ശബ്ദം ഫോണിൽ ഇല്ല. ചേർക്കാൻ ഇവിടെ തൊടുക.\nMalayalam voice missing: tap to add it.",
                        style = MaterialTheme.typography.bodyMedium, color = c.onTertiaryContainer,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.tertiaryContainer)
                            .clickable(role = Role.Button, onClick = onInstallVoice).heightIn(min = 56.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)); WeekStrip(week, today) }
            item {
                Spacer(Modifier.height(14.dp))
                Text("ഡോക്ടറോടോ ഫിസിയോയോടോ ചോദിച്ച് ഉറപ്പാക്കിയ ശേഷം മാത്രം. Placeholder exercises: check with a UK physio or GP.",
                    style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
            }
        }
        if (allDone) PillButton("വീട്ടുകാരെ അറിയിക്കാം", R.drawable.ic_share, onShare,
            container = c.secondary, content = c.onSecondary)
        else PillButton("തുടങ്ങാം", R.drawable.ic_play, onStart, sub = next?.let { "അടുത്തത്: ${it.nameMl}" })
    }
}

@Composable
private fun ExerciseRow(e: Exercise, isDone: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val label = "${e.nameMl}. ${Ml.repsLabel(e)}. ${if (isDone) "ചെയ്തു" else "ചെയ്തിട്ടില്ല"}"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).clip(RoundedCornerShape(16.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(positionIcon(e.position)), null, Modifier.size(28.dp), tint = c.onSurfaceVariant)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(e.nameMl, style = MaterialTheme.typography.titleMedium,
                color = if (isDone) c.onSurfaceVariant else c.onSurface)
            Text(Ml.repsLabel(e), style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }
        Spacer(Modifier.width(10.dp))
        Box(
            Modifier.size(40.dp).clip(CircleShape)
                .background(if (isDone) c.primary else Color.Transparent)
                .then(if (!isDone) Modifier.border(2.5.dp, c.outline, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) { if (isDone) Icon(painterResource(R.drawable.ic_check), null, Modifier.size(24.dp), tint = c.onPrimary) }
    }
}

// ---------- One exercise ----------

@Composable
fun DetailScreen(
    e: Exercise, index: Int, total: Int, isDone: Boolean,
    onGuided: () -> Unit, onDone: () -> Unit, onUndo: () -> Unit, onHome: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    Page {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onHome, modifier = Modifier.heightIn(min = 56.dp)) {
                Icon(painterResource(R.drawable.ic_back), null, Modifier.size(26.dp), tint = c.onBackground)
                Spacer(Modifier.width(4.dp))
                Text("പട്ടിക", style = MaterialTheme.typography.titleMedium, color = c.onBackground)
            }
            Spacer(Modifier.weight(1f))
            Text("${index + 1} / $total", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(e.nameMl, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(positionIcon(e.position)), null, Modifier.size(30.dp), tint = c.secondary)
                Spacer(Modifier.width(10.dp))
                Text(positionMl(e.position), style = MaterialTheme.typography.titleMedium, color = c.secondary)
            }
            // Picture slot: a photo or short clip of the exercise can go here later.
            Text(e.howMl, style = MaterialTheme.typography.bodyLarge, color = c.onBackground)
            Text(Ml.repsLabel(e), style = MaterialTheme.typography.headlineMedium, color = c.onBackground)
            if (isDone) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_check), null, Modifier.size(26.dp), tint = c.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("ഇന്ന് ചെയ്തു", style = MaterialTheme.typography.titleLarge, color = c.primary)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text("തെറ്റി, ചെയ്തില്ല", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        PillButton("കൂടെ ചെയ്യാം", R.drawable.ic_play, onGuided)
        OutlineButton(if (isDone) "അടുത്തത്" else "ഞാൻ തനിയെ ചെയ്തു", onDone,
            icon = if (isDone) null else R.drawable.ic_check)
    }
}

// ---------- Guided timer ----------

@Composable
fun GuidedScreen(e: Exercise, voice: Voice, praiseIndex: Int = 0, onFinished: () -> Unit, onStop: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val cues = remember(e.id) { GuidedSession.build(e, praiseIndex) }
    var step by remember { mutableIntStateOf(0) }
    var big by remember { mutableStateOf("") }
    var paused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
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
        onFinished()
    }

    val cue = cues[step]
    // Rep track: where we are in the current side's reps.
    val repNow = cue.big.toIntOrNull() ?: 0
    Page {
        Text(
            buildString { append(e.nameMl) },
            style = MaterialTheme.typography.titleLarge, color = c.onSurfaceVariant,
        )
        if (cue.side != null) Text(cue.side, style = MaterialTheme.typography.headlineMedium, color = c.primary)
        Row(verticalAlignment = Alignment.Bottom) {
            Text(big, style = MaterialTheme.typography.displayLarge, color = c.onBackground,
                modifier = Modifier.semantics { contentDescription = cue.caption })
            if (repNow > 0 && !cue.countdown) {
                Spacer(Modifier.width(8.dp))
                Text("/ ${e.reps}", style = MaterialTheme.typography.headlineLarge, color = c.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 24.dp))
            }
        }
        Text(cue.caption, style = MaterialTheme.typography.titleLarge, color = c.onBackground)
        RepTrack(total = e.reps, current = repNow)
        Row(verticalAlignment = Alignment.Top) {
            Icon(painterResource(R.drawable.ic_voice), null, Modifier.size(26.dp).padding(top = 2.dp), tint = c.secondary)
            Spacer(Modifier.width(10.dp))
            Text(cue.speech, style = MaterialTheme.typography.bodyLarge, color = c.onBackground,
                maxLines = 4, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlineButton(if (paused) "തുടരാം" else "ഇടവേള", {
                paused = !paused
                if (paused) voice.stop()
            }, Modifier.weight(1f), icon = if (paused) R.drawable.ic_play else R.drawable.ic_pause)
            OutlineButton("വീണ്ടും പറയൂ", { scope.launch { voice.say(cue.key, cue.speech) } },
                Modifier.weight(1f), icon = R.drawable.ic_repeat)
        }
        Text("വേദന കൂടിയാൽ നിർത്തുക.", style = MaterialTheme.typography.titleMedium, color = c.onTertiaryContainer)
        PillButton("നിർത്തുക", R.drawable.ic_stop, onStop,
            container = c.inverseSurface, content = c.inverseOnSurface, elevated = false)
    }
}

@Composable
private fun RepTrack(total: Int, current: Int) {
    val c = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (i in 1..total) {
            Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(6.dp)).background(
                when { i < current -> c.onBackground; i == current -> c.primary; else -> c.outlineVariant }))
        }
    }
}

// ---------- All done ----------

@Composable
fun AllDoneScreen(done: Int, total: Int, voice: Voice, week: List<DayMark>, today: LocalDate,
                  onShare: () -> Unit, onHome: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var spoken by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!spoken) { spoken = true; voice.say("all_done", Ml.ALL_DONE) } }
    Page {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(18.dp)) {
            CalendarSheet(today, null) {
                Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp)) {
                    Text("ഇന്നത്തേത് കഴിഞ്ഞു.", style = MaterialTheme.typography.headlineLarge)
                    Text("$total-ഉം ചെയ്തു. നന്നായി ചെയ്തു!", style = MaterialTheme.typography.bodyLarge,
                        color = c.onSurfaceVariant)
                }
            }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { FamilyPhotoOrStamp() }
            WeekStrip(week, today)
        }
        PillButton("വീട്ടുകാരെ അറിയിക്കാം", R.drawable.ic_share, onShare,
            container = c.secondary, content = c.onSecondary)
        OutlineButton("ആദ്യ പേജിലേക്ക്", onHome)
    }
}

/** assets/family.jpg if the family adds one; otherwise the rubber "done" stamp. */
@Composable
fun FamilyPhotoOrStamp() {
    val ctx = LocalContext.current
    val photo = remember {
        runCatching { ctx.assets.open("family.jpg").use { android.graphics.BitmapFactory.decodeStream(it) } }
            .getOrNull()?.asImageBitmap()
    }
    if (photo != null) {
        Image(photo, contentDescription = "കുടുംബം",
            modifier = Modifier.size(200.dp).clip(RoundedCornerShape(28.dp)), contentScale = ContentScale.Crop)
        return
    }
    val ink = MaterialTheme.colorScheme.secondary
    Box(Modifier.size(170.dp).rotate(-12f), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(ink, radius = size.minDimension / 2 - 4.dp.toPx(), style = Stroke(6.dp.toPx()))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(painterResource(R.drawable.ic_check), null, Modifier.size(60.dp), tint = ink)
            Text("ചെയ്തു", style = MaterialTheme.typography.headlineMedium, color = ink)
        }
    }
}
