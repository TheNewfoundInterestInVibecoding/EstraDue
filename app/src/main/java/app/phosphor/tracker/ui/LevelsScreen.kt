package app.phosphor.tracker.ui

import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.phosphor.tracker.data.LabResultEntity
import app.phosphor.tracker.data.RegimenBlockEntity
import app.phosphor.tracker.pk.ChartRange
import app.phosphor.tracker.pk.EsterType
import app.phosphor.tracker.pk.LevelUnit
import app.phosphor.tracker.pk.ScheduleAnchorMode
import app.phosphor.tracker.pk.ScheduleEngine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@Composable
fun LevelsScreen(
    state: PhosphorUiState,
    vm: PhosphorViewModel
) {
    val p = LocalPhosphorPalette.current
    val prefs = state.prefs
    val ctx = LocalContext.current
    val scroll = rememberScrollState()
    val json = remember { Json { ignoreUnknownKeys = true } }

    var fullscreen by remember { mutableStateOf(false) }
    var presetName by remember { mutableStateOf("") }
    var importDialogOpen by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }

    // Quick bloodwork & calibration state (from screenshot #2!)
    var quickLabLevel by remember { mutableStateOf("") }
    var quickLabDate by remember { mutableStateOf(LocalDate.now()) }
    var whatIfDialogOpen by remember { mutableStateOf(false) }
    var moreLayersOpen by remember { mutableStateOf(false) }

    var newBlockRepeats by remember { mutableStateOf<Boolean?>(null) }
    val hasDoseData = state.blocks.isNotEmpty() || state.injections.any { it.status == "LOGGED" }
    val sim = state.simulation?.takeIf { hasDoseData || state.labPoints.isNotEmpty() || state.whatIfCurve.isNotEmpty() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Exact Screenshot #1 Panel: // YOUR LEVELS
        TerminalPanel(
            title = "ESTIMATED LEVELS",
            contentPadding = 10.dp,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        prefs.unit.label,
                        color = p.textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, p.border, RoundedCornerShape(2.dp))
                            .clickable {
                                val next = if (prefs.unit == LevelUnit.PG_ML) LevelUnit.PMOL_L else LevelUnit.PG_ML
                                vm.updatePrefs { it.copy(unit = next) }
                            }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                    Text(
                        if (moreLayersOpen) "OPTIONS ▴" else "OPTIONS ▾",
                        color = if (moreLayersOpen) p.accent else p.textSecondary,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 9.5.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, if (moreLayersOpen) p.borderBright else p.border, RoundedCornerShape(2.dp))
                            .clickable { moreLayersOpen = !moreLayersOpen }
                            .padding(horizontal = 7.dp, vertical = 4.dp)
                    )
                    androidx.compose.material3.Icon(
                        painter = androidx.compose.ui.res.painterResource(id = app.phosphor.tracker.R.drawable.ic_expand),
                        contentDescription = "Fullscreen",
                        tint = p.accent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(2.dp))
                            .border(1.dp, p.borderBright, RoundedCornerShape(2.dp))
                            .clickable { fullscreen = true }
                            .padding(5.dp)
                            .height(15.dp)
                            .width(15.dp)
                    )
                }
            }
        ) {
            Text("Curves are model estimates. Lab results are shown separately.", color = p.textMuted, fontSize = 11.sp)
            Spacer(Modifier.height(8.dp))
            val quickRanges = listOf(ChartRange.D7, ChartRange.D14, ChartRange.D30, ChartRange.D60, ChartRange.D90, ChartRange.D365)
            SegmentedBar(
                options = quickRanges.map { it.label },
                selectedIndex = quickRanges.indexOf(prefs.chartRange).coerceAtLeast(0),
                onSelect = { idx -> vm.updatePrefs { it.copy(chartRange = quickRanges[idx]) } },
                fillEqual = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (moreLayersOpen) {
                Spacer(Modifier.height(10.dp))
                SegmentedBar(
                    options = ScheduleAnchorMode.entries.map { it.shortLabel },
                    selectedIndex = ScheduleAnchorMode.entries.indexOf(prefs.anchorMode),
                    onSelect = { idx -> vm.updatePrefs { it.copy(anchorMode = ScheduleAnchorMode.entries[idx]) } },
                    fillEqual = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                ChipFlowRow(horizontalGap = 6.dp, verticalGap = 6.dp) {
                    SquareToggleChip("TARGET", prefs.showTarget, { vm.updatePrefs { it.copy(showTarget = !it.showTarget) } })
                    SquareToggleChip("STEADY STATE", prefs.showSteadyState, { vm.updatePrefs { it.copy(showSteadyState = !it.showSteadyState) } })
                    SquareToggleChip("UNCERTAINTY", prefs.showUncertainty, { vm.updatePrefs { it.copy(showUncertainty = !it.showUncertainty) } })
                    SquareToggleChip("RATE", prefs.showRateOfChange, { vm.updatePrefs { it.copy(showRateOfChange = !it.showRateOfChange) } })
                    SquareToggleChip("PEAKS", prefs.showPeaksAndTroughs, { vm.updatePrefs { it.copy(showPeaksAndTroughs = !it.showPeaksAndTroughs) } })
                    SquareToggleChip("SHOT DAYS", prefs.showHrtDays, { vm.updatePrefs { it.copy(showHrtDays = !it.showHrtDays) } })
                    SquareToggleChip("CYCLE", prefs.showMenstrualCycle, { vm.updatePrefs { it.copy(showMenstrualCycle = !it.showMenstrualCycle) } }, accentOverride = p.info)
                    SquareToggleChip("LABS", prefs.showLabs, { vm.updatePrefs { it.copy(showLabs = !it.showLabs) } }, accentOverride = p.info)
                    SquareToggleChip("STACK", prefs.showDepotStack, { vm.updatePrefs { it.copy(showDepotStack = !it.showDepotStack) } })
                    SquareToggleChip(
                        if (state.whatIfBlock != null) "WHAT-IF ON" else "WHAT-IF",
                        state.whatIfBlock != null,
                        { if (state.whatIfBlock != null) vm.setWhatIf(null) else whatIfDialogOpen = true },
                        accentOverride = p.warn
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            if (sim != null) {
                LevelsPhosphorChart(
                    sim = sim,
                    startMs = state.startMs,
                    unit = prefs.unit,
                    targetLowPgMl = prefs.targetLowPgMl,
                    targetHighPgMl = prefs.targetHighPgMl,
                    showTarget = prefs.showTarget,
                    showSteadyState = prefs.showSteadyState,
                    showUncertainty = prefs.showUncertainty,
                    showPeaksAndTroughs = prefs.showPeaksAndTroughs,
                    showHrtDays = prefs.showHrtDays,
                    showMenstrualCycle = prefs.showMenstrualCycle,
                    showLabs = prefs.showLabs,
                    showDepotStack = prefs.showDepotStack,
                    labs = state.labPoints,
                    whatIfCurve = state.whatIfCurve,
                    glowIntensity = prefs.glowIntensity.toFloat(),
                    chartHeight = 380.dp,
                    interactive = true
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "tap to inspect · pinch to zoom · drag to pan · double-tap to reset",
                    color = p.textMuted,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            } else {
                Text("Add a schedule or log a dose to see the curve.", color = p.textSecondary, fontSize = 11.sp)
            }
        }

        // 2. Exact Screenshot #2 Panel: // RATE OF CHANGE
        if (prefs.showRateOfChange && sim != null) {
            RateOfChangeChart(
                sim = sim,
                startMs = state.startMs,
                unit = prefs.unit,
                targetLowPgMl = prefs.targetLowPgMl,
                targetHighPgMl = prefs.targetHighPgMl
            )
        }

        // 3. Exact Screenshot #2 6-Stat KPI Grid
        if (sim != null) {
            CycleStatsGrid(stats = sim.stats, unit = prefs.unit)
        }

        // 4. Exact Screenshot #2 Panel: // YOUR REGIMEN (Block Builder!)
        TerminalPanel(
            title = "YOUR REGIMEN",
            leadingDot = true,
            trailing = {
                Text(
                    "${state.blocks.size} BLOCK${if (state.blocks.size == 1) "" else "S"}",
                    color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp
                )
            }
        ) {
            PhosphorField(
                value = prefs.regimenName,
                onValueChange = { v -> vm.updatePrefs { it.copy(regimenName = v) } },
                label = "REGIMEN NAME",
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            state.blocks.forEachIndexed { idx, block ->
                RegimenBlockCard(
                    index = idx + 1,
                    block = block,
                    startMs = state.startMs,
                    onUpdate = { vm.upsertBlock(it) },
                    onDuplicate = { vm.upsertBlock(block.copy(id = 0)) },
                    onDelete = { vm.deleteBlock(block) }
                )
                Spacer(Modifier.height(8.dp))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhosphorOutlineButton(
                    text = "+ REPEATING",
                    onClick = { newBlockRepeats = true },
                    modifier = Modifier.weight(1f)
                )
                PhosphorOutlineButton(
                    text = "+ SINGLE DOSE",
                    onClick = { newBlockRepeats = false },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // 5. Exact Screenshot #2 Panel: // SAVES (24 Slots)
        TerminalPanel(
            title = "SAVES",
            trailing = {
                Text("${state.presets.size}/24 SLOTS", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
            }
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PhosphorField(
                    value = presetName,
                    onValueChange = { presetName = it },
                    label = "PRESET NAME",
                    modifier = Modifier.weight(1f)
                )
                PhosphorButton("SAVE", onClick = { vm.savePreset(presetName) })
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                PhosphorOutlineButton("SHARE", onClick = {
                    val code = json.encodeToString(state.blocks)
                    copyToClipboard(ctx, "Phosphor Regimen", code)
                    vm.flashBanner("Copied regimen JSON to clipboard")
                }, modifier = Modifier.weight(1f))
                PhosphorOutlineButton("EXPORT", onClick = {
                    vm.exportBackup(null) { out ->
                        copyToClipboard(ctx, "Phosphor Backup", out)
                        vm.flashBanner("Copied full backup JSON")
                    }
                }, modifier = Modifier.weight(1f))
                PhosphorOutlineButton("IMPORT", onClick = { importDialogOpen = true }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            if (state.presets.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, p.border, RoundedCornerShape(2.dp))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("nothing saved yet · stays 100% on device", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.presets.forEach { preset ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(2.dp))
                                .background(p.bgInput)
                                .border(1.dp, p.border, RoundedCornerShape(2.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(preset.name, color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                            PhosphorOutlineButton("LOAD", onClick = { vm.loadPreset(preset) })
                            Spacer(Modifier.width(6.dp))
                            PhosphorOutlineButton("×", onClick = { vm.deletePreset(preset) }, accentColor = p.danger)
                        }
                    }
                }
            }
        }

        // 6. Exact Screenshot #2 Panel: // BLOODWORK & CALIBRATION
        TerminalPanel(title = "BLOODWORK & CALIBRATION") {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                PhosphorField(
                    value = quickLabLevel,
                    onValueChange = { quickLabLevel = it },
                    label = "LEVEL (${prefs.unit.label})",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f)
                )
                PhosphorOutlineButton(
                    text = quickLabDate.format(DateTimeFormatter.ofPattern("dd MMM")),
                    onClick = {
                        DatePickerDialog(ctx, { _, y, m, d ->
                            quickLabDate = LocalDate.of(y, m + 1, d)
                        }, quickLabDate.year, quickLabDate.monthValue - 1, quickLabDate.dayOfMonth).show()
                    }
                )
                PhosphorButton("ADD", onClick = {
                    val v = quickLabLevel.toDoubleOrNull()
                    if (v != null && v > 0) {
                        val pg = prefs.unit.toPgMl(v)
                        val ts = quickLabDate.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                        vm.upsertLab(LabResultEntity(timestampMs = ts, e2PgMl = pg, timingTag = "TROUGH"))
                        quickLabLevel = ""
                    }
                })
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("CALIBRATION MULTIPLIER", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
                Text("×${String.format("%.2f", prefs.calibrationFactor)}", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Slider(
                value = prefs.calibrationFactor.toFloat(),
                onValueChange = { v -> vm.updatePrefs { it.copy(calibrationFactor = v.toDouble()) } },
                valueRange = 0.25f..3.0f,
                colors = SliderDefaults.colors(thumbColor = p.accent, activeTrackColor = p.accent, inactiveTrackColor = p.accentMuted)
            )
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhosphorButton("FIT TO MY BLOODWORK", onClick = { vm.fitCalibrationToLabs() }, modifier = Modifier.weight(1.4f))
                PhosphorOutlineButton("RESET ×1.00", onClick = { vm.updatePrefs { it.copy(calibrationFactor = 1.0) } }, modifier = Modifier.weight(0.9f))
            }
        }
        Spacer(Modifier.height(64.dp))
    }

    newBlockRepeats?.let { repeats ->
        NewRegimenBlockDialog(
            repeats = repeats,
            fromDay = state.todayDayOffset.roundToInt().toDouble().coerceAtLeast(0.0),
            onSave = vm::upsertBlock,
            onDismiss = { newBlockRepeats = null }
        )
    }

    // Fullscreen chart modal
    if (fullscreen && sim != null) {
        Dialog(onDismissRequest = { fullscreen = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(p.bgDeep)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("ESTIMATED LEVELS", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    PhosphorOutlineButton("CLOSE", onClick = { fullscreen = false })
                }
                LevelsPhosphorChart(
                    sim = sim,
                    startMs = state.startMs,
                    unit = prefs.unit,
                    targetLowPgMl = prefs.targetLowPgMl,
                    targetHighPgMl = prefs.targetHighPgMl,
                    showTarget = prefs.showTarget,
                    showSteadyState = prefs.showSteadyState,
                    showUncertainty = prefs.showUncertainty,
                    showPeaksAndTroughs = prefs.showPeaksAndTroughs,
                    showHrtDays = prefs.showHrtDays,
                    showMenstrualCycle = prefs.showMenstrualCycle,
                    showLabs = prefs.showLabs,
                    showDepotStack = prefs.showDepotStack,
                    labs = state.labPoints,
                    whatIfCurve = state.whatIfCurve,
                    chartHeight = 520.dp,
                    interactive = true
                )
                CycleStatsGrid(stats = sim.stats, unit = prefs.unit)
            }
        }
    }

    // Import Regimen / Backup dialog
    if (importDialogOpen) {
        AlertDialog(
            onDismissRequest = { importDialogOpen = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text("IMPORT JSON", color = p.accent, fontFamily = FontFamily.Monospace) },
            text = {
                PhosphorField(
                    value = importText,
                    onValueChange = { importText = it },
                    label = "PASTE REGIMEN OR BACKUP JSON",
                    singleLine = false,
                    modifier = Modifier.fillMaxWidth().height(150.dp)
                )
            },
            confirmButton = {
                PhosphorButton("IMPORT", onClick = {
                    val parsedBlocks = runCatching { json.decodeFromString<List<RegimenBlockEntity>>(importText) }.getOrNull()
                    if (parsedBlocks != null) {
                        parsedBlocks.forEach { vm.upsertBlock(it.copy(id = 0)) }
                        vm.flashBanner("Added ${parsedBlocks.size} regimen block(s)")
                        importDialogOpen = false
                        importText = ""
                    } else {
                        vm.importBackup(importText, null) { _, msg ->
                            vm.flashBanner(msg)
                            importDialogOpen = false
                            importText = ""
                        }
                    }
                })
            },
            dismissButton = { PhosphorOutlineButton("CANCEL", onClick = { importDialogOpen = false }) }
        )
    }

    // What-If Sandbox dialog
    if (whatIfDialogOpen) {
        var wiEster by remember { mutableStateOf(EsterType.EEN_IM) }
        var wiDose by remember { mutableStateOf("5") }
        var wiInt by remember { mutableStateOf("7") }
        var wiOpen by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { whatIfDialogOpen = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text("WHAT-IF OVERLAY", color = p.warn, fontFamily = FontFamily.Monospace) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Compare a hypothetical protocol as a dashed amber line without changing your saved schedule.", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                    Box {
                        PhosphorOutlineButton("${wiEster.shortCode} · ${wiEster.displayName} ▼", onClick = { wiOpen = true }, modifier = Modifier.fillMaxWidth())
                        DropdownMenu(expanded = wiOpen, onDismissRequest = { wiOpen = false }, containerColor = p.bgElevated.copy(alpha = 0.99f)) {
                            EsterType.entries.forEach { e ->
                                DropdownMenuItem(
                                    text = { Text("${e.shortCode} · ${e.displayName}", fontFamily = FontFamily.Monospace, color = p.textPrimary, fontSize = 11.sp) },
                                    onClick = { wiEster = e; wiDose = fmtCompact(e.defaultDoseMg); wiInt = fmtCompact(e.defaultIntervalDays); wiOpen = false }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhosphorField(wiDose, { wiDose = it }, "DOSE MG", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                        PhosphorField(wiInt, { wiInt = it }, "EVERY DAYS", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    }
                }
            },
            confirmButton = {
                PhosphorButton("OVERLAY", accentOverride = p.warn, onClick = {
                    vm.setWhatIf(
                        RegimenBlockEntity(
                            isRepeating = true,
                            esterName = wiEster.name,
                            doseMg = wiDose.toDoubleOrNull() ?: 5.0,
                            intervalDays = wiInt.toDoubleOrNull() ?: 7.0,
                            fromDay = 0.0
                        )
                    )
                    whatIfDialogOpen = false
                })
            },
            dismissButton = { PhosphorOutlineButton("CANCEL", onClick = { whatIfDialogOpen = false }) }
        )
    }
}

@Composable
private fun RegimenBlockCard(
    index: Int,
    block: RegimenBlockEntity,
    startMs: Long,
    onUpdate: (RegimenBlockEntity) -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    val p = LocalPhosphorPalette.current
    val ester = EsterType.fromNameSafe(block.esterName)
    var esterMenu by remember { mutableStateOf(false) }
    var doseTxt by remember(block.id) { mutableStateOf(fmtCompact(block.doseMg)) }
    var intTxt by remember(block.id) { mutableStateOf(fmtCompact(block.intervalDays)) }
    var fromTxt by remember(block.id) { mutableStateOf(fmtCompact(block.fromDay)) }
    var stopTxt by remember(block.id) { mutableStateOf(block.stopOnDay?.let { fmtCompact(it) } ?: "") }
    var firstDoseTxt by remember(block.id) { mutableStateOf(block.firstDoseMg?.let { fmtCompact(it) } ?: "") }

    val fromDate = ScheduleEngine.localDateOf(ScheduleEngine.timestampOfDay(block.fromDay, startMs))
        .format(DateTimeFormatter.ofPattern("d MMM")).lowercase()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(2.dp))
            .background(p.bgInput)
            .border(1.dp, p.borderBright.copy(alpha = 0.65f), RoundedCornerShape(2.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(
                "$index. ${if (block.isRepeating) "REPEATING" else "SINGLE DOSE"}",
                color = if (block.isRepeating) p.accent else p.warn,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 10.5.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("⧉", color = p.textSecondary, modifier = Modifier.border(1.dp, p.border).clickable(onClick = onDuplicate).padding(horizontal = 6.dp, vertical = 2.dp))
                Text("×", color = p.danger, modifier = Modifier.border(1.dp, p.danger.copy(alpha = 0.6f)).clickable(onClick = onDelete).padding(horizontal = 6.dp, vertical = 2.dp))
            }
        }
        Box {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, p.border, RoundedCornerShape(2.dp))
                    .background(p.bgPanel)
                    .clickable { esterMenu = true }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(ester.displayName, color = p.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                Text("▼", color = p.accent, fontSize = 11.sp)
            }
            DropdownMenu(expanded = esterMenu, onDismissRequest = { esterMenu = false }, containerColor = p.bgElevated.copy(alpha = 0.99f)) {
                EsterType.entries.forEach { e ->
                    DropdownMenuItem(
                        text = { Text("${e.shortCode} · ${e.displayName}", fontFamily = FontFamily.Monospace, color = p.textPrimary, fontSize = 11.5.sp) },
                        onClick = { onUpdate(block.copy(esterName = e.name)); esterMenu = false }
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PhosphorField(
                value = doseTxt,
                onValueChange = { s -> doseTxt = s; s.toDoubleOrNull()?.let { if (it > 0) onUpdate(block.copy(doseMg = it)) } },
                label = if (ester.isPatch) "MG/24H" else "DOSE · MG",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f)
            )
            if (block.isRepeating) {
                PhosphorField(
                    value = intTxt,
                    onValueChange = { s -> intTxt = s; s.toDoubleOrNull()?.let { if (it >= 0.25) onUpdate(block.copy(intervalDays = it)) } },
                    label = "EVERY · DAYS",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (block.isRepeating) {
            // Exact quick-interval preset chips from screenshot #2!
            ChipFlowRow(horizontalGap = 5.dp) {
                listOf(3.5, 4.0, 5.0, 7.0, 10.0, 14.0, 28.0).forEach { d ->
                    val active = kotlin.math.abs(block.intervalDays - d) < 0.05
                    SquareToggleChip("${fmtCompact(d)}D", active, onClick = {
                        intTxt = fmtCompact(d)
                        onUpdate(block.copy(intervalDays = d))
                    })
                }
            }
        }
        HorizontalDivider(color = p.border)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PhosphorField(
                value = fromTxt,
                onValueChange = { s -> fromTxt = s; s.toDoubleOrNull()?.let { onUpdate(block.copy(fromDay = it)) } },
                label = "FROM DAY ($fromDate)",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f)
            )
            if (block.isRepeating) {
                PhosphorField(
                    value = stopTxt,
                    onValueChange = { s ->
                        stopTxt = s
                        onUpdate(block.copy(stopOnDay = s.toDoubleOrNull()))
                    },
                    label = "STOP ON DAY (OPT)",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        if (block.isRepeating) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Switch(
                    checked = block.firstDoseMg != null,
                    onCheckedChange = { on ->
                        onUpdate(block.copy(firstDoseMg = if (on) block.doseMg else null))
                    },
                    colors = SwitchDefaults.colors(checkedThumbColor = p.onAccent, checkedTrackColor = p.accent)
                )
                Text("DIFFERENT FIRST DOSE", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, modifier = Modifier.weight(1f))
                if (block.firstDoseMg != null) {
                    PhosphorField(
                        value = firstDoseTxt,
                        onValueChange = { s -> firstDoseTxt = s; s.toDoubleOrNull()?.let { onUpdate(block.copy(firstDoseMg = it)) } },
                        label = "FIRST MG",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.width(105.dp)
                    )
                }
            }
        }
    }
}

fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

@Composable
private fun NewRegimenBlockDialog(
    repeats: Boolean,
    fromDay: Double,
    onSave: (RegimenBlockEntity) -> Unit,
    onDismiss: () -> Unit
) {
    val p = LocalPhosphorPalette.current
    var ester by remember { mutableStateOf<EsterType?>(null) }
    var esterMenuOpen by remember { mutableStateOf(false) }
    var doseText by remember { mutableStateOf("") }
    var intervalText by remember { mutableStateOf("") }
    val dose = doseText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.01 }
    val interval = if (repeats) intervalText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.25 } else ester?.defaultIntervalDays

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = p.bgPanel,
        title = { Text(if (repeats) "ADD REPEATING DOSE" else "ADD PLANNED DOSE", color = p.accent) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box {
                    PhosphorOutlineButton(ester?.displayName ?: "CHOOSE FORMULATION", onClick = { esterMenuOpen = true })
                    DropdownMenu(expanded = esterMenuOpen, onDismissRequest = { esterMenuOpen = false }) {
                        EsterType.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.displayName) },
                                onClick = { ester = option; esterMenuOpen = false }
                            )
                        }
                    }
                }
                PhosphorField(doseText, { doseText = it }, if (ester?.isPatch == true) "MG / 24H" else "DOSE (MG)", keyboardType = KeyboardType.Decimal)
                if (repeats) {
                    PhosphorField(intervalText, { intervalText = it }, "EVERY (DAYS)", keyboardType = KeyboardType.Decimal)
                }
            }
        },
        confirmButton = {
            PhosphorButton("SAVE", enabled = ester != null && dose != null && interval != null, onClick = {
                val formulation = ester ?: return@PhosphorButton
                if (dose == null || interval == null) return@PhosphorButton
                onSave(RegimenBlockEntity(isRepeating = repeats, esterName = formulation.name, doseMg = dose, intervalDays = interval, fromDay = fromDay))
                onDismiss()
            })
        },
        dismissButton = { PhosphorOutlineButton("CANCEL", onClick = onDismiss) }
    )
}
