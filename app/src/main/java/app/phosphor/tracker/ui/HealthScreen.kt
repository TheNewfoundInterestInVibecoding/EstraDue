package app.phosphor.tracker.ui

import android.app.DatePickerDialog
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phosphor.tracker.data.JournalEntryEntity
import app.phosphor.tracker.data.LabResultEntity
import app.phosphor.tracker.data.MilestoneEntity
import app.phosphor.tracker.pk.PkEngine
import app.phosphor.tracker.pk.ScheduleEngine
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun HealthScreen(
    state: PhosphorUiState,
    vm: PhosphorViewModel
) {
    var subTab by remember { mutableIntStateOf(0) }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp)) {
        SegmentedBar(
            options = listOf("LABS", "NOTES", "MILESTONES", "SAFETY"),
            selectedIndex = subTab,
            onSelect = { subTab = it },
            compact = false,
            fillEqual = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        when (subTab) {
            0 -> LabsSubTab(state, vm)
            1 -> JournalSubTab(state, vm)
            2 -> MilestonesSubTab(state, vm)
            else -> SafetySubTab(state, vm)
        }
    }
}

@Composable
private fun LabsSubTab(state: PhosphorUiState, vm: PhosphorViewModel) {
    val p = LocalPhosphorPalette.current
    val scroll = rememberScrollState()
    var addOpen by remember { mutableStateOf(false) }

    val e2Series = remember(state.labs) {
        state.labs.filter { it.e2PgMl != null }.sortedBy { it.timestampMs }.map { it.e2PgMl!! }
    }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TerminalPanel(
            title = "BLOODWORK PANEL (${state.labs.size})",
            trailing = {
                PhosphorButton("+ LAB", onClick = { addOpen = true })
            }
        ) {
            if (e2Series.size >= 2) {
                Text("E2 TREND SPARKLINE (${state.prefs.unit.label})", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                Spacer(Modifier.height(4.dp))
                Canvas(modifier = Modifier.fillMaxWidth().height(72.dp).background(p.bgInput).border(1.dp, p.border)) {
                    val mx = max(e2Series.max(), 100.0) * 1.15
                    val mn = 0.0
                    val path = Path()
                    e2Series.forEachIndexed { idx, v ->
                        val x = 16f + (size.width - 32f) * idx / (e2Series.size - 1).coerceAtLeast(1)
                        val y = size.height - 12f - (size.height - 24f) * ((v - mn) / (mx - mn)).toFloat()
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        drawCircle(p.info, radius = 5f, center = Offset(x, y))
                    }
                    drawPath(path, color = p.info, style = Stroke(2.2f))
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhosphorOutlineButton("FIT CURVE TO LABS", onClick = { vm.fitCalibrationToLabs() }, modifier = Modifier.weight(1f))
                Text(
                    "×${String.format("%.2f", state.prefs.calibrationFactor)}",
                    color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 13.sp,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
            }
            Spacer(Modifier.height(8.dp))
            if (state.labs.isEmpty()) {
                Text("No bloodwork logged yet. Log trough E2, Total T, SHBG, prolactin, CBC, liver panels, etc. to compare real labs vs the model.", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    state.labs.forEach { lab ->
                        val dStr = ScheduleEngine.localDateOf(lab.timestampMs).format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                        val dOff = ScheduleEngine.dayOffsetOf(lab.timestampMs, state.startMs)
                        val predPg = state.timeline?.let { PkEngine.evaluateAt(dOff, it.allEvents, 1.0) } ?: 0.0
                        val prevShot = state.injections.filter { it.status == "LOGGED" && it.timestampMs <= lab.timestampMs }.maxByOrNull { it.timestampMs }
                        val hrsSince = prevShot?.let { ((lab.timestampMs - it.timestampMs) / 3_600_000.0) }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, p.border, RoundedCornerShape(2.dp))
                                .background(p.bgInput)
                                .padding(9.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("$dStr · ${lab.timingTag}", color = p.info, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                Text("DEL", color = p.danger, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, modifier = Modifier.clickable { vm.deleteLab(lab) })
                            }
                            lab.e2PgMl?.let { e2 ->
                                Text(
                                    "E2: ${state.prefs.unit.convert(e2).roundToInt()} ${state.prefs.unit.label}  (model est: ${state.prefs.unit.convert(predPg).roundToInt()})",
                                    color = p.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp
                                )
                            }
                            val extras = buildList {
                                lab.totalTNgDl?.let { add("T: ${fmtCompact(it)} ng/dL") }
                                lab.shbgNmolL?.let { add("SHBG: ${fmtCompact(it)}") }
                                lab.prolactinNgMl?.let { add("PRL: ${fmtCompact(it)}") }
                                lab.lhIU?.let { add("LH: ${fmtCompact(it)}") }
                                lab.fshIU?.let { add("FSH: ${fmtCompact(it)}") }
                                lab.hematocritPct?.let { add("HCT: ${fmtCompact(it)}%") }
                                lab.astUL?.let { add("AST: ${fmtCompact(it)}") }
                                lab.altUL?.let { add("ALT: ${fmtCompact(it)}") }
                            }
                            if (extras.isNotEmpty()) {
                                Text(extras.joinToString(" · "), color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                            }
                            hrsSince?.let {
                                Text("Drawn ~${fmtCompact(it)}h (${fmtCompact(it / 24.0)}d) post-injection", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                            }
                            if (lab.notes.isNotBlank()) Text(lab.notes, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }

    if (addOpen) {
        val ctx = LocalContext.current
        var date by remember { mutableStateOf(LocalDate.now()) }
        var timing by remember { mutableStateOf("TROUGH") }
        var e2Txt by remember { mutableStateOf("") }
        var tTxt by remember { mutableStateOf("") }
        var shbgTxt by remember { mutableStateOf("") }
        var prlTxt by remember { mutableStateOf("") }
        var lhTxt by remember { mutableStateOf("") }
        var fshTxt by remember { mutableStateOf("") }
        var hctTxt by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { addOpen = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text("LOG LAB RESULT", color = p.info, fontFamily = FontFamily.Monospace) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        PhosphorOutlineButton("DATE $date", onClick = {
                            DatePickerDialog(ctx, { _, y, m, d -> date = LocalDate.of(y, m + 1, d) }, date.year, date.monthValue - 1, date.dayOfMonth).show()
                        })
                    }
                    ChipFlowRow {
                        listOf("TROUGH", "MID", "PEAK").forEach { t ->
                            SquareToggleChip(t, timing == t, { timing = t }, accentOverride = p.info)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhosphorField(e2Txt, { e2Txt = it }, "E2 (${state.prefs.unit.label})", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                        PhosphorField(tTxt, { tTxt = it }, "TOTAL T (NG/DL)", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhosphorField(shbgTxt, { shbgTxt = it }, "SHBG", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                        PhosphorField(prlTxt, { prlTxt = it }, "PROLACTIN", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhosphorField(lhTxt, { lhTxt = it }, "LH", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                        PhosphorField(fshTxt, { fshTxt = it }, "FSH", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                        PhosphorField(hctTxt, { hctTxt = it }, "HCT %", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    }
                    PhosphorField(notes, { notes = it }, "NOTES")
                }
            },
            confirmButton = {
                PhosphorButton("SAVE", onClick = {
                    val ts = date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                    val e2Pg = e2Txt.toDoubleOrNull()?.let { state.prefs.unit.toPgMl(it) }
                    vm.upsertLab(
                        LabResultEntity(
                            timestampMs = ts,
                            e2PgMl = e2Pg,
                            totalTNgDl = tTxt.toDoubleOrNull(),
                            shbgNmolL = shbgTxt.toDoubleOrNull(),
                            prolactinNgMl = prlTxt.toDoubleOrNull(),
                            lhIU = lhTxt.toDoubleOrNull(),
                            fshIU = fshTxt.toDoubleOrNull(),
                            hematocritPct = hctTxt.toDoubleOrNull(),
                            timingTag = timing,
                            notes = notes.trim()
                        )
                    )
                    addOpen = false
                })
            },
            dismissButton = { PhosphorOutlineButton("CANCEL", onClick = { addOpen = false }) }
        )
    }
}

@Composable
private fun JournalSubTab(state: PhosphorUiState, vm: PhosphorViewModel) {
    val p = LocalPhosphorPalette.current
    val ctx = LocalContext.current
    val scroll = rememberScrollState()
    var editingId by remember { mutableStateOf(0L) }
    var noteDate by remember { mutableStateOf(LocalDate.now()) }
    var notes by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        TerminalPanel(
            title = if (editingId == 0L) "NEW NOTE" else "EDIT NOTE",
            trailing = {
                PhosphorOutlineButton(
                    text = noteDate.format(DateTimeFormatter.ofPattern("dd MMM yyyy")),
                    onClick = {
                        DatePickerDialog(
                            ctx,
                            { _, y, m, d -> noteDate = LocalDate.of(y, m + 1, d) },
                            noteDate.year, noteDate.monthValue - 1, noteDate.dayOfMonth
                        ).show()
                    }
                )
            }
        ) {
            PhosphorField(
                value = notes,
                onValueChange = { notes = it },
                label = "WRITE A NOTE",
                singleLine = false,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editingId != 0L) {
                    PhosphorOutlineButton("CANCEL", onClick = {
                        editingId = 0L
                        noteDate = LocalDate.now()
                        notes = ""
                    }, modifier = Modifier.weight(0.8f))
                }
                PhosphorButton(
                    text = if (editingId == 0L) "SAVE NOTE" else "UPDATE NOTE",
                    onClick = {
                        val trimmed = notes.trim()
                        if (trimmed.isNotEmpty()) {
                            val ts = noteDate.atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                            vm.upsertJournal(
                                JournalEntryEntity(
                                    id = editingId,
                                    dateIso = noteDate.toString(),
                                    timestampMs = ts,
                                    mood = 0, energy = 0, anxiety = 0, sleep = 0, libido = 0,
                                    tagsCsv = "",
                                    notes = trimmed
                                )
                            )
                            editingId = 0L
                            noteDate = LocalDate.now()
                            notes = ""
                        }
                    },
                    modifier = Modifier.weight(1.2f)
                )
            }
        }

        TerminalPanel(title = "NOTES (${state.journal.size})", contentPadding = 0.dp) {
            val plainNotes = state.journal.filter { it.notes.isNotBlank() }
            if (plainNotes.isEmpty()) {
                Text(
                    "No notes yet.",
                    color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                plainNotes.forEachIndexed { idx, e ->
                    val displayDate = runCatching {
                        LocalDate.parse(e.dateIso).format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy"))
                    }.getOrElse { e.dateIso }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingId = e.id
                                noteDate = runCatching { LocalDate.parse(e.dateIso) }.getOrElse { LocalDate.now() }
                                notes = e.notes
                            }
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(displayDate, color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 10.5.sp)
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("EDIT", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                                Text(
                                    "DEL",
                                    color = p.danger, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp,
                                    modifier = Modifier.clickable {
                                        if (editingId == e.id) {
                                            editingId = 0L
                                            notes = ""
                                        }
                                        vm.deleteJournal(e)
                                    }
                                )
                            }
                        }
                        Text(e.notes, color = p.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, lineHeight = 16.sp)
                    }
                    if (idx < plainNotes.lastIndex) HorizontalDivider(color = p.border)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun MilestonesSubTab(state: PhosphorUiState, vm: PhosphorViewModel) {
    val p = LocalPhosphorPalette.current
    val scroll = rememberScrollState()
    val startDate = runCatching { LocalDate.parse(state.prefs.startDateIso) }.getOrElse { LocalDate.now() }
    val today = LocalDate.now()
    var addOpen by remember { mutableStateOf(false) }

    val autoMilestones = listOf(
        0L to "Day 0 · Started HRT",
        7L to "1 Week",
        14L to "2 Weeks",
        21L to "3 Weeks",
        30L to "1 Month",
        60L to "2 Months",
        90L to "3 Months",
        180L to "6 Months",
        270L to "9 Months",
        365L to "1 Year Anniversary",
        730L to "2 Years Anniversary"
    )

    Column(modifier = Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TerminalPanel(
            title = "MILESTONES · FROM $startDate",
            trailing = { PhosphorOutlineButton("+ CUSTOM", onClick = { addOpen = true }) }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                autoMilestones.forEach { (days, label) ->
                    val d = startDate.plusDays(days)
                    val reached = !d.isAfter(today)
                    val delta = ChronoUnit.DAYS.between(today, d)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (reached) p.accent else p.border, RoundedCornerShape(2.dp))
                            .background(if (reached) p.accent.copy(alpha = 0.08f) else p.bgInput)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${if (reached) "■" else "□"} $label", color = if (reached) p.accent else p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text(d.format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy")), color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                        }
                        Text(if (reached) "REACHED" else "in ${delta}d", color = if (reached) p.accent else p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                    }
                }
                state.milestones.forEach { m ->
                    Row(
                        modifier = Modifier.fillMaxWidth().border(1.dp, p.info.copy(alpha = 0.6f)).background(p.bgInput).padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("◆ ${m.title}", color = p.info, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            Text("${m.dateIso}${if (m.note.isNotBlank()) " · ${m.note}" else ""}", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                        }
                        Text("×", color = p.danger, fontFamily = FontFamily.Monospace, modifier = Modifier.clickable { vm.deleteMilestone(m) })
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }

    if (addOpen) {
        var title by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { addOpen = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text("CUSTOM MILESTONE", color = p.info, fontFamily = FontFamily.Monospace) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhosphorField(title, { title = it }, "TITLE")
                    PhosphorField(note, { note = it }, "NOTE")
                }
            },
            confirmButton = {
                PhosphorButton("SAVE", onClick = {
                    if (title.isNotBlank()) {
                        vm.upsertMilestone(MilestoneEntity(title = title.trim(), dateIso = LocalDate.now().toString(), note = note.trim(), isReached = true))
                    }
                    addOpen = false
                })
            },
            dismissButton = { PhosphorOutlineButton("CANCEL", onClick = { addOpen = false }) }
        )
    }
}

@Composable
private fun SafetySubTab(state: PhosphorUiState, vm: PhosphorViewModel) {
    val p = LocalPhosphorPalette.current
    val scroll = rememberScrollState()
    val done = state.prefs.checklistDoneCsv.split(",").filter { it.isNotBlank() }.toSet()

    val steps = listOf(
        "wash" to "Wash hands thoroughly with soap and warm water",
        "inspect" to "Inspect vial: clear oil, no cloudiness, particles, or rubber coring",
        "swab_vial" to "Swab rubber stopper with fresh alcohol pad & let air-dry",
        "draw_air" to "Draw air equal to target volume into sterile syringe",
        "draw_dose" to "Inject air into vial, invert, slowly draw exact dose + clear bubbles",
        "swap_needle" to "Swap to a fresh injection needle (if using separate draw/inject needles)",
        "swab_site" to "Swab chosen rotated site and wait for alcohol to dry completely",
        "inject" to "Administer smoothly, wait 5–10s before withdrawing to minimize leakage",
        "dispose" to "Dispose uncapped needles directly in a rigid sharps container"
    )

    Column(modifier = Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TerminalPanel(
            title = "PRE-SHOT PREP CHECKLIST (${done.size}/${steps.size})",
            trailing = {
                PhosphorOutlineButton("RESET", onClick = { vm.updatePrefs { it.copy(checklistDoneCsv = "") } })
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEach { (key, text) ->
                    val checked = key in done
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (checked) p.accent else p.border, RoundedCornerShape(2.dp))
                            .background(if (checked) p.accent.copy(alpha = 0.10f) else p.bgInput)
                            .clickable { vm.toggleChecklistItem(key) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(if (checked) "■" else "□", color = if (checked) p.accent else p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 13.sp)
                        Text(text, color = if (checked) p.textPrimary else p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp)
                    }
                }
            }
        }
        TerminalPanel(title = "HARM-REDUCTION NOTES") {
            Text(
                "• Always verify trough bloodwork (drawn right before the next scheduled shot) — PK models cannot detect individual metabolism or formulation variance.\n" +
                    "• Pause biotin supplements 48–72h before lab draws to prevent immunoassay interference.\n" +
                    "• Never reuse needles, syringes, or vials with suspected contamination or coring.\n" +
                    "• Seek medical care for signs of infection (spreading warmth/redness/fever) or sudden calf swelling/chest pain.",
                color = p.textSecondary,
                fontFamily = FontFamily.Monospace,
                fontSize = 10.sp,
                lineHeight = 14.5.sp
            )
        }
        Spacer(Modifier.height(14.dp))
    }
}
