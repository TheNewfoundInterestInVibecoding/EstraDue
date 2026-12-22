package app.phosphor.tracker.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phosphor.tracker.pk.LabPoint
import app.phosphor.tracker.pk.LevelUnit
import app.phosphor.tracker.pk.PkEngine
import app.phosphor.tracker.pk.PkSimulationResult
import app.phosphor.tracker.pk.ScheduleEngine
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Interactive phosphor levels chart faithful to diyhrt.coffee screenshots #1 & #2:
 * - Target band, dashed steady-state, uncertainty scatter + p10-p90 radius ribbon
 * - Explicit HRT shot-day vertical markers & color-coded ticks (distinct for alternate esters!)
 * - Explicit peak & trough dots + labels + decay radius indicator
 * - Menstrual cycle reference, lab bloodwork dots, depot stack, what-if ghost curve
 * - Touch-scrub crosshair readout
 */
@Composable
fun LevelsPhosphorChart(
    sim: PkSimulationResult,
    startMs: Long,
    unit: LevelUnit,
    targetLowPgMl: Double,
    targetHighPgMl: Double,
    showTarget: Boolean,
    showSteadyState: Boolean,
    showUncertainty: Boolean,
    showPeaksAndTroughs: Boolean,
    showHrtDays: Boolean,
    showMenstrualCycle: Boolean,
    showLabs: Boolean,
    showDepotStack: Boolean,
    labs: List<LabPoint> = emptyList(),
    whatIfCurve: List<Pair<Double, Double>> = emptyList(),
    glowIntensity: Float = 0.85f,
    chartHeight: Dp = 260.dp,
    interactive: Boolean = true
) {
    val p = LocalPhosphorPalette.current
    var scrubDay by remember { mutableStateOf<Double?>(null) }
    val fullSpan = max(1.0, sim.endDay - sim.startDay)
    val spanKey = fullSpan.roundToInt()
    // Pinch-to-zoom & pan right inside the chart (keyed on span days so live ticks never reset it!)
    var zoom by remember(spanKey) { mutableStateOf(1f) }
    var panDays by remember(spanKey) { mutableStateOf(0.0) }
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM") }
    var hasAnimated by remember { mutableStateOf(false) }
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!hasAnimated) {
            reveal.animateTo(1f, tween(durationMillis = 850, easing = FastOutSlowInEasing))
            hasAnimated = true
        }
    }
    val pulseInf = rememberInfiniteTransition(label = "chart_pulse")
    val livePulse by pulseInf.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "live_pulse"
    )

    val viewSpan = (fullSpan / zoom.toDouble()).coerceIn(3.0, fullSpan)
    val maxPan = max(0.0, fullSpan - viewSpan)
    val clampedPan = panDays.coerceIn(0.0, maxPan)
    val viewStart = sim.startDay + clampedPan
    val viewEnd = viewStart + viewSpan
    val span = viewSpan

    val niceStepPg = remember(sim, targetHighPgMl, labs, showUncertainty, whatIfCurve, unit) {
        val curveMax = sim.samples.maxOfOrNull {
            max(max(it.levelPgMl, it.steadyStatePgMl), if (showUncertainty) it.p90PgMl else 0.0)
        } ?: 500.0
        val labMax = if (showLabs) labs.maxOfOrNull { it.levelPgMl } ?: 0.0 else 0.0
        val whatIfMax = whatIfCurve.maxOfOrNull { it.second } ?: 0.0
        val rawDisp = max(max(curveMax, max(labMax, whatIfMax)), targetHighPgMl * 1.4).coerceAtLeast(100.0) * 1.12 * unit.factorFromPgMl
        val stepDisp = when {
            rawDisp <= 350.0 -> 50.0
            rawDisp <= 700.0 -> 100.0
            rawDisp <= 1400.0 -> 200.0
            rawDisp <= 2600.0 -> 500.0
            else -> 1000.0
        }
        val maxDisp = kotlin.math.ceil(rawDisp / stepDisp) * stepDisp
        Pair(maxDisp / unit.factorFromPgMl, stepDisp / unit.factorFromPgMl)
    }
    val maxPg = niceStepPg.first
    val yStepPg = niceStepPg.second

    Column(modifier = Modifier.fillMaxWidth()) {
        if (interactive && zoom > 1.05f) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "ZOOM ${String.format("%.1f×", zoom)} · ${fmtCompact(viewSpan)}D WINDOW",
                    color = p.accent, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp
                )
                SquareToggleChip("RESET ZOOM", false, { zoom = 1f; panDays = 0.0 })
            }
        }
        // Scrubbed live readout strip
        if (interactive && scrubDay != null) {
            val d = scrubDay!!.coerceIn(viewStart, viewEnd)
            val valPg = PkEngine.evaluateAt(d, sim.events, sim.calibrationFactor)
            val ratePg = PkEngine.evaluateDerivativeAt(d, sim.events, sim.calibrationFactor)
            val dateStr = ScheduleEngine.localDateOf(ScheduleEngine.timestampOfDay(d, startMs))
                .format(DateTimeFormatter.ofPattern("EEE dd MMM yyyy"))
            val nearestPk = sim.peaks.minByOrNull { abs(it.dayOffset - d) }
            val contrib = PkEngine.breakdownAt(d, sim.events, sim.calibrationFactor).take(2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(2.dp))
                    .background(p.bgElevated)
                    .border(1.dp, p.borderBright, RoundedCornerShape(2.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "$dateStr · DAY ${fmtCompact(d)}",
                        color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp
                    )
                    val stackHint = if (contrib.isNotEmpty()) {
                        contrib.joinToString(" + ") { (e, v) -> "${e.ester.shortCode}:${unit.convert(v).roundToInt()}" }
                    } else "no active dose"
                    Text(
                        "slope ${if (ratePg >= 0) "+" else ""}${unit.convert(ratePg).roundToInt()}/d · $stackHint",
                        color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        "${unit.convert(valPg).roundToInt()} ${unit.label}",
                        color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp
                    )
                    nearestPk?.let { pk ->
                        Text(
                            "peak ${unit.convert(pk.levelPgMl).roundToInt()}",
                            color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        val gestureMod = if (interactive) {
            Modifier
                .pointerInput(spanKey) {
                    detectTapGestures(
                        onTap = { off ->
                            val padL = 34.dp.toPx()
                            val padR = 8.dp.toPx()
                            val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                            val f = ((off.x - padL) / plotW).coerceIn(0f, 1f)
                            scrubDay = viewStart + f * viewSpan
                        },
                        onDoubleTap = {
                            if (zoom > 1.05f) { zoom = 1f; panDays = 0.0 } else scrubDay = null
                        }
                    )
                }
                .pointerInput(spanKey) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        if (gestureZoom != 1f) {
                            val newZoom = (zoom * gestureZoom).coerceIn(1f, 8f)
                            val oldSpan = fullSpan / zoom.toDouble()
                            val newSpan = fullSpan / newZoom.toDouble()
                            panDays = (panDays + (oldSpan - newSpan) * 0.5).coerceIn(0.0, max(0.0, fullSpan - newSpan))
                            zoom = newZoom
                        } else if (zoom > 1.05f) {
                            val padL = 34.dp.toPx()
                            val padR = 8.dp.toPx()
                            val plotW = (size.width - padL - padR).coerceAtLeast(1f)
                            val dayDelta = -(pan.x / plotW) * viewSpan
                            panDays = (panDays + dayDelta).coerceIn(0.0, max(0.0, fullSpan - viewSpan))
                        }
                    }
                }
        } else Modifier

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight)
                .then(gestureMod)
        ) {
            val padL = 34.dp.toPx()
            val padR = 8.dp.toPx()
            val padT = 18.dp.toPx()
            val padB = 34.dp.toPx()
            val plotW = (size.width - padL - padR).coerceAtLeast(1f)
            val plotH = (size.height - padT - padB).coerceAtLeast(1f)

            fun xOf(d: Double) = padL + ((d - viewStart) / span).toFloat() * plotW
            fun yOf(pg: Double) = padT + plotH - (pg / maxPg).toFloat().coerceIn(0f, 1f) * plotH

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.MONOSPACE
                textSize = 9.5.sp.toPx()
                color = p.textMuted.toArgb()
            }

            // Target band
            if (showTarget) {
                val yTop = yOf(targetHighPgMl)
                val yBot = yOf(targetLowPgMl)
                drawRect(
                    color = p.targetFill,
                    topLeft = Offset(padL, yTop),
                    size = Size(plotW, (yBot - yTop).coerceAtLeast(1f))
                )
                drawLine(p.accent.copy(alpha = 0.25f), Offset(padL, yTop), Offset(padL + plotW, yTop), strokeWidth = 1f)
                drawLine(p.accent.copy(alpha = 0.25f), Offset(padL, yBot), Offset(padL + plotW, yBot), strokeWidth = 1f)
            }

            // Horizontal grid + clean ROUND Y labels (0, 100, 200, 300, 400, 500, 600!)
            textPaint.textAlign = Paint.Align.RIGHT
            var pg = 0.0
            while (pg <= maxPg + 0.01) {
                val y = yOf(pg)
                drawLine(p.gridLine, Offset(padL, y), Offset(padL + plotW, y), strokeWidth = 1f)
                drawContext.canvas.nativeCanvas.drawText(
                    "${unit.convert(pg).roundToInt()}",
                    padL - 5.dp.toPx(), y + 3.dp.toPx(), textPaint
                )
                pg += yStepPg
            }
            // Y unit label
            textPaint.textAlign = Paint.Align.LEFT
            textPaint.color = p.textSecondary.toArgb()
            drawContext.canvas.nativeCanvas.drawText(unit.label, padL + 4.dp.toPx(), padT - 5.dp.toPx(), textPaint)

            // HRT shot-day vertical guide lines (subtle!) + bottom tick markers
            if (showHrtDays) {
            for (ev in sim.events) {
                if (ev.dayOffset in viewStart..viewEnd) {
                    val x = xOf(ev.dayOffset)
                    val mColor = if (ev.isSkipped) p.danger else Color(ev.ester.markerColorHex)
                    drawLine(
                        color = mColor.copy(alpha = if (ev.isProjected) 0.14f else 0.24f),
                        start = Offset(x, padT),
                        end = Offset(x, padT + plotH),
                        strokeWidth = 1f,
                        pathEffect = if (ev.isProjected) PathEffect.dashPathEffect(floatArrayOf(5f, 6f)) else null
                    )
                    drawLine(
                        color = mColor.copy(alpha = if (ev.isProjected) 0.6f else 1f),
                        start = Offset(x, padT + plotH + 18.dp.toPx()),
                        end = Offset(x, padT + plotH + 28.dp.toPx()),
                        strokeWidth = if (ev.isOneOffOverride) 3.2.dp.toPx() else 2.2.dp.toPx()
                    )
                }
            }
            }

            // Today vertical crosshair line
            val todayX = xOf(sim.todayDay)
            if (todayX in padL..(padL + plotW)) {
                drawLine(
                    color = p.textPrimary.copy(alpha = 0.55f),
                    start = Offset(todayX, padT),
                    end = Offset(todayX, padT + plotH),
                    strokeWidth = 1.2.dp.toPx()
                )
                textPaint.textAlign = Paint.Align.LEFT
                textPaint.color = p.textPrimary.toArgb()
                drawContext.canvas.nativeCanvas.drawText("today", todayX + 4.dp.toPx(), padT + 10.dp.toPx(), textPaint)
            }

            // Uncertainty radius ribbon (p10..p90) + scatter cloud
            if (showUncertainty && sim.samples.size > 1) {
                val band = Path()
                sim.samples.forEachIndexed { i, s ->
                    val x = xOf(s.dayOffset); val y = yOf(s.p90PgMl)
                    if (i == 0) band.moveTo(x, y) else band.lineTo(x, y)
                }
                for (i in sim.samples.lastIndex downTo 0) {
                    val s = sim.samples[i]
                    band.lineTo(xOf(s.dayOffset), yOf(s.p10PgMl))
                }
                band.close()
                drawPath(band, color = p.accent.copy(alpha = 0.08f))

                for (pt in sim.uncertaintyDots) {
                    if (pt.dayOffset in viewStart..viewEnd) {
                        drawCircle(
                            color = p.accent.copy(alpha = 0.34f),
                            radius = 1.3.dp.toPx(),
                            center = Offset(xOf(pt.dayOffset), yOf(pt.levelPgMl))
                        )
                    }
                }
            }

            // Optional Depot Stack (individual single-dose tails)
            if (showDepotStack) {
                val relevant = sim.events.filter { !it.isSkipped && it.dayOffset <= sim.endDay && it.dayOffset >= sim.startDay - 40.0 }
                for (ev in relevant.takeLast(14)) {
                    val dPath = Path()
                    var started = false
                    for (s in sim.samples) {
                        val dt = s.dayOffset - ev.dayOffset
                        if (dt < 0.0) continue
                        val lv = PkEngine.singleDoseLevel(dt, ev.doseMg, ev.ester, sim.calibrationFactor)
                        if (lv < 1.0 && started) continue
                        val x = xOf(s.dayOffset); val y = yOf(lv)
                        if (!started) { dPath.moveTo(x, y); started = true } else dPath.lineTo(x, y)
                    }
                    if (started) {
                        drawPath(
                            dPath,
                            color = Color(ev.ester.markerColorHex).copy(alpha = 0.32f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                    }
                }
            }

            // Optional Menstrual cycle 28-day reference overlay
            if (showMenstrualCycle && sim.samples.size > 1) {
                val mPath = Path()
                sim.samples.forEachIndexed { i, s ->
                    val x = xOf(s.dayOffset); val y = yOf(s.menstrualRefPgMl)
                    if (i == 0) mPath.moveTo(x, y) else mPath.lineTo(x, y)
                }
                drawPath(
                    mPath,
                    color = p.info.copy(alpha = 0.50f),
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
                    )
                )
            }

            // Dashed Steady-State curve
            if (showSteadyState && sim.samples.size > 1) {
                val ssPath = Path()
                sim.samples.forEachIndexed { i, s ->
                    val x = xOf(s.dayOffset); val y = yOf(s.steadyStatePgMl)
                    if (i == 0) ssPath.moveTo(x, y) else ssPath.lineTo(x, y)
                }
                drawPath(
                    ssPath,
                    color = p.accent.copy(alpha = 0.58f),
                    style = Stroke(
                        width = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                    )
                )
            }

            // Optional What-If ghost overlay curve
            if (whatIfCurve.size > 1) {
                val wPath = Path()
                whatIfCurve.forEachIndexed { i, (d, pg) ->
                    val x = xOf(d); val y = yOf(pg)
                    if (i == 0) wPath.moveTo(x, y) else wPath.lineTo(x, y)
                }
                drawPath(
                    wPath,
                    color = p.warn.copy(alpha = 0.85f),
                    style = Stroke(
                        width = 2.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f))
                    )
                )
            }

            // Primary glowing phosphor curve (animated draw-in sweep + glowing tracer head!)
            if (sim.samples.size > 1) {
                val mainPath = Path()
                sim.samples.forEachIndexed { i, s ->
                    val x = xOf(s.dayOffset); val y = yOf(s.levelPgMl)
                    if (i == 0) mainPath.moveTo(x, y) else mainPath.lineTo(x, y)
                }
                val clipRight = padL + plotW * reveal.value
                clipRect(left = padL - 6f, top = 0f, right = clipRight, bottom = size.height) {
                    if (glowIntensity > 0.05f) {
                        drawPath(
                            mainPath,
                            color = p.accent.copy(alpha = 0.24f * glowIntensity),
                            style = Stroke(width = 7.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        drawPath(
                            mainPath,
                            color = p.accent.copy(alpha = 0.46f * glowIntensity),
                            style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    drawPath(
                        mainPath,
                        color = p.accent,
                        style = Stroke(width = 2.1.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                // Glowing beacon riding the curve during draw-in
                if (reveal.value < 0.995f) {
                    val idx = ((sim.samples.size - 1) * reveal.value).toInt().coerceIn(0, sim.samples.lastIndex)
                    val head = sim.samples[idx]
                    val hx = xOf(head.dayOffset); val hy = yOf(head.levelPgMl)
                    drawCircle(p.accent.copy(alpha = 0.35f), radius = 10.dp.toPx(), center = Offset(hx, hy))
                    drawCircle(Color.White, radius = 3.2.dp.toPx(), center = Offset(hx, hy))
                }
            }
            // Live pulsing dot on today's curve value!
            if (todayX in padL..(padL + plotW) && reveal.value > 0.4f) {
                val ty = yOf(PkEngine.evaluateAt(sim.todayDay, sim.events, sim.calibrationFactor))
                drawCircle(p.accent.copy(alpha = (1f - livePulse) * 0.55f), radius = (4f + livePulse * 10f).dp.toPx(), center = Offset(todayX, ty))
                drawCircle(p.accent, radius = 3.5.dp.toPx(), center = Offset(todayX, ty))
                drawCircle(Color.White, radius = 1.6.dp.toPx(), center = Offset(todayX, ty))
            }

            // Explicit Peak & Trough nodes + clean sparse labels (never crowded!)
            if (showPeaksAndTroughs) {
                val pkLblPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.MONOSPACE
                    textSize = 8.sp.toPx()
                    textAlign = Paint.Align.CENTER
                }
                val maxLabels = if (interactive) 5 else 3
                val visiblePeaks = sim.peaks.filter { it.dayOffset in viewStart..viewEnd }
                val step = max(1, (visiblePeaks.size + maxLabels - 1) / maxLabels)
                visiblePeaks.forEachIndexed { idx, pk ->
                    val x = xOf(pk.dayOffset); val y = yOf(pk.levelPgMl)
                    drawCircle(p.accent.copy(alpha = 0.22f), radius = 5.5.dp.toPx(), center = Offset(x, y))
                    drawCircle(p.accent, radius = 2.4.dp.toPx(), center = Offset(x, y))
                    if (idx % step == 0 || idx == visiblePeaks.lastIndex && visiblePeaks.size > 1 && idx % step >= step - 1) {
                        pkLblPaint.color = p.accent.toArgb()
                        drawContext.canvas.nativeCanvas.drawText(
                            "${unit.convert(pk.levelPgMl).roundToInt()}",
                            x, (y - 7.dp.toPx()).coerceAtLeast(10.dp.toPx()), pkLblPaint
                        )
                    }
                }
                val visibleTroughs = sim.troughs.filter { it.dayOffset in viewStart..viewEnd }
                val tStep = max(1, (visibleTroughs.size + maxLabels - 1) / maxLabels)
                visibleTroughs.forEachIndexed { idx, tr ->
                    val x = xOf(tr.dayOffset); val y = yOf(tr.levelPgMl)
                    drawCircle(p.bgDeep, radius = 2.8.dp.toPx(), center = Offset(x, y))
                    drawCircle(p.warn, radius = 2.2.dp.toPx(), center = Offset(x, y), style = Stroke(1.2.dp.toPx()))
                    if (idx % tStep == 0) {
                        pkLblPaint.color = p.warn.toArgb()
                        drawContext.canvas.nativeCanvas.drawText(
                            "${unit.convert(tr.levelPgMl).roundToInt()}",
                            x, (y + 12.dp.toPx()).coerceAtMost(padT + plotH - 1.dp.toPx()), pkLblPaint
                        )
                    }
                }
            }

            // Bloodwork Lab dots (diamond markers!)
            if (showLabs) {
                for (lab in labs) {
                    if (lab.dayOffset in sim.startDay..sim.endDay) {
                        val x = xOf(lab.dayOffset); val y = yOf(lab.levelPgMl)
                        val r = 5.dp.toPx()
                        val dPath = Path().apply {
                            moveTo(x, y - r); lineTo(x + r, y); lineTo(x, y + r); lineTo(x - r, y); close()
                        }
                        drawPath(dPath, color = p.info)
                        drawPath(dPath, color = p.textPrimary, style = Stroke(1.dp.toPx()))
                    }
                }
            }

            // X-axis date labels (5 evenly spaced across visible zoomed window)
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.color = p.textMuted.toArgb()
            for (i in 0..4) {
                val d = viewStart + span * i / 4.0
                val dateLbl = ScheduleEngine.localDateOf(ScheduleEngine.timestampOfDay(d, startMs))
                    .format(dateFmt).lowercase()
                drawContext.canvas.nativeCanvas.drawText(dateLbl, xOf(d), padT + plotH + 13.dp.toPx(), textPaint)
            }

            // Active user scrub crosshair
            if (scrubDay != null) {
                val sx = xOf(scrubDay!!.coerceIn(viewStart, viewEnd))
                val sy = yOf(PkEngine.evaluateAt(scrubDay!!.coerceIn(viewStart, viewEnd), sim.events, sim.calibrationFactor))
                drawLine(p.info.copy(alpha = 0.75f), Offset(sx, padT), Offset(sx, padT + plotH), strokeWidth = 1.2.dp.toPx())
                drawCircle(p.info.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = Offset(sx, sy))
                drawCircle(p.info, radius = 3.5.dp.toPx(), center = Offset(sx, sy))
            }
        }
    }
}

/**
 * Exact screenshot #2 replica: `// RATE OF CHANGE · PG/ML PER DAY`
 */
@Composable
fun RateOfChangeChart(
    sim: PkSimulationResult,
    startMs: Long,
    unit: LevelUnit,
    targetLowPgMl: Double,
    targetHighPgMl: Double
) {
    val p = LocalPhosphorPalette.current
    val dateFmt = remember { DateTimeFormatter.ofPattern("d MMM") }
    val span = max(1.0, sim.endDay - sim.startDay)
    var hasAnimated by remember { mutableStateOf(false) }
    val rocReveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (!hasAnimated) {
            rocReveal.animateTo(1f, tween(durationMillis = 820, easing = FastOutSlowInEasing))
            hasAnimated = true
        }
    }

    val maxAbsRate = remember(sim) {
        val mx = sim.samples.maxOfOrNull { it.ratePgMlPerDay } ?: 100.0
        val mn = sim.samples.minOfOrNull { it.ratePgMlPerDay } ?: -50.0
        max(mx.coerceAtLeast(30.0), abs(mn).coerceAtLeast(30.0)) * 1.15
    }

    val riseTxt = "+${unit.convert(sim.stats.fastestRisePerDay).roundToInt()}/day"
    val dropTxt = "${unit.convert(sim.stats.fastestDropPerDay).roundToInt()}/day (${sim.stats.fastestDropPercent.roundToInt()}%)"

    TerminalPanel(
        title = "RATE OF CHANGE · ${unit.label.uppercase()}/DAY"
    ) {
        Text(
            "last cycle: fastest drop $dropTxt · fastest rise $riseTxt",
            color = p.textSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.5.sp
        )
        Spacer(Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            val padL = 42.dp.toPx(); val padR = 12.dp.toPx()
            val padT = 12.dp.toPx(); val padB = 22.dp.toPx()
            val plotW = (size.width - padL - padR).coerceAtLeast(1f)
            val plotH = (size.height - padT - padB).coerceAtLeast(1f)
            val rawPos = unit.convert(maxAbsRate)
            val rStepDisp = when {
                rawPos <= 150.0 -> 50.0
                rawPos <= 400.0 -> 100.0
                rawPos <= 1000.0 -> 250.0
                else -> 500.0
            }
            val maxR = (kotlin.math.ceil(rawPos / rStepDisp) * rStepDisp) / unit.factorFromPgMl
            val minR = -((kotlin.math.ceil((rawPos * 0.45) / rStepDisp) * rStepDisp) / unit.factorFromPgMl).coerceAtLeast(rStepDisp / unit.factorFromPgMl)

            fun xOf(d: Double) = padL + ((d - sim.startDay) / span).toFloat() * plotW
            fun yOf(r: Double) = padT + plotH - ((r - minR) / (maxR - minR)).toFloat().coerceIn(0f, 1f) * plotH

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.MONOSPACE
                textSize = 8.5.sp.toPx()
                color = p.textMuted.toArgb()
            }

            // Clean round grid ticks
            textPaint.textAlign = Paint.Align.RIGHT
            var rv = minR
            val rStepPg = rStepDisp / unit.factorFromPgMl
            while (rv <= maxR + 0.01) {
                val y = yOf(rv)
                val isZero = abs(rv) < 0.5
                drawLine(
                    color = if (isZero) p.borderBright else p.gridLine,
                    start = Offset(padL, y),
                    end = Offset(padL + plotW, y),
                    strokeWidth = if (isZero) 1.4.dp.toPx() else 1f
                )
                val valDisp = unit.convert(rv).roundToInt()
                drawContext.canvas.nativeCanvas.drawText(
                    if (valDisp > 0) "+$valDisp" else "$valDisp",
                    padL - 5.dp.toPx(), y + 3.dp.toPx(), textPaint
                )
                rv += rStepPg
            }

            // rising / falling labels
            textPaint.textAlign = Paint.Align.LEFT
            drawContext.canvas.nativeCanvas.drawText("↑ rising", padL + 4.dp.toPx(), padT + 10.dp.toPx(), textPaint)
            drawContext.canvas.nativeCanvas.drawText("↓ falling", padL + 4.dp.toPx(), padT + plotH - 4.dp.toPx(), textPaint)

            // Today vertical line
            val tx = xOf(sim.todayDay)
            if (tx in padL..(padL + plotW)) {
                drawLine(p.textPrimary.copy(alpha = 0.45f), Offset(tx, padT), Offset(tx, padT + plotH), strokeWidth = 1f)
            }

            // Curve with phosphor glow + animated draw-in sweep
            if (sim.samples.size > 1) {
                val path = Path()
                sim.samples.forEachIndexed { i, s ->
                    val x = xOf(s.dayOffset); val y = yOf(s.ratePgMlPerDay)
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                clipRect(left = padL - 4f, top = 0f, right = padL + plotW * rocReveal.value, bottom = size.height) {
                    drawPath(path, color = p.accent.copy(alpha = 0.25f), style = Stroke(width = 5.dp.toPx(), join = StrokeJoin.Round))
                    drawPath(path, color = p.accent, style = Stroke(width = 1.8.dp.toPx(), join = StrokeJoin.Round))
                }
            }

            // X date labels
            textPaint.textAlign = Paint.Align.CENTER
            for (i in 0..4) {
                val d = sim.startDay + span * i / 4.0
                val lbl = ScheduleEngine.localDateOf(ScheduleEngine.timestampOfDay(d, startMs)).format(dateFmt).lowercase()
                drawContext.canvas.nativeCanvas.drawText(lbl, xOf(d), padT + plotH + 13.dp.toPx(), textPaint)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "how fast your level is moving, not where it is: above zero it's climbing, below zero it's dropping. flatter lines mean steadier levels; smaller doses more often or a longer-acting ester flatten it. model slope, not a lab measurement.",
            color = p.textMuted,
            fontFamily = FontFamily.Monospace,
            fontSize = 9.sp,
            lineHeight = 12.5.sp
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "— REGIMEN  ··· STEADY  ■ UNCERTAINTY  □ ${unit.convert(targetLowPgMl).roundToInt()}–${unit.convert(targetHighPgMl).roundToInt()}",
            color = p.textSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 8.5.sp,
            maxLines = 1
        )
    }
}
