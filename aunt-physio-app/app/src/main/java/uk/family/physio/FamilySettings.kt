@file:OptIn(ExperimentalMaterial3Api::class)

package uk.family.physio

import android.Manifest
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

// Family settings: English, normal sizes, for the family (not for her).
// One list screen leading to five sub-screens. System Back goes up one level, then closes.

private enum class FamilyPage(val title: String, val summary: String) {
    MENU("Family settings", ""),
    PLAN("Her plan", "Choose exercises, their order, level and numbers"),
    VIDEOS("Videos", "Add a video from the phone or a web link for each exercise"),
    REMINDERS("Reminders & contacts", "Reminder times, WhatsApp and call numbers"),
    REPORT("Report for the doctor", "A summary of recent weeks to share with a GP or physio"),
    VOICE("Voice", "Malayalam voice and recorded clips"),
}

@Composable
fun FamilySettingsScreen(services: AppServices, onClose: () -> Unit) {
    var pageName by rememberSaveable { mutableStateOf(FamilyPage.MENU.name) }
    val page = FamilyPage.entries.firstOrNull { it.name == pageName } ?: FamilyPage.MENU
    val snackbar = remember { SnackbarHostState() }
    val toMenu: () -> Unit = { pageName = FamilyPage.MENU.name }

    when (page) {
        FamilyPage.MENU -> SettingsPage(page.title, snackbar, onBack = onClose, backLabel = "Close family settings") {
            Text(
                "These settings are for the family. Changes apply straight away on her screens.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            FamilyPage.entries.filter { it != FamilyPage.MENU }.forEach { p ->
                ListItem(
                    headlineContent = { Text(p.title) },
                    supportingContent = { Text(p.summary) },
                    trailingContent = { Text("›", style = MaterialTheme.typography.titleLarge) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clickable { pageName = p.name },
                )
                HorizontalDivider()
            }
            Spacer(Modifier.size(16.dp))
            OutlinedButton(
                onClick = onClose,
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = 48.dp),
            ) { Text("Close") }
        }
        FamilyPage.PLAN -> PlanPage(services, snackbar, toMenu)
        FamilyPage.VIDEOS -> VideosPage(services, snackbar, toMenu)
        FamilyPage.REMINDERS -> RemindersPage(services, snackbar, toMenu)
        FamilyPage.REPORT -> ReportPage(services, snackbar, toMenu)
        FamilyPage.VOICE -> VoicePage(services, snackbar, toMenu)
    }
}

/** Shared frame: top bar with a back button, snackbar, scrolling column. Handles system Back. */
@Composable
private fun SettingsPage(
    title: String,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    backLabel: String = "Back",
    bottomBar: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_back), contentDescription = backLabel)
                    }
                },
            )
        },
        bottomBar = bottomBar,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
            content = content,
        )
    }
}

// ---------------------------------------------------------------- Her plan

private fun baseDose(lib: LibraryExercise, level: Level): Dose =
    lib.levels[level] ?: lib.levels[Level.NORMAL] ?: lib.levels.values.firstOrNull()
    ?: Dose(reps = 10, holdSec = 0, sides = false, repSec = 4)

private fun levelLabel(l: Level) = when (l) {
    Level.EASY -> "Easy"
    Level.NORMAL -> "Normal"
    Level.HARDER -> "Harder"
}

private fun doseText(d: Dose): String {
    val reps = if (d.sides) "${d.reps} each side" else "${d.reps} times"
    return if (d.holdSec > 0) "$reps, hold ${d.holdSec} s" else reps
}

/** The saved plan in order, plus any library exercise it doesn't mention yet (switched off). */
private fun mergedPlan(services: AppServices): List<PlanEntry> {
    val lib = services.plan.library()
    val ids = lib.map { it.id }.toSet()
    val saved = services.plan.plan().filter { it.id in ids }.distinctBy { it.id }
    val missing = lib.filter { l -> saved.none { it.id == l.id } }
        .map { PlanEntry(it.id, enabled = false, level = Level.NORMAL) }
    return saved + missing
}

@Composable
private fun PlanPage(services: AppServices, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val library = remember { services.plan.library().associateBy { it.id } }
    var plan by remember { mutableStateOf(mergedPlan(services)) }
    val scope = rememberCoroutineScope()

    fun update(newPlan: List<PlanEntry>) {
        plan = newPlan
        try {
            services.plan.savePlan(newPlan)
        } catch (e: Exception) {
            scope.launch { snackbar.showSnackbar("Could not save the plan.") }
        }
    }
    fun replace(i: Int, e: PlanEntry) = update(plan.toMutableList().also { it[i] = e })
    fun move(i: Int, by: Int) {
        val j = i + by
        if (j !in plan.indices) return
        update(plan.toMutableList().also { val t = it[i]; it[i] = it[j]; it[j] = t })
    }

    SettingsPage("Her plan", snackbar, onBack) {
        val on = plan.count { it.enabled }
        Text(
            "$on exercise${if (on == 1) "" else "s"} switched on. She sees them in this order. " +
                "Changes are saved straight away.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
        plan.forEachIndexed { i, entry ->
            val lib = library[entry.id] ?: return@forEachIndexed
            PlanCard(
                lib = lib, entry = entry, index = i, count = plan.size,
                onChange = { replace(i, it) },
                onMove = { move(i, it) },
            )
        }
    }
}

@Composable
private fun PlanCard(
    lib: LibraryExercise,
    entry: PlanEntry,
    index: Int,
    count: Int,
    onChange: (PlanEntry) -> Unit,
    onMove: (Int) -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (entry.enabled) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${index + 1}. ${lib.nameEn}", style = MaterialTheme.typography.titleMedium)
                    Text(lib.nameMl, style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(lib.position.replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(
                    checked = entry.enabled,
                    onCheckedChange = { onChange(entry.copy(enabled = it)) },
                )
            }
            if (lib.placeholder) {
                AssistChip(
                    onClick = {},
                    label = { Text("Placeholder - check with a physio") },
                )
            }
            if (entry.enabled) {
                Text("Level", style = MaterialTheme.typography.labelLarge)
                val levels = Level.entries
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    levels.forEachIndexed { li, l ->
                        SegmentedButton(
                            selected = entry.level == l,
                            onClick = { onChange(entry.copy(level = l, custom = null)) },
                            shape = SegmentedButtonDefaults.itemShape(index = li, count = levels.size),
                            modifier = Modifier.heightIn(min = 48.dp),
                            label = { Text(levelLabel(l)) },
                        )
                    }
                }
                val base = baseDose(lib, entry.level)
                val dose = entry.custom ?: base
                Text(
                    if (entry.custom == null) "${levelLabel(entry.level)} level: ${doseText(base)}"
                    else "Custom: ${doseText(dose)} (level would be ${doseText(base)})",
                    style = MaterialTheme.typography.bodyMedium,
                )
                fun setCustom(d: Dose) = onChange(entry.copy(custom = if (d == base) null else d))
                Stepper("Repetitions", dose.reps, 1, 30) { setCustom(dose.copy(reps = it)) }
                Stepper("Hold (seconds)", dose.holdSec, 0, 60) { setCustom(dose.copy(holdSec = it)) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Do each side (left and right)", Modifier.weight(1f))
                    Switch(checked = dose.sides, onCheckedChange = { setCustom(dose.copy(sides = it)) })
                }
                if (entry.custom != null) {
                    TextButton(
                        onClick = { onChange(entry.copy(custom = null)) },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Reset to the level's numbers") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onMove(-1) }, enabled = index > 0,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("↑ Move up") }
                OutlinedButton(
                    onClick = { onMove(1) }, enabled = index < count - 1,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("↓ Move down") }
            }
        }
    }
}

@Composable
private fun Stepper(label: String, value: Int, min: Int, max: Int, onValue: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        OutlinedButton(
            onClick = { onValue((value - 1).coerceAtLeast(min)) },
            enabled = value > min,
            modifier = Modifier.size(width = 56.dp, height = 48.dp),
        ) { Text("−") }
        Text(
            "$value",
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 48.dp),
        )
        OutlinedButton(
            onClick = { onValue((value + 1).coerceAtMost(max)) },
            enabled = value < max,
            modifier = Modifier.size(width = 56.dp, height = 48.dp),
        ) { Text("+") }
    }
}

// ---------------------------------------------------------------- Videos

@Composable
private fun VideosPage(services: AppServices, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val exercises = remember {
        val lib = services.plan.library().associateBy { it.id }
        mergedPlan(services).mapNotNull { lib[it.id] }
    }
    var refresh by remember { mutableIntStateOf(0) }
    var pickingFor by rememberSaveable { mutableStateOf<String?>(null) }
    var busyId by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        val id = pickingFor
        pickingFor = null
        if (uri != null && id != null) {
            busyId = id
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    try { services.media.importVideo(id, uri) } catch (e: Exception) { false }
                }
                busyId = null
                refresh++
                snackbar.showSnackbar(if (ok) "Video added." else "Could not copy that video. Try another file.")
            }
        }
    }

    SettingsPage("Videos", snackbar, onBack) {
        Text(
            "Pick a video from the phone (for example one her physio recorded, or one sent on WhatsApp). " +
                "The app keeps its own copy, so it works without internet. A web link opens outside the app.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
        exercises.forEach { lib ->
            key(lib.id) {
                VideoCard(
                    lib = lib,
                    hasVideo = remember(refresh) { services.media.videoFor(lib.id) != null },
                    busy = busyId == lib.id,
                    anyBusy = busyId != null,
                    initialLink = remember(refresh) { services.media.linkFor(lib.id) ?: "" },
                    onChoose = {
                        pickingFor = lib.id
                        try { picker.launch("video/*") } catch (e: ActivityNotFoundException) {
                            pickingFor = null
                            scope.launch { snackbar.showSnackbar("No app on this phone can pick videos.") }
                        }
                    },
                    onRemove = {
                        services.media.removeVideo(lib.id)
                        refresh++
                        scope.launch { snackbar.showSnackbar("Video removed.") }
                    },
                    onSaveLink = { text ->
                        val url = normaliseLink(text)
                        services.media.setLink(lib.id, url)
                        refresh++
                        scope.launch { snackbar.showSnackbar(if (url == null) "Link cleared." else "Link saved.") }
                    },
                )
            }
        }
    }
}

private fun normaliseLink(text: String): String? {
    val t = text.trim()
    if (t.isEmpty()) return null
    return if (t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)) t
    else "https://$t"
}

@Composable
private fun VideoCard(
    lib: LibraryExercise,
    hasVideo: Boolean,
    busy: Boolean,
    anyBusy: Boolean,
    initialLink: String,
    onChoose: () -> Unit,
    onRemove: () -> Unit,
    onSaveLink: (String) -> Unit,
) {
    var link by rememberSaveable(initialLink) { mutableStateOf(initialLink) }
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(lib.nameEn, style = MaterialTheme.typography.titleMedium)
            Text(lib.nameMl, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (busy) {
                    CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Copying video…")
                } else {
                    Text(if (hasVideo) "Video: attached" else "Video: none",
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = onChoose, enabled = !anyBusy,
                    modifier = Modifier.heightIn(min = 48.dp)) {
                    Text(if (hasVideo) "Replace video" else "Choose video")
                }
                if (hasVideo) {
                    OutlinedButton(onClick = onRemove, enabled = !anyBusy,
                        modifier = Modifier.heightIn(min = 48.dp)) { Text("Remove video") }
                }
            }
            OutlinedTextField(
                value = link,
                onValueChange = { link = it },
                label = { Text("Web link (optional)") },
                placeholder = { Text("https://www.nhs.uk/…") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSaveLink(link) },
                    enabled = link.trim() != initialLink,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Save link") }
                if (initialLink.isNotEmpty()) {
                    TextButton(
                        onClick = { link = ""; onSaveLink("") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Clear link") }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Reminders & contacts

private fun timeText(ctx: Context, t: LocalTime): String =
    t.format(DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(ctx)) "HH:mm" else "h:mm a", Locale.UK))

private fun digitsOnly(s: String) = s.filter { it.isDigit() }

@Composable
private fun RemindersPage(services: AppServices, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val initial = remember { services.settings.load() }
    var saved by remember { mutableStateOf(initial) }
    var times by remember { mutableStateOf(initial.reminderTimes.distinct().sorted()) }
    var whatsApp by rememberSaveable { mutableStateOf(initial.whatsAppNumber ?: "") }
    var call by rememberSaveable { mutableStateOf(initial.callNumber ?: "") }
    var askDiscard by remember { mutableStateOf(false) }
    var notifyRefresh by remember { mutableIntStateOf(0) }
    // Re-check the notification permission when the family comes back from the phone's Settings.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, ev -> if (ev == Lifecycle.Event.ON_RESUME) notifyRefresh++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    fun current(): FamilySettings {
        var wa = digitsOnly(whatsApp)
        if (wa.startsWith("00")) wa = wa.drop(2)
        val c = call.trim().filter { it.isDigit() || it == '+' }
        return FamilySettings(
            reminderTimes = times.distinct().sorted(),
            whatsAppNumber = wa.ifEmpty { null },
            callNumber = c.ifEmpty { null },
        )
    }
    val dirty = current() != saved
    val waError = digitsOnly(whatsApp).let { it.isNotEmpty() && it.startsWith("0") && !it.startsWith("00") }

    fun save(): Boolean {
        if (waError) {
            scope.launch { snackbar.showSnackbar("WhatsApp number must start with the country code (44 for UK, 91 for India).") }
            return false
        }
        val s = current()
        return try {
            services.settings.save(s)
            saved = s
            times = s.reminderTimes
            Reminders.scheduleAll(ctx)
            scope.launch { snackbar.showSnackbar("Saved.") }
            true
        } catch (e: Exception) {
            scope.launch { snackbar.showSnackbar("Could not save. Please try again.") }
            false
        }
    }

    fun pickTime(start: LocalTime, onPicked: (LocalTime) -> Unit) {
        TimePickerDialog(
            ctx,
            { _, h, m -> onPicked(LocalTime.of(h, m)) },
            start.hour, start.minute, DateFormat.is24HourFormat(ctx),
        ).show()
    }

    val back: () -> Unit = {
        if (dirty) {
            askDiscard = true
        } else {
            onBack()
        }
    }

    SettingsPage(
        "Reminders & contacts", snackbar, onBack = back,
        bottomBar = {
            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                Button(
                    onClick = { save() },
                    enabled = dirty,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(if (dirty) "Save" else "Saved") }
            }
        },
    ) {
        Text("Reminder times", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
        Text(
            "The phone reminds her at these times, only if some exercises are still not done that day.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        // notifyRefresh is read so the check re-runs after the family returns from Settings.
        val notifyOk = notifyRefresh >= 0 && (Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED)
        if (!notifyOk) {
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text("Notifications are turned off for this app, so reminders will not show.",
                        color = MaterialTheme.colorScheme.onErrorContainer)
                    TextButton(
                        onClick = {
                            val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                            try { ctx.startActivity(i) } catch (e: ActivityNotFoundException) {}
                        },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Open notification settings") }
                }
            }
        }
        if (times.isEmpty()) {
            Text("No reminders set.", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }
        times.forEachIndexed { i, t ->
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 56.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        pickTime(t) { nt ->
                            times = times.toMutableList().also { it[i] = nt }.distinct().sorted()
                        }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Text(timeText(ctx, t), style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.fillMaxWidth())
                }
                OutlinedButton(
                    onClick = { times = times.filterIndexed { j, _ -> j != i } },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Remove") }
            }
        }
        if (times.size < Reminders.MAX_SLOTS) {
            FilledTonalButton(
                onClick = {
                    val start = times.lastOrNull()?.plusHours(3) ?: LocalTime.of(9, 0)
                    pickTime(start) { nt -> times = (times + nt).distinct().sorted() }
                },
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).heightIn(min = 48.dp),
            ) { Text("Add a reminder time") }
        } else {
            Text("Up to ${Reminders.MAX_SLOTS} reminder times.",
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
        }

        HorizontalDivider(Modifier.padding(vertical = 16.dp))

        Text("Contacts", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp))
        OutlinedTextField(
            value = whatsApp,
            onValueChange = { whatsApp = it },
            label = { Text("Family WhatsApp number") },
            supportingText = {
                Text(if (waError) "Start with the country code, not 0. E.g. 447700900123"
                else "Country code first, no + or spaces. E.g. 447700900123 (UK) or 919876543210 (India)")
            },
            isError = waError,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Text(
            "\"Tell the family\" opens a WhatsApp chat with this number.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        OutlinedTextField(
            value = call,
            onValueChange = { call = it },
            label = { Text("\"Call family\" phone number") },
            supportingText = { Text("The number her Call button rings, e.g. +447700900123") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }

    if (askDiscard) {
        AlertDialog(
            onDismissRequest = { askDiscard = false },
            title = { Text("Save your changes?") },
            text = { Text("You changed the reminder times or numbers but did not save them.") },
            confirmButton = {
                TextButton(onClick = { askDiscard = false; if (save()) onBack() }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { askDiscard = false; onBack() }) { Text("Discard") }
            },
        )
    }
}

// ---------------------------------------------------------------- Report for the doctor

@Composable
private fun ReportPage(services: AppServices, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val options = listOf(2, 4, 8)
    var weeks by rememberSaveable { mutableIntStateOf(4) }
    var report by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(weeks) {
        report = null
        report = withContext(Dispatchers.IO) {
            try {
                val to = LocalDate.now()
                val from = to.minusDays(weeks * 7L - 1)
                val doneByDay = generateSequence(from) { it.plusDays(1) }
                    .takeWhile { !it.isAfter(to) }
                    .associateWith { services.done.doneOn(it) }
                services.report.build(
                    from, to,
                    services.plan.todaysExercises(),
                    doneByDay,
                    services.feelings.between(from, to),
                )
            } catch (e: Exception) {
                "Could not build the report (${e.message ?: e.javaClass.simpleName})."
            }
        }
    }

    SettingsPage(
        "Report for the doctor", snackbar, onBack,
        bottomBar = {
            Row(Modifier.fillMaxWidth().padding(16.dp)) {
                Button(
                    onClick = {
                        report?.let { text ->
                            val send = Intent(Intent.ACTION_SEND)
                                .setType("text/plain")
                                .putExtra(Intent.EXTRA_SUBJECT, "Home physio report")
                                .putExtra(Intent.EXTRA_TEXT, text)
                            try {
                                ctx.startActivity(Intent.createChooser(send, "Share report"))
                            } catch (e: ActivityNotFoundException) {}
                        }
                    },
                    enabled = report != null,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text("Share") }
            }
        },
    ) {
        Text(
            "A one-page English summary for a GP or physio: days done, exercises and how she felt. " +
                "Share it by email or WhatsApp, or print it.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            options.forEachIndexed { i, w ->
                SegmentedButton(
                    selected = weeks == w,
                    onClick = { weeks = w },
                    shape = SegmentedButtonDefaults.itemShape(index = i, count = options.size),
                    modifier = Modifier.heightIn(min = 48.dp),
                    label = { Text("$w weeks") },
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        val text = report
        if (text == null) {
            Row(Modifier.fillMaxWidth().padding(24.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator()
            }
        } else {
            Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                SelectionContainer {
                    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(16.dp))
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Voice

@Composable
private fun VoicePage(services: AppServices, snackbar: SnackbarHostState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    SettingsPage("Voice", snackbar, onBack) {
        Text("Malayalam voice", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp))
        Text(
            "The app reads the counts and instructions aloud in Malayalam using the phone's voice. " +
                "If she hears nothing or an English voice, install the Malayalam voice data " +
                "(in Google's \"Speech Services\", choose Malayalam).",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Button(
            onClick = {
                val i = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)
                try { ctx.startActivity(i) } catch (e: ActivityNotFoundException) {
                    try { ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS")) }
                    catch (e2: ActivityNotFoundException) {
                        scope.launch { snackbar.showSnackbar("Open Settings › Text-to-speech on the phone.") }
                    }
                }
            },
            modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Install Malayalam voice") }
        OutlinedButton(
            onClick = { scope.launch { services.voice.say("test_voice", "${Ml.number(1)}, ${Ml.number(2)}, ${Ml.number(3)}. ${Ml.WELL_DONE}") } },
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).fillMaxWidth().heightIn(min = 48.dp),
        ) { Text("Test the voice") }

        HorizontalDivider(Modifier.padding(vertical = 16.dp))

        Text("Recorded family voice (optional)", style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp))
        Text(
            "Instead of the phone's voice, a family member can record the counts and phrases. " +
                "Each recording is an .mp3 file named after what it says, for example num_1.mp3 for \"one\", " +
                "side_left.mp3, hold.mp3, relax.mp3, well_done.mp3 and intro_<exercise>.mp3. " +
                "They are added to the app's assets/audio folder when the app is built; " +
                "see assets/audio/README.txt for the full list. Any clip that is missing uses the phone's voice.",
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
    }
}
