package app.phosphor.tracker.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phosphor.tracker.data.CustomReminderEntity
import app.phosphor.tracker.data.InjectionEntity
import app.phosphor.tracker.notif.NotificationScheduler.toRule
import app.phosphor.tracker.pk.EsterType
import app.phosphor.tracker.pk.ReminderEngine
import app.phosphor.tracker.pk.ReminderRuleType
import app.phosphor.tracker.pk.ScheduleEngine
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

/**
 * Simplified, calm, uncluttered 3-tab schedule screen (Site Map completely removed!):
 * LOG (with real Save/Open backup file pickers + visible editable notes) | CALENDAR | REMINDERS
 */
@Composable
fun ScheduleScreen(
    state: PhosphorUiState,
    vm: PhosphorViewModel,
    initialSubTab: Int = 0,
    onEditInjection: (InjectionEntity) -> Unit,
    onNewInjection: (Long) -> Unit
) {
    var subTab by remember(initialSubTab) { mutableIntStateOf(initialSubTab.coerceIn(0, 2)) }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        SegmentedBar(
            options = listOf("LOG", "CALENDAR", "REMINDERS"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
            compact = false,
            fillEqual = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(14.dp))
        when (subTab) {
            0 -> LogSubTab(state, vm, onEditInjection, onNewInjection)
            1 -> CalendarSubTab(state, onNewInjection)
            else -> RemindersSubTab(state, vm)
        }
    }
}

@Composable
private fun LogSubTab(
    state: PhosphorUiState,
    vm: PhosphorViewModel,
    onEditInjection: (InjectionEntity) -> Unit,
    onNewInjection: (Long) -> Unit
) {
    val p = LocalPhosphorPalette.current
    val ctx = LocalContext.current
    val scroll = rememberScrollState()

    // Real Android file pickers so editing/sharing JSON or CSV files takes 1 tap!
    val saveJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            vm.exportBackup(null) { content ->
                runCatching {
                    ctx.contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }
                    vm.flashBanner("Saved backup file")
                }.onFailure { vm.flashBanner("Could not save file") }
            }
        }
    }
    val openJsonLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val txt = runCatching {
                ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText()
            }.getOrNull()
            if (!txt.isNullOrBlank()) {
                vm.importBackup(txt, null) { _, msg -> vm.flashBanner(msg) }
            } else vm.flashBanner("Empty or unreadable file")
        }
    }

    val logged = state.injections.filter { it.status == "LOGGED" }.sortedBy { it.timestampMs }
    val gaps = logged.zipWithNext { a, b -> (b.timestampMs - a.timestampMs) / 86_400_000.0 }
    val avgGap = if (gaps.isNotEmpty()) gaps.average() else 0.0
    var cycleDialogOpen by remember { mutableStateOf(false) }
    val primaryBlock = state.blocks.filter { it.isRepeating }.maxByOrNull { it.fromDay }
    val primaryEster = primaryBlock?.let { EsterType.fromNameSafe(it.esterName) }
    val cycleLabel = if (primaryBlock != null && primaryEster != null) {
        "Cycle: ${fmtCompact(primaryBlock.doseMg)}mg ${primaryEster.shortCode} every ${fmtCompact(primaryBlock.intervalDays)}d"
    } else {
        "No repeating schedule"
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Simple top actions — add shot, edit ongoing cycle, or save/open your editable JSON file
        TerminalPanel(
            title = "INJECTION LOG",
            trailing = {
                Text(
                    "${logged.size} logged${if (avgGap > 0) " · avg ${fmtCompact(avgGap)}d" else ""}",
                    color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp
                )
            }
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhosphorButton("+ ADD SHOT", onClick = { onNewInjection(System.currentTimeMillis()) }, modifier = Modifier.weight(1.2f))
                PhosphorOutlineButton("EXPORT", onClick = { saveJsonLauncher.launch("estradue_data.json") }, modifier = Modifier.weight(0.75f))
                PhosphorOutlineButton("IMPORT", onClick = { openJsonLauncher.launch(arrayOf("application/json", "text/*")) }, modifier = Modifier.weight(0.75f))
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .border(1.dp, p.border, RoundedCornerShape(2.dp))
                    .background(p.bgInput)
                    .clickable { cycleDialogOpen = true }
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    cycleLabel,
                    color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp
                )
                Text(if (primaryBlock == null) "SET UP" else "CHANGE", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
            }
        }

        // Clean hairline-divided log rows (NO cluttered boxes inside boxes!)
        TerminalPanel(title = "HISTORY", contentPadding = 0.dp) {
            if (state.injections.isEmpty()) {
                Text(
                    "No shots logged yet. Tap + ADD SHOT or IMPORT a backup file.",
                    color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 11.sp,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                val sorted = state.injections.sortedByDescending { it.timestampMs }
                sorted.forEachIndexed { idx, item ->
                    val ester = EsterType.fromNameSafe(item.esterName)
                    val dt = Instant.ofEpochMilli(item.timestampMs).atZone(ZoneId.systemDefault()).toLocalDateTime()
                    val isSkip = item.status == "SKIPPED"
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEditInjection(item) }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            Modifier
                                .padding(top = 5.dp)
                                .size(7.dp)
                                .background(if (isSkip) p.danger else Color(ester.markerColorHex))
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    dt.format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy")),
                                    color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        if (isSkip) "SKIPPED" else "${fmtCompact(item.doseMg)}mg ${ester.shortCode}",
                                        color = if (isSkip) p.danger else p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.5.sp
                                    )
                                    Text("EDIT", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                                }
                            }
                            if (item.isOneOffOverride || item.overrideNextIntervalDays != null) {
                                val parts = buildList {
                                    if (item.isOneOffOverride) add("1-off ${ester.shortCode}")
                                    item.overrideNextIntervalDays?.let { add("next shot gap: ${fmtCompact(it)}d") }
                                }
                                Text(
                                    parts.joinToString(" · "),
                                    color = p.warn, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp
                                )
                            }
                            if (item.notes.isNotBlank()) {
                                Text(
                                    item.notes,
                                    color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 14.sp
                                )
                            } else {
                                Text("tap to edit date, compound, or add a note", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                            }
                        }
                    }
                    if (idx < sorted.lastIndex) HorizontalDivider(color = p.border)
                }
            }
        }

        // Next few upcoming projected doses (includes due/overdue!)
        val lastLoggedMs = logged.lastOrNull()?.timestampMs ?: Long.MIN_VALUE
        val upcoming = state.timeline?.allEvents?.filter { it.isProjected && !it.isSkipped && it.timestampMs > lastLoggedMs + 3_600_000L }?.take(4).orEmpty()
        if (upcoming.isNotEmpty()) {
            TerminalPanel(title = "UPCOMING", contentPadding = 0.dp) {
                upcoming.forEachIndexed { idx, ev ->
                    val d = ScheduleEngine.localDateOf(ev.timestampMs).format(DateTimeFormatter.ofPattern("EEE dd MMM"))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onNewInjection(ev.timestampMs) }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("$d · ${fmtCompact(ev.doseMg)}mg ${ev.ester.shortCode}", color = p.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
                            Text("planned", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("EDIT", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                            Text(
                                "LOG",
                                color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.sp,
                                modifier = Modifier
                                    .border(1.dp, p.borderBright, RoundedCornerShape(2.dp))
                                    .clickable {
                                        vm.logInjection(
                                            InjectionEntity(
                                                timestampMs = ev.timestampMs,
                                                esterName = ev.ester.name,
                                                doseMg = ev.doseMg,
                                                route = ev.ester.route,
                                                siteId = state.suggestedSite.id,
                                                status = "LOGGED",
                                                reanchorFromHere = true,
                                                notes = ""
                                            )
                                        )
                                    }
                                    .padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }
                    if (idx < upcoming.lastIndex) HorizontalDivider(color = p.border)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (cycleDialogOpen) {
        var cEster by remember { mutableStateOf(primaryEster) }
        var cDose by remember { mutableStateOf(primaryBlock?.doseMg?.let(::fmtCompact).orEmpty()) }
        var cInt by remember { mutableStateOf(primaryBlock?.intervalDays?.let(::fmtCompact).orEmpty()) }
        val dose = cDose.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.01 }
        val interval = cInt.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.25 }
        AlertDialog(
            onDismissRequest = { cycleDialogOpen = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text(if (primaryBlock == null) "SET UP YOUR SCHEDULE" else "CHANGE ONGOING CYCLE", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChipFlowRow {
                        listOf(EsterType.EV_IM, EsterType.EEN_IM, EsterType.EC_IM, EsterType.EUN_IM).forEach { e ->
                            SquareToggleChip(e.shortCode, cEster == e, {
                                cEster = e
                            })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhosphorField(cDose, { cDose = it }, "DOSE (MG)", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                        PhosphorField(cInt, { cInt = it }, "EVERY (DAYS)", keyboardType = KeyboardType.Decimal, modifier = Modifier.weight(1f))
                    }
                    ChipFlowRow {
                        listOf("3.5", "4", "5", "7", "10", "14").forEach { d ->
                            SquareToggleChip("${d}d", cInt == d, { cInt = d })
                        }
                    }
                }
            },
            confirmButton = {
                PhosphorButton("SAVE", onClick = {
                    val ester = cEster ?: return@PhosphorButton
                    if (dose == null || interval == null) return@PhosphorButton
                    vm.updatePrimaryCycle(ester, dose, interval)
                    cycleDialogOpen = false
                }, enabled = cEster != null && dose != null && interval != null)
            },
            dismissButton = { PhosphorOutlineButton("CANCEL", onClick = { cycleDialogOpen = false }) }
        )
    }
}

@Composable
private fun CalendarSubTab(
    state: PhosphorUiState,
    onNewInjection: (Long) -> Unit
) {
    val p = LocalPhosphorPalette.current
    val scroll = rememberScrollState()
    var month by remember { mutableStateOf(YearMonth.now()) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }

    val allEventsByDate = remember(state.timeline) {
        state.timeline?.allEvents.orEmpty().groupBy { ScheduleEngine.localDateOf(it.timestampMs) }
    }
    val peakDates = remember(state.simulation, state.startMs) {
        state.simulation?.peaks.orEmpty()
            .map { ScheduleEngine.localDateOf(ScheduleEngine.timestampOfDay(it.dayOffset, state.startMs)) }.toSet()
    }
    val troughDates = remember(state.simulation, state.startMs) {
        state.simulation?.troughs.orEmpty()
            .map { ScheduleEngine.localDateOf(ScheduleEngine.timestampOfDay(it.dayOffset, state.startMs)) }.toSet()
    }
    val labDates = remember(state.labs) {
        state.labs.map { ScheduleEngine.localDateOf(it.timestampMs) }.toSet()
    }

    val firstDay = month.atDay(1)
    val leadEmpty = firstDay.dayOfWeek.value - 1
    val daysInMonth = month.lengthOfMonth()

    Column(modifier = Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TerminalPanel(
            title = month.format(DateTimeFormatter.ofPattern("MMMM yyyy")),
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("◀", color = p.textPrimary, modifier = Modifier.border(1.dp, p.border).clickable { month = month.minusMonths(1) }.padding(horizontal = 8.dp, vertical = 4.dp))
                    Text("▶", color = p.textPrimary, modifier = Modifier.border(1.dp, p.border).clickable { month = month.plusMonths(1) }.padding(horizontal = 8.dp, vertical = 4.dp))
                }
            },
            contentPadding = 12.dp
        ) {
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                    Text(d, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(6.dp))
            val totalCells = ((leadEmpty + daysInMonth + 6) / 7) * 7
            for (row in 0 until (totalCells / 7)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (col in 0..6) {
                        val idx = row * 7 + col - leadEmpty + 1
                        if (idx !in 1..daysInMonth) {
                            Spacer(Modifier.weight(1f).height(44.dp))
                        } else {
                            val d = month.atDay(idx)
                            val evs = allEventsByDate[d].orEmpty()
                            val hasRem = state.reminders.any { ReminderEngine.occursOnDate(it.toRule(), d, state.shotDates) }
                            val isSel = d == selectedDate
                            val isToday = d == LocalDate.now()

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .padding(vertical = 2.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(when { isSel -> p.accentMuted; evs.any { !it.isSkipped } -> p.accentMuted.copy(alpha = 0.45f); else -> Color.Transparent })
                                    .border(1.dp, when { isSel -> p.accent; isToday -> p.textPrimary.copy(alpha = 0.7f); else -> p.border.copy(alpha = 0.5f) }, RoundedCornerShape(2.dp))
                                    .clickable { selectedDate = d }
                                    .padding(2.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("$idx", color = if (isSel || isToday) p.textPrimary else p.textSecondary, fontFamily = FontFamily.Monospace, fontWeight = if (evs.isNotEmpty() || isToday) FontWeight.Bold else FontWeight.Normal, fontSize = 10.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (evs.isNotEmpty()) Box(Modifier.size(5.dp).background(if (evs.any { it.isSkipped }) p.danger else Color(evs.first().ester.markerColorHex)))
                                    if (d in peakDates) Text("▲", color = p.accent, fontSize = 6.sp)
                                    if (d in troughDates) Text("▼", color = p.warn, fontSize = 6.sp)
                                    if (d in labDates) Box(Modifier.size(4.5.dp).background(p.info))
                                    if (hasRem) Box(Modifier.size(4.dp).background(Color(0xFFFF79B0)))
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            ChipFlowRow(horizontalGap = 10.dp) {
                LegendDot(p.accent, "SHOT / ▲PEAK")
                LegendDot(p.warn, "▼TROUGH")
                LegendDot(p.info, "LAB")
                LegendDot(Color(0xFFFF79B0), "REMINDER")
            }
        }

        TerminalPanel(
            title = selectedDate.format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy")),
            trailing = {
                PhosphorOutlineButton("+ ADD", onClick = {
                    onNewInjection(selectedDate.atTime(state.prefs.defaultHour, state.prefs.defaultMinute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli())
                })
            }
        ) {
            val evs = allEventsByDate[selectedDate].orEmpty()
            val rems = state.reminders.filter { ReminderEngine.occursOnDate(it.toRule(), selectedDate, state.shotDates) }
            val notes = state.journal.filter { it.dateIso == selectedDate.toString() }
            if (evs.isEmpty() && rems.isEmpty() && notes.isEmpty() && selectedDate !in peakDates && selectedDate !in troughDates) {
                Text("Nothing on this day.", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    evs.forEach { ev ->
                        Text(
                            "${if (ev.isProjected) "Planned" else "Logged"}: ${fmtCompact(ev.doseMg)}mg ${ev.ester.shortCode} (${ev.ester.route})${ev.label?.let { " — $it" } ?: ""}",
                            color = if (ev.isSkipped) p.danger else Color(ev.ester.markerColorHex),
                            fontFamily = FontFamily.Monospace, fontSize = 10.5.sp
                        )
                    }
                    if (selectedDate in peakDates) Text("▲ Peak window", color = p.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    if (selectedDate in troughDates) Text("▼ Trough window", color = p.warn, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    rems.forEach { r ->
                        Text("Reminder: ${r.title} (${String.format("%02d:%02d", r.hour, r.minute)})", color = Color(0xFFFF79B0), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                    notes.forEach { n ->
                        if (n.notes.isNotBlank()) Text("Note: ${n.notes}", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val p = LocalPhosphorPalette.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(6.dp).background(color))
        Text(label, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp)
    }
}

/** Clean, calm, uncluttered Reminders tab — flat hairline-divided rows, NO box-in-a-box oddness! */
@Composable
private fun RemindersSubTab(
    state: PhosphorUiState,
    vm: PhosphorViewModel
) {
    val p = LocalPhosphorPalette.current
    val scroll = rememberScrollState()
    var editorOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<CustomReminderEntity?>(null) }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TerminalPanel(
            title = "REMINDERS (${state.reminders.size})",
            trailing = {
                PhosphorButton("+ NEW", onClick = { editing = null; editorOpen = true })
            },
            contentPadding = 0.dp
        ) {
            if (state.reminders.isEmpty()) {
                Text(
                    "Add a reminder for anything — monthly, specific dates, weekly, every N days, or relative to shot day. You can attach notes to each one.",
                    color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, lineHeight = 15.sp,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                state.reminders.forEachIndexed { idx, r ->
                    val rule = r.toRule()
                    val nextTs = ReminderEngine.nextTriggerAfter(rule, state.nowMs - 60_000L, upcomingShotDates = state.shotDates)
                    val nextStr = nextTs?.let {
                        val d = ScheduleEngine.localDateOf(it)
                        val diff = ChronoUnit.DAYS.between(LocalDate.now(), d)
                        "${d.format(DateTimeFormatter.ofPattern("dd MMM"))} (${if (diff <= 0) "today" else "${diff}d"})"
                    } ?: "paused"

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editing = r; editorOpen = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(r.title, color = if (r.isEnabled) p.textPrimary else p.textMuted, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(
                                "${ReminderEngine.summarizeRule(rule)} · next $nextStr",
                                color = if (r.isEnabled) p.accent else p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp
                            )
                            if (r.note.isNotBlank()) {
                                Text(r.note, color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp, lineHeight = 14.sp)
                            }
                        }
                        Switch(
                            checked = r.isEnabled,
                            onCheckedChange = { on -> vm.upsertReminder(r.copy(isEnabled = on)) },
                            colors = SwitchDefaults.colors(checkedThumbColor = p.onAccent, checkedTrackColor = p.accent)
                        )
                    }
                    if (idx < state.reminders.lastIndex) HorizontalDivider(color = p.border)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (editorOpen) {
        ReminderEditorDialog(
            editing = editing,
            onDismiss = { editorOpen = false },
            onSave = { vm.upsertReminder(it); editorOpen = false },
            onDelete = editing?.let { old -> { vm.deleteReminder(old); editorOpen = false } }
        )
    }
}

@Composable
private fun ReminderEditorDialog(
    editing: CustomReminderEntity?,
    onDismiss: () -> Unit,
    onSave: (CustomReminderEntity) -> Unit,
    onDelete: (() -> Unit)?
) {
    val p = LocalPhosphorPalette.current
    val ctx = LocalContext.current

    var title by remember { mutableStateOf(editing?.title ?: "") }
    var note by remember { mutableStateOf(editing?.note ?: "") }
    var ruleType by remember { mutableStateOf(runCatching { ReminderRuleType.valueOf(editing?.ruleType ?: "") }.getOrDefault(ReminderRuleType.MONTHLY_DAY)) }
    var hour by remember { mutableIntStateOf(editing?.hour ?: 9) }
    var minute by remember { mutableIntStateOf(editing?.minute ?: 0) }
    var startDate by remember { mutableStateOf(runCatching { LocalDate.parse(editing?.startDateIso ?: "") }.getOrElse { LocalDate.now() }) }
    var intervalDaysTxt by remember { mutableStateOf((editing?.intervalDays ?: 30).toString()) }
    var monthDayTxt by remember { mutableStateOf((editing?.monthDay ?: LocalDate.now().dayOfMonth).toString()) }
    var weekdays by remember { mutableStateOf(ReminderEngine.parseWeekdays(editing?.weekdaysCsv ?: "1").ifEmpty { setOf(1) }) }
    var nthWeek by remember { mutableIntStateOf(editing?.nthWeek ?: 1) }
    var nthWeekday by remember { mutableIntStateOf(editing?.nthWeekday ?: 7) }
    var specificDates by remember { mutableStateOf(ReminderEngine.parseSpecificDates(editing?.specificDatesCsv ?: "")) }
    var relativeOffsetTxt by remember { mutableStateOf((editing?.relativeOffsetDays ?: -1).toString()) }
    var isDiscreet by remember { mutableStateOf(editing?.isDiscreet ?: false) }
    var ruleMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.bgPanel.copy(alpha = 0.98f),
        title = {
            Text(
                if (editing == null) "NEW REMINDER" else "EDIT REMINDER",
                color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PhosphorField(title, { title = it }, "TITLE", modifier = Modifier.fillMaxWidth())
                PhosphorField(note, { note = it }, "RELATED NOTE (OPTIONAL)", singleLine = false, modifier = Modifier.fillMaxWidth())
                Box {
                    PhosphorOutlineButton("REPEAT: ${ruleType.label} ▾", onClick = { ruleMenuOpen = true }, modifier = Modifier.fillMaxWidth())
                    DropdownMenu(expanded = ruleMenuOpen, onDismissRequest = { ruleMenuOpen = false }, containerColor = p.bgElevated.copy(alpha = 0.99f)) {
                        ReminderRuleType.entries.forEach { rt ->
                            DropdownMenuItem(
                                text = { Text(rt.label, fontFamily = FontFamily.Monospace, color = if (rt == ruleType) p.accent else p.textPrimary, fontSize = 11.5.sp) },
                                onClick = { ruleType = rt; ruleMenuOpen = false }
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhosphorOutlineButton(String.format("TIME %02d:%02d", hour, minute), onClick = {
                        TimePickerDialog(ctx, { _, h, m -> hour = h; minute = m }, hour, minute, true).show()
                    }, modifier = Modifier.weight(1f))
                    if (ruleType != ReminderRuleType.SPECIFIC_DATES && ruleType != ReminderRuleType.RELATIVE_TO_SHOT) {
                        PhosphorOutlineButton("$startDate", onClick = {
                            DatePickerDialog(ctx, { _, y, m, d -> startDate = LocalDate.of(y, m + 1, d) },
                                startDate.year, startDate.monthValue - 1, startDate.dayOfMonth).show()
                        }, modifier = Modifier.weight(1f))
                    }
                }

                when (ruleType) {
                    ReminderRuleType.EVERY_N_DAYS -> PhosphorField(intervalDaysTxt, { intervalDaysTxt = it }, "EVERY N DAYS", modifier = Modifier.fillMaxWidth(), keyboardType = KeyboardType.Number)
                    ReminderRuleType.MONTHLY_DAY -> PhosphorField(monthDayTxt, { monthDayTxt = it }, "DAY OF MONTH (1–31)", modifier = Modifier.fillMaxWidth(), keyboardType = KeyboardType.Number)
                    ReminderRuleType.WEEKLY -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { idx, lbl ->
                                val iso = idx + 1
                                SquareToggleChip(lbl, iso in weekdays, { weekdays = if (iso in weekdays) weekdays - iso else weekdays + iso })
                            }
                        }
                    }
                    ReminderRuleType.MONTHLY_NTH_WEEKDAY -> {
                        ChipFlowRow {
                            listOf(1 to "1st", 2 to "2nd", 3 to "3rd", 4 to "4th", -1 to "Last").forEach { (w, lbl) ->
                                SquareToggleChip(lbl, nthWeek == w, { nthWeek = w })
                            }
                        }
                        ChipFlowRow {
                            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEachIndexed { idx, lbl ->
                                SquareToggleChip(lbl, nthWeekday == idx + 1, { nthWeekday = idx + 1 })
                            }
                        }
                    }
                    ReminderRuleType.SPECIFIC_DATES -> {
                        PhosphorOutlineButton("+ PICK DATE", onClick = {
                            val now = LocalDate.now()
                            DatePickerDialog(ctx, { _, y, m, d ->
                                specificDates = (specificDates + LocalDate.of(y, m + 1, d)).distinct().sorted()
                            }, now.year, now.monthValue - 1, now.dayOfMonth).show()
                        }, modifier = Modifier.fillMaxWidth())
                        ChipFlowRow {
                            specificDates.forEach { d ->
                                SquareToggleChip("$d ×", true, { specificDates = specificDates - d }, accentOverride = p.info)
                            }
                        }
                    }
                    ReminderRuleType.RELATIVE_TO_SHOT -> {
                        PhosphorField(relativeOffsetTxt, { relativeOffsetTxt = it }, "DAYS FROM SHOT (-1 = BEFORE)", modifier = Modifier.fillMaxWidth(), keyboardType = KeyboardType.Number)
                    }
                    else -> {}
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Hide title on lock screen", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                    Switch(checked = isDiscreet, onCheckedChange = { isDiscreet = it }, colors = SwitchDefaults.colors(checkedThumbColor = p.onAccent, checkedTrackColor = p.warn))
                }
            }
        },
        confirmButton = {
            PhosphorButton("SAVE", onClick = {
                onSave(
                    CustomReminderEntity(
                        id = editing?.id ?: 0L,
                        title = title.trim().ifBlank { "Reminder" },
                        note = note.trim(),
                        category = editing?.category ?: "GENERAL",
                        ruleType = ruleType.name,
                        hour = hour,
                        minute = minute,
                        startDateIso = startDate.toString(),
                        intervalDays = (intervalDaysTxt.toIntOrNull() ?: 30).coerceAtLeast(1),
                        weekdaysCsv = weekdays.sorted().ifEmpty { listOf(1) }.joinToString(","),
                        monthDay = (monthDayTxt.toIntOrNull() ?: 1).coerceIn(1, 31),
                        nthWeek = nthWeek,
                        nthWeekday = nthWeekday,
                        specificDatesCsv = specificDates.joinToString(","),
                        relativeOffsetDays = relativeOffsetTxt.toIntOrNull() ?: -1,
                        isEnabled = editing?.isEnabled ?: true,
                        isDiscreet = isDiscreet,
                        lastCompletedDateIso = editing?.lastCompletedDateIso
                    )
                )
            })
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (onDelete != null) PhosphorOutlineButton("DEL", onClick = onDelete, accentColor = p.danger)
                PhosphorOutlineButton("CANCEL", onClick = onDismiss)
            }
        }
    )
}
