package app.phosphor.tracker.ui

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phosphor.tracker.data.SupplyItemEntity
import app.phosphor.tracker.data.VialEntity
import app.phosphor.tracker.pk.EsterType
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun InventoryScreen(
    state: PhosphorUiState,
    vm: PhosphorViewModel
) {
    val p = LocalPhosphorPalette.current
    val scroll = rememberScrollState()
    var addVialOpen by remember { mutableStateOf(false) }
    var addSupplyOpen by remember { mutableStateOf(false) }

    val primaryDose = state.timeline?.primaryDoseMg ?: 5.0
    val primaryInt = state.timeline?.primaryIntervalDays ?: 5.0
    val activeVial = state.vials.firstOrNull { it.isActive }

    // Interactive Syringe Calculator state
    var calcDoseTxt by remember { mutableStateOf(fmtCompact(primaryDose)) }
    var calcConcTxt by remember { mutableStateOf(fmtCompact(activeVial?.concentrationMgMl ?: 40.0)) }
    var calcDeadTxt by remember { mutableStateOf(String.format("%.2f", activeVial?.deadSpaceMlPerDraw ?: 0.03)) }
    var syringeTypeIdx by remember { mutableStateOf(0) } // 0 = 1mL U-100, 1 = 0.5mL U-100, 2 = 0.3mL U-100

    val calcDose = calcDoseTxt.toDoubleOrNull() ?: 5.0
    val calcConc = (calcConcTxt.toDoubleOrNull() ?: 40.0).coerceAtLeast(1.0)
    val calcDead = (calcDeadTxt.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val drawMl = calcDose / calcConc
    val syringeCapMl = when (syringeTypeIdx) { 0 -> 1.0; 1 -> 0.5; else -> 0.3 }
    val targetFillFrac = (drawMl / syringeCapMl).toFloat().coerceIn(0f, 1f)
    val fillFrac by animateFloatAsState(
        targetValue = targetFillFrac,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "syringe_fill"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Visual Syringe & Draw Volume Calculator
        TerminalPanel(title = "SYRINGE & DRAW CALCULATOR", modifier = Modifier.staggeredEnter(0), leadingDot = true) {
            SegmentedBar(
                options = listOf("1.0 mL", "0.5 mL", "0.3 mL"),
                selectedIndex = syringeTypeIdx,
                onSelect = { syringeTypeIdx = it },
                compact = false,
                fillEqual = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhosphorField(calcDoseTxt, { calcDoseTxt = it }, "DOSE (MG)", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                PhosphorField(calcConcTxt, { calcConcTxt = it }, "VIAL (MG/ML)", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                PhosphorField(calcDeadTxt, { calcDeadTxt = it }, "DEADSPACE", modifier = Modifier.weight(0.9f), keyboardType = KeyboardType.Decimal)
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text("DRAW TARGET", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    Text("${String.format("%.3f", drawMl)} mL", color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("INSULIN UNITS", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    Text("${String.format("%.1f", drawMl * 100)} IU", color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("TOTAL W/ LOSS", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    Text("${String.format("%.3f", drawMl + calcDead)} mL", color = p.warn, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            // Visual Canvas Syringe Barrel!
            Canvas(modifier = Modifier.fillMaxWidth().height(54.dp)) {
                val padX = 16f
                val barrelW = size.width - padX * 2 - 44f
                val barrelY = 12f
                val barrelH = 28f
                // Needle tip
                drawLine(p.textSecondary, Offset(padX + barrelW, barrelY + barrelH / 2), Offset(size.width - 8f, barrelY + barrelH / 2), strokeWidth = 3f)
                // Barrel outline
                drawRoundRect(p.borderBright, Offset(padX, barrelY), Size(barrelW, barrelH), CornerRadius(4f, 4f), style = Stroke(2f))
                // Oil fluid fill
                val fillW = barrelW * fillFrac
                if (fillW > 2f) {
                    drawRect(p.accent.copy(alpha = 0.35f), Offset(padX + barrelW - fillW, barrelY + 2f), Size(fillW, barrelH - 4f))
                    // Plunger stop mark
                    drawLine(p.accent, Offset(padX + barrelW - fillW, barrelY - 4f), Offset(padX + barrelW - fillW, barrelY + barrelH + 4f), strokeWidth = 5f)
                }
                // Graduations
                val ticks = 10
                for (i in 0..ticks) {
                    val x = padX + barrelW * i / ticks
                    val th = if (i % 5 == 0) 11f else 6f
                    drawLine(p.textMuted, Offset(x, barrelY), Offset(x, barrelY + th), strokeWidth = 1.5f)
                }
            }
            if (drawMl > syringeCapMl) {
                Text("⚠ Dose exceeds selected syringe capacity — choose a larger barrel.", color = p.danger, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp)
            }
        }

        // 2. Multi-Vial Stockpile Tracker
        TerminalPanel(
            title = "VIALS (${state.vials.size})",
            trailing = {
                PhosphorButton("+ VIAL", onClick = { addVialOpen = true })
            }
        ) {
            if (state.vials.isEmpty()) {
                Text("No vials tracked yet. Tap + VIAL to calculate run-out date & cost per dose.", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    state.vials.forEach { vial ->
                        val frac = (vial.remainingVolumeMl / max(0.1, vial.initialVolumeMl)).toFloat().coerceIn(0f, 1f)
                        val mlPerShot = (primaryDose / max(1.0, vial.concentrationMgMl)) + vial.deadSpaceMlPerDraw
                        val shotsLeft = if (mlPerShot > 0) (vial.remainingVolumeMl / mlPerShot).toInt() else 0
                        val daysLeft = (shotsLeft * primaryInt).roundToInt()
                        val runOut = LocalDate.now().plusDays(daysLeft.toLong()).format(DateTimeFormatter.ofPattern("dd MMM yyyy"))
                        val costPerShot = if (vial.initialVolumeMl > 0) vial.costUsd * (mlPerShot / vial.initialVolumeMl) else 0.0
                        val low = frac < 0.2f

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, if (low) p.danger else if (vial.isActive) p.borderBright else p.border, RoundedCornerShape(2.dp))
                                .background(p.bgInput)
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(vial.label, color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                Text(
                                    "${String.format("%.2f", vial.remainingVolumeMl)} / ${fmtCompact(vial.initialVolumeMl)} mL",
                                    color = if (low) p.danger else p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 11.sp
                                )
                            }
                            LinearProgressIndicator(
                                progress = { frac },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(1.dp)),
                                color = if (low) p.danger else p.accent,
                                trackColor = p.bgElevated,
                                gapSize = 0.dp,
                                drawStopIndicator = {}
                            )
                            Text(
                                "${EsterType.fromNameSafe(vial.esterName).shortCode} · ${fmtCompact(vial.concentrationMgMl)} mg/mL · ${vial.carrierOil} · deadspace ${vial.deadSpaceMlPerDraw} mL",
                                color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp
                            )
                            Text(
                                "~$shotsLeft doses left · est. run-out $runOut · \$${String.format("%.2f", costPerShot)}/dose",
                                color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                PhosphorOutlineButton("-1 DOSE", onClick = {
                                    vm.upsertVial(vial.copy(remainingVolumeMl = max(0.0, vial.remainingVolumeMl - mlPerShot)))
                                })
                                PhosphorOutlineButton(if (vial.isActive) "ACTIVE" else "SET ACTIVE", onClick = {
                                    state.vials.forEach { vm.upsertVial(it.copy(isActive = it.id == vial.id)) }
                                })
                                PhosphorOutlineButton("DEL", onClick = { vm.deleteVial(vial) }, accentColor = p.danger)
                            }
                        }
                    }
                }
            }
        }

        // 3. Supplies Inventory
        TerminalPanel(
            title = "SUPPLIES & SHARPS BIN",
            trailing = {
                PhosphorOutlineButton("+ ITEM", onClick = { addSupplyOpen = true })
            }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                state.supplies.forEach { item ->
                    val isSharps = item.category == "SHARPS"
                    val isLow = if (isSharps) item.quantity >= item.lowThreshold else item.quantity <= item.lowThreshold
                    val prog = (item.quantity.toFloat() / max(1, item.capacity)).coerceIn(0f, 1f)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, if (isLow) p.warn else p.border, RoundedCornerShape(2.dp))
                            .background(p.bgInput)
                            .padding(9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(item.name, color = p.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            Text(
                                if (isSharps) "${item.quantity}% FULL" else "${item.quantity} left",
                                color = if (isLow) p.warn else p.accent,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.5.sp
                            )
                        }
                        LinearProgressIndicator(
                            progress = { prog },
                            modifier = Modifier.fillMaxWidth().height(4.dp),
                            color = if (isLow) p.warn else p.accentDim,
                            trackColor = p.bgElevated,
                            gapSize = 0.dp,
                            drawStopIndicator = {}
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            PhosphorOutlineButton("-1", onClick = { vm.upsertSupply(item.copy(quantity = max(0, item.quantity - 1))) })
                            PhosphorOutlineButton("+10", onClick = { vm.upsertSupply(item.copy(quantity = item.quantity + 10)) })
                            if (isSharps) PhosphorOutlineButton("EMPTY BIN", onClick = { vm.upsertSupply(item.copy(quantity = 0)) }, accentColor = p.warn)
                            PhosphorOutlineButton("×", onClick = { vm.deleteSupply(item) }, accentColor = p.danger)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(64.dp))
    }

    if (addVialOpen) {
        var lbl by remember { mutableStateOf("New Vial") }
        var conc by remember { mutableStateOf("40") }
        var vol by remember { mutableStateOf("10") }
        var dead by remember { mutableStateOf("0.03") }
        var oil by remember { mutableStateOf("MCT") }
        var cost by remember { mutableStateOf("75") }
        AlertDialog(
            onDismissRequest = { addVialOpen = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text("ADD VIAL", color = p.accent, fontFamily = FontFamily.Monospace) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhosphorField(lbl, { lbl = it }, "LABEL")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhosphorField(conc, { conc = it }, "MG/ML", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                        PhosphorField(vol, { vol = it }, "VOLUME ML", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PhosphorField(dead, { dead = it }, "DEADSPACE ML", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                        PhosphorField(cost, { cost = it }, "COST USD", modifier = Modifier.weight(1f), keyboardType = KeyboardType.Decimal)
                    }
                    PhosphorField(oil, { oil = it }, "CARRIER OIL (MCT / CASTOR / ETC)")
                }
            },
            confirmButton = {
                PhosphorButton("SAVE", onClick = {
                    val v = vol.toDoubleOrNull() ?: 10.0
                    vm.upsertVial(
                        VialEntity(
                            label = lbl.ifBlank { "Vial" },
                            esterName = state.timeline?.primaryEster?.name ?: EsterType.EV_IM.name,
                            concentrationMgMl = conc.toDoubleOrNull() ?: 40.0,
                            carrierOil = oil.ifBlank { "MCT" },
                            initialVolumeMl = v,
                            remainingVolumeMl = v,
                            deadSpaceMlPerDraw = dead.toDoubleOrNull() ?: 0.03,
                            openedDateIso = LocalDate.now().toString(),
                            expiryDateIso = LocalDate.now().plusYears(1).toString(),
                            costUsd = cost.toDoubleOrNull() ?: 0.0,
                            isActive = state.vials.isEmpty()
                        )
                    )
                    addVialOpen = false
                })
            },
            dismissButton = { PhosphorOutlineButton("CANCEL", onClick = { addVialOpen = false }) }
        )
    }

    if (addSupplyOpen) {
        var name by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("50") }
        AlertDialog(
            onDismissRequest = { addSupplyOpen = false },
            containerColor = p.bgPanel.copy(alpha = 0.98f),
            title = { Text("ADD SUPPLY", color = p.accent, fontFamily = FontFamily.Monospace) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    PhosphorField(name, { name = it }, "NAME")
                    PhosphorField(qty, { qty = it }, "QUANTITY", keyboardType = KeyboardType.Number)
                }
            },
            confirmButton = {
                PhosphorButton("ADD", onClick = {
                    if (name.isNotBlank()) {
                        vm.upsertSupply(SupplyItemEntity(name = name.trim(), category = "OTHER", quantity = qty.toIntOrNull() ?: 10, capacity = 100, lowThreshold = 5, autoDecrement = false))
                    }
                    addSupplyOpen = false
                })
            },
            dismissButton = { PhosphorOutlineButton("CANCEL", onClick = { addSupplyOpen = false }) }
        )
    }
}
