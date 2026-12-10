package uk.family.physio

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ML = Locale.forLanguageTag("ml-IN")

// ---------- shared pieces ----------

@Composable
private fun Page(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }
}

@Composable
fun BigButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier,
              danger: Boolean = false) {
    val c = MaterialTheme.colorScheme
    Button(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 80.dp),
        shape = RoundedCornerShape(24.dp),
        colors = if (danger) ButtonDefaults.buttonColors(containerColor = c.inverseSurface, contentColor = c.inverseOnSurface)
        else ButtonDefaults.buttonColors(),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
fun SecondButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.fillMaxWidth().heightIn(min = 68.dp),
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(3.dp, MaterialTheme.colorScheme.primary),
    ) { Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
}

@Composable
private fun Note(text: String, onClick: (() -> Unit)? = null) {
    val c = MaterialTheme.colorScheme
    Text(
        text,
        style = MaterialTheme.typography.bodyMedium,
        color = c.onTertiaryContainer,
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(c.tertiaryContainer)
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .heightIn(min = 48.dp).padding(horizontal = 14.dp, vertical = 10.dp),
    )
}

private fun positionIcon(p: String) = when (p) {
    "sitting" -> "🪑"
    "standing" -> "🧍"
    else -> "🛏️"
}

private fun positionMl(p: String) = when (p) {
    "sitting" -> "കസേരയിൽ ഇരുന്ന്"
    "standing" -> "പിടിച്ചു നിന്ന്"
    else -> "കിടന്നുകൊണ്ട്"
}

// ---------- Home ----------

@Composable
fun HomeScreen(
    exercises: List<Exercise>,
    done: Set<String>,
    today: LocalDate,
    voiceState: Voice.State,
    week: List<Boolean?>,
    onOpen: (Int) -> Unit,
    onStart: () -> Unit,
    onShare: () -> Unit,
    onInstallVoice: () -> Unit,
) {
    val c = MaterialTheme.colorScheme
    val count = exercises.count { it.id in done }
    val allDone = count == exercises.size
    Page {
        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column {
                    Text("ഇന്നത്തെ വ്യായാമങ്ങൾ", style = MaterialTheme.typography.headlineLarge,
                        modifier = Modifier.semantics { heading() })
                    Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", ML)),
                        style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
                }
            }
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.primaryContainer)
                        .padding(16.dp)
                ) {
                    Text(if (allDone) "എല്ലാം കഴിഞ്ഞു ✓" else "${Ml.of(count, exercises.size)} കഴിഞ്ഞു",
                        style = MaterialTheme.typography.titleLarge, color = c.onPrimaryContainer)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { if (exercises.isEmpty()) 0f else count / exercises.size.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(7.dp)),
                        color = c.primary, trackColor = c.outlineVariant,
                        drawStopIndicator = {},
                    )
                }
            }
            item { WeekLamps(week) }
            if (voiceState == Voice.State.NO_MALAYALAM) {
                item {
                    Note("🔈 മലയാളം ശബ്ദം ഫോണിൽ ഇല്ല. ചേർക്കാൻ ഇവിടെ തൊടുക.\nMalayalam voice not installed: tap to add it.",
                        onClick = onInstallVoice)
                }
            }
            itemsIndexed(exercises, key = { _, e -> e.id }) { i, e ->
                ExerciseRow(e, e.id in done) { onOpen(i) }
            }
            item {
                Note("⚠️ വേദന കൂടിയാൽ നിർത്തുക. ഈ വ്യായാമങ്ങൾ ഡോക്ടറോടോ ഫിസിയോയോടോ ചോദിച്ച് ഉറപ്പാക്കുക.\n" +
                    "Placeholder exercises: check with a UK physio or GP before relying on them.")
            }
        }
        if (allDone) BigButton("📤 വീട്ടുകാരെ അറിയിക്കാം", onShare)
        else BigButton("▶  തുടങ്ങാം", onStart)
    }
}

@Composable
private fun ExerciseRow(e: Exercise, isDone: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val label = "${e.nameMl}. ${if (isDone) "ചെയ്തു" else "ചെയ്തിട്ടില്ല"}"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 88.dp).clip(RoundedCornerShape(20.dp))
            .background(if (isDone) c.primaryContainer else c.surfaceContainer)
            .border(2.dp, if (isDone) c.primary else c.outlineVariant, RoundedCornerShape(20.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { contentDescription = label }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(52.dp).clip(CircleShape)
                .background(if (isDone) c.primary else c.surfaceContainer)
                .border(3.dp, if (isDone) c.primary else c.outline, CircleShape),
            contentAlignment = Alignment.Center,
        ) { if (isDone) Text("✓", style = MaterialTheme.typography.titleLarge, color = c.onPrimary) }
        Spacer(Modifier.size(14.dp))
        Column(Modifier.weight(1f)) {
            Text(e.nameMl, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            Text(e.nameEn, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }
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
                Text("‹ പട്ടിക", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.weight(1f))
            Text("${index + 1} / $total", style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
        }
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(e.nameMl, style = MaterialTheme.typography.headlineLarge, modifier = Modifier.semantics { heading() })
            Text(e.nameEn, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            // Picture slot: a photo or short clip of the exercise can replace this later.
            Box(
                Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(20.dp)).background(c.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(positionIcon(e.position), style = MaterialTheme.typography.headlineLarge)
                    Text(positionMl(e.position), style = MaterialTheme.typography.titleMedium, color = c.onSurfaceVariant)
                }
            }
            Text(e.howMl, style = MaterialTheme.typography.bodyLarge)
            Text(Ml.repsLabel(e), style = MaterialTheme.typography.titleLarge, color = c.primary)
            if (isDone) {
                Text("✓ ഇന്ന് ചെയ്തു", style = MaterialTheme.typography.titleLarge, color = c.primary)
                TextButton(onClick = onUndo, modifier = Modifier.heightIn(min = 48.dp)) {
                    Text("തെറ്റി, ചെയ്തില്ല", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        BigButton("▶  കൂടെ ചെയ്യാം", onGuided)
        SecondButton(if (isDone) "അടുത്തത് ›" else "✓  ഞാൻ ചെയ്തു", onDone)
    }
}

// ---------- Guided timer ----------

@Composable
fun GuidedScreen(e: Exercise, voice: Voice, praiseIndex: Int = 0, onFinished: () -> Unit, onStop: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val cues = remember(e.id) { GuidedSession.build(e, praiseIndex) }
    var step by remember { mutableStateOf(0) }
    var big by remember { mutableStateOf("") }
    var fraction by remember { mutableFloatStateOf(0f) }

    // Keep the screen awake while she exercises.
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    LaunchedEffect(e.id) {
        for ((i, cue) in cues.withIndex()) {
            step = i
            fraction = i / cues.size.toFloat()
            big = if (cue.countdown) "${cue.waitMs / 1000}" else cue.big
            voice.say(cue.key, cue.speech)
            if (cue.countdown) {
                var left = (cue.waitMs / 1000).toInt()
                while (left > 0) { big = "$left"; delay(1000); left-- }
            } else delay(cue.waitMs)
        }
        fraction = 1f
        onFinished()
    }

    val cue = cues[step]
    Page {
        Text(e.nameMl, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth())
        Box(Modifier.fillMaxWidth().heightIn(min = 56.dp), contentAlignment = Alignment.Center) {
            if (cue.side != null) {
                Text(cue.side, style = MaterialTheme.typography.titleLarge, color = c.onPrimaryContainer,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(c.primaryContainer).padding(10.dp))
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(
                progress = { fraction },
                modifier = Modifier.size(260.dp),
                strokeWidth = 16.dp,
                color = c.primary,
                trackColor = c.outlineVariant,
                gapSize = 0.dp,
            )
            Text(big, style = MaterialTheme.typography.displayLarge, color = c.onBackground,
                modifier = Modifier.semantics { contentDescription = cue.caption })
        }
        Text(cue.caption, style = MaterialTheme.typography.headlineMedium, color = c.primary,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        Note("വേദന കൂടിയാൽ നിർത്തുക · Stop if the pain gets worse")
        BigButton("■  നിർത്തുക", onStop, danger = true)
    }
}

// ---------- All done ----------

@Composable
fun AllDoneScreen(done: Int, total: Int, voice: Voice, week: List<Boolean?>, onShare: () -> Unit, onHome: () -> Unit) {
    val c = MaterialTheme.colorScheme
    var spoken by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!spoken) { spoken = true; voice.say("all_done", Ml.ALL_DONE) } }
    Page {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            FamilyPhotoOrLamp()
            Spacer(Modifier.height(12.dp))
            Text("നന്നായി ചെയ്തു!", style = MaterialTheme.typography.headlineLarge, textAlign = TextAlign.Center)
            Text("ഇന്നത്തെ എല്ലാ വ്യായാമങ്ങളും കഴിഞ്ഞു", style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center)
            Text("All $done of $total exercises done today", style = MaterialTheme.typography.bodyMedium,
                color = c.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            WeekLamps(week)
        }
        Button(
            onClick = onShare,
            modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = c.secondary, contentColor = c.onSecondary),
        ) { Text("📤  വീട്ടുകാരെ അറിയിക്കാം", style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center) }
        SecondButton("ആദ്യ പേജിലേക്ക്", onHome)
    }
}

// ---------- small joys ----------

private val DAYS_ML = listOf("തി", "ചൊ", "ബു", "വ്യാ", "വെ", "ശ", "ഞാ")

/** A row of seven oil lamps for this week. A lamp is lit on each day she finished everything. */
@Composable
fun WeekLamps(week: List<Boolean?>) {
    val c = MaterialTheme.colorScheme
    val lit = week.count { it == true }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(c.surfaceContainer)
            .border(2.dp, c.outlineVariant, RoundedCornerShape(18.dp)).padding(12.dp)
            .semantics(mergeDescendants = true) { contentDescription = "ഈ ആഴ്ച $lit ദിവസം" },
    ) {
        Text("ഈ ആഴ്ച · $lit ദിവസം 🪔", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            week.forEachIndexed { i, state ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🪔", style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.alpha(if (state == true) 1f else 0.22f))
                    Text(DAYS_ML[i], style = MaterialTheme.typography.labelMedium,
                        color = if (state == null) c.outline else c.onSurfaceVariant)
                }
            }
        }
    }
}

/** Shows assets/family.jpg if a family member adds one; otherwise a big lit lamp. */
@Composable
fun FamilyPhotoOrLamp() {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val photo = remember {
        runCatching { ctx.assets.open("family.jpg").use { android.graphics.BitmapFactory.decodeStream(it) } }
            .getOrNull()?.asImageBitmap()
    }
    if (photo != null) {
        androidx.compose.foundation.Image(
            photo, contentDescription = "കുടുംബം",
            modifier = Modifier.size(200.dp).clip(RoundedCornerShape(28.dp)),
            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
        )
    } else Text("🪔", style = MaterialTheme.typography.displayLarge)
}
