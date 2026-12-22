package app.phosphor.tracker.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phosphor.tracker.pk.CycleStats
import app.phosphor.tracker.pk.LevelUnit
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.roundToInt

/** Staggered smooth entrance choreography for cards on screen mount. */
fun Modifier.staggeredEnter(index: Int): Modifier = composed {
    val prog = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay((index * 55L).coerceAtMost(320L))
        prog.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow))
    }
    this.graphicsLayer {
        alpha = prog.value.coerceIn(0f, 1f)
        translationY = (1f - prog.value) * 34f
    }
}

/** Tactile frosted-glass terminal panel with subtle top inner specular highlight. */
@Composable
fun TerminalPanel(
    title: String? = null,
    modifier: Modifier = Modifier,
    leadingDot: Boolean = false,
    dotColor: Color? = null,
    trailing: (@Composable () -> Unit)? = null,
    borderColor: Color? = null,
    contentPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val p = LocalPhosphorPalette.current
    val shape = RoundedCornerShape(2.dp)
    val animatedBorder by animateColorAsState(borderColor ?: p.border, tween(320), label = "panel_border")
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.bgPanel)
            .border(1.dp, animatedBorder, shape)
    ) {
        // Ultra-subtle specular glass top highlight edge
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(if (p.isLight) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f))
        )
        if (title != null || trailing != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(p.bgPanelHeader)
                    .padding(horizontal = 16.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingDot) {
                    PulseDot(color = dotColor ?: p.accent, dotSize = 5.5.dp)
                    Spacer(Modifier.width(5.dp))
                }
                if (title != null) {
                    Text(
                        text = title.uppercase(),
                        color = p.textPrimary,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                trailing?.invoke()
            }
            HorizontalDivider(thickness = 1.dp, color = p.border)
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            content = content
        )
    }
}

/** Animated square toggle chip with spring press bounce & smooth color transition. */
@Composable
fun SquareToggleChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
    accentOverride: Color? = null,
    modifier: Modifier = Modifier
) {
    val p = LocalPhosphorPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "chip_scale"
    )
    val color = accentOverride ?: p.accent
    val bg by animateColorAsState(if (active) color.copy(alpha = 0.16f) else Color.Transparent, tween(220), label = "chip_bg")
    val stroke by animateColorAsState(if (active) color.copy(alpha = 0.92f) else p.border, tween(220), label = "chip_stroke")
    val textColor by animateColorAsState(if (active) color else p.textSecondary, tween(220), label = "chip_txt")

    Row(
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(RoundedCornerShape(2.dp))
            .background(bg)
            .border(1.dp, stroke, RoundedCornerShape(2.dp))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(5.dp)
                .background(if (active) color else p.textMuted.copy(alpha = 0.55f))
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label.uppercase(),
            color = textColor,
            fontFamily = FontFamily.Monospace,
            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
            fontSize = 9.5.sp,
            letterSpacing = 0.7.sp,
            maxLines = 1
        )
    }
}

/** Smooth animated segmented selector bar. */
@Composable
fun SegmentedBar(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = true,
    fillEqual: Boolean = false
) {
    val p = LocalPhosphorPalette.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(2.dp))
            .border(1.dp, p.border, RoundedCornerShape(2.dp))
            .background(p.bgInput)
    ) {
        options.forEachIndexed { idx, label ->
            val selected = idx == selectedIndex
            val bg by animateColorAsState(if (selected) p.accentMuted else Color.Transparent, tween(220), label = "seg_bg")
            val stroke by animateColorAsState(if (selected) p.borderBright else Color.Transparent, tween(220), label = "seg_stroke")
            val fg by animateColorAsState(if (selected) p.accent else p.textSecondary, tween(220), label = "seg_fg")
            Box(
                modifier = Modifier
                    .then(if (fillEqual) Modifier.weight(1f) else Modifier)
                    .background(bg)
                    .border(1.dp, stroke, RoundedCornerShape(1.dp))
                    .clickable { onSelect(idx) }
                    .padding(horizontal = if (compact) 8.dp else 10.dp, vertical = if (compact) 6.dp else 9.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = fg,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    fontSize = if (compact) 9.5.sp else 10.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
fun PhosphorButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accentOverride: Color? = null
) {
    val p = LocalPhosphorPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "btn_scale"
    )
    val bg by animateColorAsState(accentOverride ?: p.accent, tween(260), label = "btn_bg")
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(2.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bg,
            contentColor = p.onAccent,
            disabledContainerColor = p.accentMuted,
            disabledContentColor = p.textMuted
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
    ) {
        Text(
            text = text.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp,
            maxLines = 1
        )
    }
}

@Composable
fun PhosphorOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color? = null
) {
    val p = LocalPhosphorPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.96f else 1f,
        spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "obtn_scale"
    )
    val stroke by animateColorAsState(accentColor ?: p.border, tween(240), label = "obtn_stroke")
    OutlinedButton(
        onClick = onClick,
        interactionSource = interaction,
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        shape = RoundedCornerShape(2.dp),
        border = BorderStroke(1.dp, stroke),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = Color.Transparent,
            contentColor = accentColor ?: p.textPrimary
        ),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = text.uppercase(),
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.7.sp,
            maxLines = 1
        )
    }
}

@Composable
fun PhosphorField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true
) {
    val p = LocalPhosphorPalette.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = {
            Text(
                label.uppercase(),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                letterSpacing = 0.8.sp
            )
        },
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        textStyle = androidx.compose.ui.text.TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            color = p.textPrimary,
            fontFeatureSettings = "tnum"
        ),
        shape = RoundedCornerShape(2.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = p.borderBright,
            unfocusedBorderColor = p.border,
            focusedContainerColor = p.bgInput,
            unfocusedContainerColor = p.bgInput,
            focusedLabelColor = p.accent,
            unfocusedLabelColor = p.textMuted,
            cursorColor = p.accent
        ),
        modifier = modifier
    )
}

/** Spacious 6-Stat KPI Grid with smooth animated rolling integers! */
@Composable
fun CycleStatsGrid(
    stats: CycleStats,
    unit: LevelUnit,
    modifier: Modifier = Modifier
) {
    val p = LocalPhosphorPalette.current
    val shape = RoundedCornerShape(2.dp)
    val peak by animateIntAsState(unit.convert(stats.peakPgMl).roundToInt(), tween(520, easing = FastOutSlowInEasing), label = "kpi_pk")
    val trough by animateIntAsState(unit.convert(stats.troughPgMl).roundToInt(), tween(520, easing = FastOutSlowInEasing), label = "kpi_tr")
    val avg by animateIntAsState(unit.convert(stats.averagePgMl).roundToInt(), tween(520, easing = FastOutSlowInEasing), label = "kpi_avg")
    val inTarget by animateIntAsState(stats.percentInTarget.roundToInt(), tween(520, easing = FastOutSlowInEasing), label = "kpi_tgt")
    val swing = if (stats.swingRatio > 0.1) String.format("%.1f×", stats.swingRatio) else "—"
    val nextDays = stats.nextDoseInDays?.let {
        when {
            it < 0.05 -> "NOW"
            it < 1.0 -> "${(it * 24).roundToInt()}h"
            else -> "${fmtCompact(it)}d"
        }
    } ?: "—"
    val nextSub = if (stats.nextDoseEster != null && stats.nextDoseMg != null) {
        "${fmtCompact(stats.nextDoseMg)}mg ${stats.nextDoseEster.shortCode}"
    } else "NONE"

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(p.bgPanel)
            .border(1.dp, p.border, shape)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            KpiCell("PEAK", "$peak", unit.label, false, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(74.dp).background(p.border))
            KpiCell("TROUGH", "$trough", unit.label, false, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(74.dp).background(p.border))
            KpiCell("AVERAGE", "$avg", unit.label, true, Modifier.weight(1f))
        }
        HorizontalDivider(thickness = 1.dp, color = p.border)
        Row(modifier = Modifier.fillMaxWidth()) {
            KpiCell("SWING", swing, "PEAK÷TROUGH", false, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(74.dp).background(p.border))
            KpiCell("IN TARGET", "$inTarget%", "OF CYCLE", false, Modifier.weight(1f))
            Box(Modifier.width(1.dp).height(74.dp).background(p.border))
            KpiCell("NEXT DOSE", nextDays, nextSub, false, Modifier.weight(1f))
        }
        stats.singleDoseProfile?.let { prof ->
            HorizontalDivider(thickness = 1.dp, color = p.border)
            Text(
                text = "one ${prof.ester.shortCode} dose peaks after ~${fmtCompact(prof.timeToPeakDays)}d, " +
                    "then takes ~${fmtCompact(prof.halfLifeAfterPeakDays)}d to drop by half.",
                color = p.textMuted,
                fontFamily = FontFamily.Monospace,
                fontSize = 9.5.sp,
                lineHeight = 14.sp,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
            )
        }
    }
}

@Composable
private fun KpiCell(label: String, value: String, sub: String, highlight: Boolean, modifier: Modifier) {
    val p = LocalPhosphorPalette.current
    Column(
        modifier = modifier
            .background(if (highlight) p.accentMuted.copy(alpha = 0.35f) else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, letterSpacing = 1.sp)
        Text(value, color = if (highlight) p.accent else p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 19.sp, maxLines = 1)
        Text(sub, color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Optional ultra-subtle CRT scanlines overlay (opt-in from Settings). */
@Composable
fun ScanlineOverlay(enabled: Boolean, modifier: Modifier = Modifier) {
    if (!enabled) return
    val p = LocalPhosphorPalette.current
    Canvas(modifier = modifier.fillMaxSize()) {
        val col = if (p.isLight) Color.Black.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.14f)
        var y = 0f
        while (y < size.height) {
            drawLine(color = col, start = Offset(0f, y), end = Offset(size.width, y), strokeWidth = 1f)
            y += 4f
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChipFlowRow(
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 7.dp,
    verticalGap: Dp = 7.dp,
    content: @Composable () -> Unit
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalGap),
        verticalArrangement = Arrangement.spacedBy(verticalGap)
    ) {
        content()
    }
}

fun fmtCompact(v: Double): String =
    if (abs(v - v.roundToInt()) < 0.05) v.roundToInt().toString()
    else String.format("%.1f", v)

fun fmtNum(v: Double, decimals: Int = 2): String = String.format("%.${decimals}f", v)
