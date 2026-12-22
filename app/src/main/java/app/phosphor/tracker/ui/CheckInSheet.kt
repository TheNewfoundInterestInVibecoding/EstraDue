package app.phosphor.tracker.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import app.phosphor.tracker.data.InjectionEntity
import app.phosphor.tracker.data.VialEntity
import app.phosphor.tracker.pk.EsterType
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Simplified, fast 2-tap injection log & editor sheet.
 * Essential fields (Date, Compound, Dose, Next Gap, Note) are immediately clear;
 * Vial, Needle, and Pain/Comfort live cleanly under `MORE DETAILS ▾`.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CheckInSheet(
    editing: InjectionEntity? = null,
    defaultEster: EsterType,
    defaultDoseMg: Double?,
    primaryIntervalDays: Double = 5.0,
    defaultTimestampMs: Long = System.currentTimeMillis(),
    suggestedSiteId: String,
    vials: List<VialEntity>,
    onDismiss: () -> Unit,
    onSave: (InjectionEntity) -> Unit,
    onDelete: ((InjectionEntity) -> Unit)? = null
) {
    val p = LocalPhosphorPalette.current
    val ctx = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var timestampMs by remember { mutableLongStateOf(editing?.timestampMs ?: defaultTimestampMs) }
    var selectedEster by remember { mutableStateOf(editing?.let { EsterType.fromNameSafe(it.esterName) } ?: defaultEster) }
    var doseText by remember { mutableStateOf((editing?.doseMg ?: defaultDoseMg)?.let(::fmtCompact).orEmpty()) }
    var needleGauge by remember { mutableStateOf(editing?.needleGauge ?: "25G 1\"") }
    var selectedVialId by remember { mutableStateOf(editing?.vialId ?: vials.firstOrNull { it.isActive }?.id) }
    var status by remember { mutableStateOf(editing?.status ?: "LOGGED") }
    var nextGapOverrideText by remember { mutableStateOf(editing?.overrideNextIntervalDays?.let { fmtCompact(it) } ?: "") }
    var reanchor by remember { mutableStateOf(editing?.reanchorFromHere ?: true) }
    var painScore by remember { mutableIntStateOf(editing?.painScore ?: 1) }
    var notes by remember { mutableStateOf(editing?.notes ?: "") }
    var esterMenuOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }

    val zone = ZoneId.systemDefault()
    val dt = Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDateTime()
    val doseVal = doseText.toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0.01 }
    val hasSchedule = defaultDoseMg != null
    val activeVial = vials.firstOrNull { it.id == selectedVialId }
    val drawMl = activeVial?.takeIf { it.concentrationMgMl > 0 }?.let { vial -> doseVal?.div(vial.concentrationMgMl) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.bgPanel.copy(alpha = 0.98f),
        contentColor = p.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (editing != null) "EDIT INJECTION" else "LOG INJECTION",
                    color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp, letterSpacing = 1.2.sp,
                    modifier = Modifier.weight(1f)
                )
                SegmentedBar(
                    options = listOf("LOGGED", "SKIPPED"),
                    selectedIndex = if (status == "LOGGED") 0 else 1,
                    onSelect = { status = if (it == 0) "LOGGED" else "SKIPPED" }
                )
            }

            // 1. Date & time + 1-tap day nudges
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                PhosphorOutlineButton(
                    text = dt.format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy")),
                    onClick = {
                        DatePickerDialog(ctx, { _, y, m, d ->
                            timestampMs = LocalDateTime.of(y, m + 1, d, dt.hour, dt.minute).atZone(zone).toInstant().toEpochMilli()
                        }, dt.year, dt.monthValue - 1, dt.dayOfMonth).show()
                    },
                    modifier = Modifier.weight(1.4f)
                )
                PhosphorOutlineButton(
                    text = dt.format(DateTimeFormatter.ofPattern("HH:mm")),
                    onClick = {
                        TimePickerDialog(ctx, { _, h, min ->
                            timestampMs = dt.withHour(h).withMinute(min).atZone(zone).toInstant().toEpochMilli()
                        }, dt.hour, dt.minute, true).show()
                    },
                    modifier = Modifier.weight(0.7f)
                )
            }
            ChipFlowRow {
                SquareToggleChip("-1D", false, { timestampMs = dt.minusDays(1).atZone(zone).toInstant().toEpochMilli() })
                SquareToggleChip("TODAY", dt.toLocalDate() == java.time.LocalDate.now(), {
                    val now = java.time.LocalDate.now()
                    timestampMs = dt.withYear(now.year).withMonth(now.monthValue).withDayOfMonth(now.dayOfMonth).atZone(zone).toInstant().toEpochMilli()
                })
                SquareToggleChip("+1D", false, { timestampMs = dt.plusDays(1).atZone(zone).toInstant().toEpochMilli() })
            }

            // 2. Quick compound chips + full dropdown
            ChipFlowRow {
                listOf(EsterType.EV_IM, EsterType.EEN_IM, EsterType.EC_IM, EsterType.EUN_IM).forEach { ester ->
                    val lbl = ester.shortCode
                    SquareToggleChip(lbl, selectedEster == ester, {
                        selectedEster = ester
                        if (hasSchedule && ester != defaultEster && nextGapOverrideText.isBlank()) {
                            nextGapOverrideText = fmtCompact(ester.defaultIntervalDays)
                        } else if (ester == defaultEster && editing?.overrideNextIntervalDays == null) {
                            nextGapOverrideText = ""
                        }
                    })
                }
            }
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(2.dp))
                        .background(p.bgInput)
                        .border(1.dp, p.borderBright, RoundedCornerShape(2.dp))
                        .clickable { esterMenuOpen = true }
                        .padding(horizontal = 14.dp, vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(selectedEster.displayName, color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    Text("ALL ▾", color = p.accent, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                }
                DropdownMenu(expanded = esterMenuOpen, onDismissRequest = { esterMenuOpen = false }, containerColor = p.bgElevated.copy(alpha = 0.99f)) {
                    EsterType.entries.forEach { ester ->
                        DropdownMenuItem(
                            text = { Text(ester.displayName, fontFamily = FontFamily.Monospace, color = if (ester == selectedEster) p.accent else p.textPrimary, fontSize = 12.sp) },
                            onClick = { selectedEster = ester; esterMenuOpen = false }
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PhosphorField(
                    value = doseText,
                    onValueChange = { doseText = it },
                    label = if (selectedEster.isPatch) "MG / 24H" else "DOSE (MG)",
                    keyboardType = KeyboardType.Decimal,
                    modifier = Modifier.weight(1f)
                )
                if (drawMl != null && selectedEster.isInjectable) {
                    Text(
                        "${String.format("%.3f", drawMl)} mL\n${String.format("%.1f", drawMl * 100)} IU",
                        color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                        modifier = Modifier.border(1.dp, p.border, RoundedCornerShape(2.dp)).background(p.bgInput).padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }

            // 3. Clear next-shot timing right up front with live plain-English preview
            val gapPreviewDays = nextGapOverrideText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: primaryIntervalDays
            val nextPreviewDate = dt.toLocalDate().plusDays(kotlin.math.round(gapPreviewDays).toLong())
                .format(DateTimeFormatter.ofPattern("EEE dd MMM"))
            if (hasSchedule) Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("NEXT SHOT TIMING", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, letterSpacing = 0.8.sp)
                ChipFlowRow {
                    SquareToggleChip("AUTO (${fmtCompact(primaryIntervalDays)}d)", nextGapOverrideText.isBlank(), { nextGapOverrideText = "" })
                    listOf("2", "4", "5", "7").forEach { d ->
                        SquareToggleChip("${d}D", nextGapOverrideText == d, { nextGapOverrideText = d }, accentOverride = p.warn)
                    }
                    SquareToggleChip(
                        if (reanchor) "SHIFT CYCLE" else "KEEP DATES",
                        reanchor,
                        { reanchor = !reanchor },
                        accentOverride = p.info
                    )
                }
                val previewText = when {
                    selectedEster != defaultEster -> "One-off ${selectedEster.shortCode} · next shot $nextPreviewDate (${fmtCompact(gapPreviewDays)}d gap), then back to ${defaultEster.shortCode} every ${fmtCompact(primaryIntervalDays)}d."
                    reanchor -> "Next shot: $nextPreviewDate (${fmtCompact(gapPreviewDays)}d gap), then every ${fmtCompact(primaryIntervalDays)}d."
                    else -> "This shot won't shift your usual ${fmtCompact(primaryIntervalDays)}d calendar dates."
                }
                Text(previewText, color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp, lineHeight = 13.5.sp)
            }

            // 4. Optional Note
            PhosphorField(
                value = notes,
                onValueChange = { notes = it },
                label = "NOTE (OPTIONAL)",
                singleLine = false,
                modifier = Modifier.fillMaxWidth()
            )

            // 5. Collapsible More Details (custom gap, vial, needle, pain)
            SquareToggleChip(if (moreOpen) "LESS DETAILS ▴" else "MORE DETAILS ▾", moreOpen, { moreOpen = !moreOpen })
            if (moreOpen) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhosphorField(
                        value = nextGapOverrideText,
                        onValueChange = { nextGapOverrideText = it },
                        label = "CUSTOM NEXT SHOT GAP (DAYS)",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (vials.isNotEmpty() && selectedEster.isInjectable) {
                        ChipFlowRow {
                            vials.forEach { v -> SquareToggleChip(v.label, selectedVialId == v.id, { selectedVialId = v.id }) }
                        }
                    }
                    ChipFlowRow {
                        listOf("25G 1\"", "27G 1/2\"", "29G 1/2\"").forEach { g ->
                            SquareToggleChip(g, needleGauge == g, { needleGauge = g })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("PAIN:", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
                        (1..5).forEach { s -> SquareToggleChip("$s", painScore == s, { painScore = s }) }
                    }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (editing != null && onDelete != null) {
                    PhosphorOutlineButton("DELETE", onClick = { onDelete(editing); onDismiss() }, accentColor = p.danger)
                }
                PhosphorOutlineButton("CANCEL", onClick = onDismiss, modifier = Modifier.weight(1f))
                PhosphorButton(
                    text = if (status == "SKIPPED") "SAVE SKIP" else "SAVE",
                    enabled = doseVal != null,
                    onClick = {
                        val dose = doseVal ?: return@PhosphorButton
                        val gapVal = nextGapOverrideText.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
                        onSave(
                            InjectionEntity(
                                id = editing?.id ?: 0L,
                                timestampMs = timestampMs,
                                esterName = selectedEster.name,
                                doseMg = dose,
                                volumeMl = drawMl,
                                route = selectedEster.route,
                                siteId = editing?.siteId ?: suggestedSiteId,
                                needleGauge = needleGauge,
                                status = status,
                                isOneOffOverride = selectedEster != defaultEster || (editing?.isOneOffOverride ?: false),
                                overrideNextIntervalDays = gapVal,
                                reanchorFromHere = reanchor,
                                vialId = selectedVialId,
                                painScore = painScore,
                                bleeding = editing?.bleeding ?: false,
                                notes = notes.trim()
                            )
                        )
                        onDismiss()
                    },
                    modifier = Modifier.weight(1.3f)
                )
            }
            Spacer(Modifier.height(22.dp))
        }
    }
}
