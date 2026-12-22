package app.phosphor.tracker.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.phosphor.tracker.R
import app.phosphor.tracker.data.CounterFormat
import app.phosphor.tracker.data.InjectionEntity
import app.phosphor.tracker.notif.NotificationScheduler.toRule
import app.phosphor.tracker.pk.PkEngine
import app.phosphor.tracker.pk.ReminderEngine
import app.phosphor.tracker.pk.ScheduleEngine
import java.time.LocalDate
import java.time.LocalTime
import java.time.Period
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Uncluttered, spacious, editorial-style command hero inspired directly by the
 * user's reference screenshots — frosted glass over atmospheric scene artwork,
 * bold two-tone headline, flip-tile day counter, zero anime by default (strictly opt-in!).
 */
@Composable
fun HomeScreen(
    state: PhosphorUiState,
    vm: PhosphorViewModel,
    onOpenCheckIn: () -> Unit,
    onOpenCheckInFor: (Long) -> Unit,
    onOpenLevels: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenSchedule: () -> Unit,
    onCelebrate: (ConfettiPalette, String?) -> Unit
) {
    val p = LocalPhosphorPalette.current
    val prefs = state.prefs
    val scroll = rememberScrollState()

    if (!prefs.seeded) return

    if (state.blocks.isEmpty() && state.injections.none { it.status == "LOGGED" }) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp)
        ) {
            TerminalPanel(title = "SET UP YOUR SCHEDULE") {
                Text("Add your schedule or import a backup to get started.", color = p.textSecondary)
                Spacer(Modifier.height(12.dp))
                PhosphorButton("OPEN LOG", onClick = onOpenSchedule)
            }
        }
        return
    }

    val startDate = runCatching { LocalDate.parse(prefs.startDateIso) }.getOrElse { LocalDate.now() }
    val elapsedMs = max(0L, state.nowMs - state.startMs)
    val totalDays = elapsedMs / 86_400_000L
    val remH = (elapsedMs / 3_600_000L) % 24L
    val remM = (elapsedMs / 60_000L) % 60L
    val remS = (elapsedMs / 1_000L) % 60L
    val period = Period.between(startDate, LocalDate.now())

    val subElapsed = when (prefs.counterFormat) {
        CounterFormat.HMS -> String.format("%02d:%02d:%02d", remH, remM, remS)
        CounterFormat.YMD -> "${period.years}y ${period.months}m ${period.days}d"
        CounterFormat.WKD -> "${totalDays / 7}w ${totalDays % 7}d"
        CounterFormat.DECIMAL -> String.format("%.2f days", elapsedMs / PkEngine.MS_PER_DAY)
    }

    val tl = state.timeline
    val nextEv = tl?.nextScheduledEvent
    val diffHours = nextEv?.let { (it.timestampMs - state.nowMs) / PkEngine.MS_PER_HOUR }
    val isDueToday = diffHours != null && diffHours in -12.0..18.0
    val isOverdue = diffHours != null && diffHours < -12.0
    val isSnoozed = prefs.snoozedUntilMs > state.nowMs

    val statusText = when {
        isSnoozed -> "SNOOZED"
        isOverdue -> "OVERDUE"
        isDueToday -> "DUE TODAY"
        nextEv != null -> "ON TRACK"
        else -> "IDLE"
    }
    val statusColor = when {
        isOverdue -> p.danger
        isDueToday || isSnoozed -> p.warn
        else -> p.accent
    }

    val activeVial = state.vials.firstOrNull { it.isActive }
    val drawHint = nextEv?.let { ev ->
        activeVial?.takeIf { it.concentrationMgMl > 0 }?.let {
            "${String.format("%.3f", ev.doseMg / it.concentrationMgMl)} mL"
        }
    }

    val estVal = prefs.unit.convert(state.currentLevelPgMl).roundToInt()
    val ratePerDay = prefs.unit.convert(state.currentRatePgMlPerDay).roundToInt()
    val trendArrow = when {
        state.currentRatePgMlPerDay > 10.0 -> "↑"
        state.currentRatePgMlPerDay < -10.0 -> "↓"
        else -> "→"
    }

    val cycleInterval = tl?.primaryIntervalDays ?: 5.0
    val lastLogged = state.injections.filter { it.status == "LOGGED" }.maxByOrNull { it.timestampMs }
    val hoursSinceLast = lastLogged?.let { (state.nowMs - it.timestampMs) / PkEngine.MS_PER_HOUR }
    val loggedCount = state.injections.count { it.status == "LOGGED" }
    val cycleProgress = lastLogged?.let {
        val elapsedSince = (state.nowMs - it.timestampMs) / PkEngine.MS_PER_DAY
        (elapsedSince / max(0.25, cycleInterval)).toFloat().coerceIn(0f, 1f)
    } ?: 0f

    var dismissedMomentId by remember { mutableStateOf<String?>(null) }
    var counterTaps by remember { mutableIntStateOf(0) }
    var vialTaps by remember { mutableIntStateOf(0) }
    val moment = remember(LocalDate.now(), LocalTime.now().hour, totalDays, loggedCount, isDueToday, isOverdue, (hoursSinceLast ?: -1.0).toInt()) {
        LivingEvents.evaluate(
            today = LocalDate.now(),
            nowTime = LocalTime.now(),
            totalDaysOnHrt = totalDays,
            loggedCount = loggedCount,
            isDueToday = isDueToday,
            isOverdue = isOverdue,
            hoursSinceLastShot = hoursSinceLast
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (moment != null && moment.id != dismissedMomentId) {
            LivingMomentBanner(
                moment = moment,
                onTap = { onCelebrate(moment.palette, moment.message) },
                onDismiss = { dismissedMomentId = moment.id },
                modifier = Modifier.staggeredEnter(0)
            )
        }
        // 1. SIGNATURE HERO CARD — staggered entrance + live breathing PulseDot!
        TerminalPanel(modifier = Modifier.staggeredEnter(0), contentPadding = 20.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Left: headline & status (plus opt-in pixel mascot ONLY when enabled in Settings!)
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (prefs.mascotOptIn) {
                        val bobInf = rememberInfiniteTransition(label = "mascot_bob")
                        val bobY = bobInf.animateFloat(
                            initialValue = 0f,
                            targetValue = -6f,
                            animationSpec = infiniteRepeatable(
                                tween(1900, easing = FastOutSlowInEasing),
                                RepeatMode.Reverse
                            ),
                            label = "bobY"
                        )
                        Image(
                            painter = painterResource(id = R.drawable.mascot_pixel),
                            contentDescription = "Optional pixel companion",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(width = 76.dp, height = 98.dp)
                                .offset(y = bobY.value.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable {
                                val next = CounterFormat.entries[(CounterFormat.entries.indexOf(prefs.counterFormat) + 1) % CounterFormat.entries.size]
                                vm.updatePrefs { it.copy(counterFormat = next) }
                            }
                        ) {
                            PulseDot(color = statusColor, dotSize = 5.dp)
                            AnimatedContent(
                                targetState = "$statusText · $subElapsed",
                                transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                                label = "sub_elapsed"
                            ) { txt ->
                                Text(
                                    txt,
                                    color = p.textMuted,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 10.sp,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                        Text(
                            "DAYS ON HRT,",
                            color = p.textPrimary,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            if (isDueToday) "DOSE DUE NOW"
                            else if (isOverdue) "DOSE OVERDUE"
                            else "SINCE ${startDate.format(DateTimeFormatter.ofPattern("dd MMM")).uppercase()}",
                            color = if (isOverdue) p.danger else p.accent,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            letterSpacing = 1.sp
                        )
                    }
                }

                Spacer(Modifier.width(10.dp))

                // Right: crisp flip-tile day counter (tap to cycle format; 5th tap = Easter egg!)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.clickable {
                        val next = CounterFormat.entries[(CounterFormat.entries.indexOf(prefs.counterFormat) + 1) % CounterFormat.entries.size]
                        vm.updatePrefs { it.copy(counterFormat = next) }
                        counterTaps++
                        if (counterTaps % 5 == 0) {
                            val quip = LivingEvents.COUNTER_QUIPS[(counterTaps / 5 - 1) % LivingEvents.COUNTER_QUIPS.size]
                            onCelebrate(ConfettiPalette.DEFAULT, quip)
                        }
                    }
                ) {
                    FlipCounterDigits(value = totalDays.toString().padStart(2, '0'))
                    Text("DAYS", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 8.5.sp, letterSpacing = 1.2.sp)
                }
            }

            Spacer(Modifier.height(16.dp))

            // Primary spacious CTA buttons (1 filled accent + 1-2 clean bordered ghost buttons)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PhosphorButton(
                    text = if (isDueToday || isOverdue) "✓ LOG SHOT NOW" else "LOG INJECTION",
                    onClick = onOpenCheckIn,
                    accentOverride = if (isOverdue) p.danger else p.accent,
                    modifier = Modifier.weight(1.3f)
                )
                PhosphorOutlineButton(
                    text = "LEVELS",
                    onClick = onOpenLevels,
                    modifier = Modifier.weight(0.9f)
                )
            }
        }

        // 2. ACTIONABLE CHECK-IN STRIP (only urgent/bright when due or overdue — clean & quiet otherwise!)
        if (nextEv != null) {
            val nextDateStr = ScheduleEngine.localDateOf(nextEv.timestampMs).format(DateTimeFormatter.ofPattern("EEE dd MMM"))
            val countdownStr = when {
                diffHours == null -> ""
                diffHours < -1.0 -> "${fmtCompact(abs(diffHours) / 24.0)}d overdue"
                diffHours < 1.0 -> "due right now"
                diffHours < 24.0 -> "in ${fmtCompact(diffHours)}h"
                else -> "in ${fmtCompact(diffHours / 24.0)}d"
            }
            val borderBreath = if (isDueToday || isOverdue) {
                val bInf = rememberInfiniteTransition(label = "due_border")
                val bA = bInf.animateFloat(0.45f, 1.0f, infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bA")
                statusColor.copy(alpha = bA.value)
            } else p.border
            val smoothProg = animateFloatAsState(cycleProgress, tween(700, easing = FastOutSlowInEasing), label = "cyc_prog")
            TerminalPanel(
                title = "NEXT DOSE · $nextDateStr",
                modifier = Modifier.staggeredEnter(1),
                leadingDot = isDueToday || isOverdue,
                dotColor = statusColor,
                borderColor = borderBreath,
                trailing = {
                    Text(countdownStr.uppercase(), color = statusColor, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 9.5.sp)
                },
                contentPadding = 16.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenCheckInFor(nextEv.timestampMs) },
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "${fmtCompact(nextEv.doseMg)}mg ${nextEv.ester.shortCode} · ${nextEv.ester.route}${drawHint?.let { " · $it" } ?: ""}",
                            color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 14.sp
                        )
                        Text(
                            "tap to log, move date, or swap ester",
                            color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp
                        )
                    }
                    if (!prefs.mascotOptIn) {
                        Box(
                            modifier = Modifier.clickable {
                                val quip = LivingEvents.VIAL_QUIPS[vialTaps % LivingEvents.VIAL_QUIPS.size]
                                vialTaps++
                                vm.flashBanner(quip)
                            }
                        ) {
                            PixelVialEmblem(size = 40.dp)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("CYCLE PROGRESS", color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                    Text("${(cycleProgress * 100).roundToInt()}%", color = p.textSecondary, fontFamily = FontFamily.Monospace, fontSize = 9.sp)
                }
                Spacer(Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { smoothProg.value },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(1.dp)),
                    color = statusColor,
                    trackColor = p.bgInput,
                    gapSize = 0.dp,
                    drawStopIndicator = {}
                )
                if (isDueToday || isOverdue) {
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PhosphorOutlineButton("SNOOZE 1H", onClick = { vm.snoozeShot(3_600_000L, "1h") }, modifier = Modifier.weight(1f))
                        PhosphorOutlineButton("SKIP", onClick = {
                            vm.logInjection(
                                InjectionEntity(
                                    timestampMs = System.currentTimeMillis(),
                                    esterName = nextEv.ester.name,
                                    doseMg = nextEv.doseMg,
                                    route = nextEv.ester.route,
                                    status = "SKIPPED",
                                    reanchorFromHere = false,
                                    notes = "Skipped from home"
                                )
                            )
                        }, accentColor = p.warn, modifier = Modifier.weight(0.7f))
                    }
                }
            }
        }

        // 3. HUGE CLEAN LEVELS PREVIEW CARD
        TerminalPanel(
            title = "ESTIMATED E2",
            modifier = Modifier.staggeredEnter(2),
            trailing = {
                Text(
                    "$estVal ${prefs.unit.label} $trendArrow",
                    color = p.accent, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp
                )
            },
            contentPadding = 10.dp
        ) {
            state.simulation?.let { sim ->
                Box(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenLevels)) {
                    LevelsPhosphorChart(
                        sim = sim,
                        startMs = state.startMs,
                        unit = prefs.unit,
                        targetLowPgMl = prefs.targetLowPgMl,
                        targetHighPgMl = prefs.targetHighPgMl,
                        showTarget = prefs.showTarget,
                        showSteadyState = prefs.showSteadyState,
                        showUncertainty = true,
                        showPeaksAndTroughs = true,
                        showHrtDays = true,
                        showMenstrualCycle = false,
                        showLabs = true,
                        showDepotStack = false,
                        labs = state.labPoints,
                        chartHeight = 250.dp,
                        interactive = false
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "slope ${if (ratePerDay >= 0) "+" else ""}$ratePerDay ${prefs.unit.label}/day · tap to expand & zoom",
                    color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
        }

        // 4. SPACIOUS UPCOMING REMINDERS (clean hairline-divided rows, just like the listings table!)
        val upcoming = state.reminders
            .filter { it.isEnabled }
            .mapNotNull { r ->
                ReminderEngine.nextTriggerAfter(r.toRule(), state.nowMs - 3_600_000L, upcomingShotDates = state.shotDates)?.let { r to it }
            }
            .sortedBy { it.second }
            .take(3)

        TerminalPanel(
            title = "UPCOMING REMINDERS",
            modifier = Modifier.staggeredEnter(3),
            trailing = {
                Text(
                    "MANAGE →",
                    color = p.accent, fontFamily = FontFamily.Monospace, fontSize = 9.5.sp,
                    modifier = Modifier.clickable(onClick = onOpenReminders)
                )
            },
            contentPadding = 0.dp
        ) {
            if (upcoming.isEmpty()) {
                Text(
                    "No reminders set. Add monthly, specific-date, or shot-relative reminders anytime.",
                    color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 10.sp,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                upcoming.forEachIndexed { idx, (r, ts) ->
                    val d = ScheduleEngine.localDateOf(ts)
                    val diff = ChronoUnit.DAYS.between(LocalDate.now(), d)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(5.dp).background(p.accent))
                                Text(r.title, color = p.textPrimary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp)
                            }
                            Text(
                                "${ReminderEngine.summarizeRule(r.toRule())} · ${d.format(DateTimeFormatter.ofPattern("dd MMM"))} (${if (diff <= 0) "today" else "${diff}d"})",
                                color = p.textMuted, fontFamily = FontFamily.Monospace, fontSize = 9.sp,
                                modifier = Modifier.padding(start = 13.dp)
                            )
                        }
                        SquareToggleChip("DONE", r.lastCompletedDateIso == LocalDate.now().toString(), { vm.markReminderDoneToday(r) })
                    }
                    if (idx < upcoming.lastIndex) HorizontalDivider(color = p.border)
                }
            }
        }

        Spacer(Modifier.height(64.dp))
    }
}
