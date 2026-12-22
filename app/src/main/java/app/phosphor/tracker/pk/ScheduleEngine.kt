package app.phosphor.tracker.pk

import app.phosphor.tracker.data.InjectionEntity
import app.phosphor.tracker.data.RegimenBlockEntity
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.math.max

/**
 * Unifies actual logged/skipped injection events with repeating & single-dose regimen blocks.
 *
 * Key guarantees requested by the user:
 * - Every actual logged shot keeps its own exact timestamp, ester, dose, and optional
 *   `overrideNextIntervalDays` (e.g., logging a one-off EV shot inside an EEn plan and setting
 *   the next gap to 2 days!).
 * - Missing/delaying a shot by 1 day cleanly re-anchors future projected shots when
 *   `ScheduleAnchorMode.REANCHOR` is enabled (or keeps fixed calendar dates in `FIXED` mode).
 */
object ScheduleEngine {

    data class BuildResult(
        val allEvents: List<DoseEvent>,
        val steadyStateSpecs: List<PkEngine.SteadyStateSpec>,
        val nextScheduledEvent: DoseEvent?,
        val primaryIntervalDays: Double,
        val primaryEster: EsterType,
        val primaryDoseMg: Double
    )

    fun startEpochMs(
        startDateIso: String,
        hour: Int,
        minute: Int,
        zone: ZoneId = ZoneId.systemDefault()
    ): Long {
        val date = runCatching { LocalDate.parse(startDateIso) }.getOrElse { LocalDate.now() }
        return date.atTime(LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59)))
            .atZone(zone)
            .toInstant()
            .toEpochMilli()
    }

    fun dayOffsetOf(timestampMs: Long, startMs: Long): Double =
        (timestampMs - startMs) / PkEngine.MS_PER_DAY

    fun timestampOfDay(dayOffset: Double, startMs: Long): Long =
        startMs + (dayOffset * PkEngine.MS_PER_DAY).toLong()

    fun buildTimeline(
        blocks: List<RegimenBlockEntity>,
        actuals: List<InjectionEntity>,
        startMs: Long,
        horizonDays: Double = 400.0,
        anchorMode: ScheduleAnchorMode = ScheduleAnchorMode.REANCHOR,
        nowMs: Long = System.currentTimeMillis()
    ): BuildResult {
        val actualSorted = actuals.sortedBy { it.timestampMs }
        val actualEvents = actualSorted.map { item ->
            val ester = EsterType.fromNameSafe(item.esterName)
            DoseEvent(
                id = item.id,
                dayOffset = dayOffsetOf(item.timestampMs, startMs),
                timestampMs = item.timestampMs,
                ester = ester,
                doseMg = item.doseMg,
                isProjected = false,
                isSkipped = item.status == "SKIPPED",
                isOneOffOverride = item.isOneOffOverride,
                overrideNextIntervalDays = item.overrideNextIntervalDays,
                siteId = item.siteId,
                label = item.notes.ifBlank { null }
            )
        }

        val repeatingBlocks = blocks.filter { it.isRepeating }.sortedBy { it.fromDay }
        val singleBlocks = blocks.filter { !it.isRepeating }.sortedBy { it.fromDay }

        val primaryBlock = repeatingBlocks.lastOrNull()
        val primaryEster = primaryBlock?.let { EsterType.fromNameSafe(it.esterName) } ?: EsterType.EV_IM
        val primaryInterval = primaryBlock?.intervalDays?.coerceAtLeast(0.25) ?: 5.0
        val primaryDose = primaryBlock?.doseMg ?: 5.0

        val projected = mutableListOf<DoseEvent>()

        // 1. Add explicit single-dose blocks (skip if an actual dose already sits within 0.35d of same ester)
        for (sb in singleBlocks) {
            val sbEster = EsterType.fromNameSafe(sb.esterName)
            val alreadyLogged = actualEvents.any {
                !it.isSkipped && it.ester == sbEster && kotlin.math.abs(it.dayOffset - sb.fromDay) < 0.35
            }
            if (!alreadyLogged && sb.fromDay <= horizonDays) {
                projected.add(
                    DoseEvent(
                        id = -1000L - sb.id,
                        dayOffset = sb.fromDay,
                        timestampMs = timestampOfDay(sb.fromDay, startMs),
                        ester = sbEster,
                        doseMg = sb.doseMg,
                        isProjected = true,
                        isOneOffOverride = true,
                        label = sb.label.ifBlank { "Single ${sbEster.shortCode}" }
                    )
                )
            }
        }

        // 2. Project repeating blocks forward!
        val lastLogged = actualSorted.lastOrNull { it.status == "LOGGED" }
        val lastLoggedDay = lastLogged?.let { dayOffsetOf(it.timestampMs, startMs) }
        val lastAnyDay = actualSorted.lastOrNull()?.let { dayOffsetOf(it.timestampMs, startMs) }

        for ((blockIdx, block) in repeatingBlocks.withIndex()) {
            val ester = EsterType.fromNameSafe(block.esterName)
            val interval = block.intervalDays.coerceAtLeast(0.25)
            val stopDay = block.stopOnDay ?: horizonDays
            val isPrimary = (block.id == primaryBlock?.id)

            // Determine anchor for future projection of this block
            if (isPrimary && lastLogged != null && lastLoggedDay != null) {
                val useReanchor = (anchorMode == ScheduleAnchorMode.REANCHOR && lastLogged.reanchorFromHere) ||
                    lastLogged.overrideNextIntervalDays != null

                if (useReanchor) {
                    val firstGap = lastLogged.overrideNextIntervalDays?.coerceAtLeast(0.25) ?: interval
                    var nextDay = max(lastLoggedDay + firstGap, block.fromDay)
                    var step = 0
                    while (nextDay <= stopDay && step < 400) {
                        val conflictsWithFutureLogged = actualEvents.any {
                            kotlin.math.abs(it.dayOffset - nextDay) < 0.25
                        }
                        if (!conflictsWithFutureLogged) {
                            projected.add(
                                DoseEvent(
                                    id = -(blockIdx + 1) * 10_000L - step,
                                    dayOffset = nextDay,
                                    timestampMs = timestampOfDay(nextDay, startMs),
                                    ester = ester,
                                    doseMg = block.doseMg,
                                    isProjected = true
                                )
                            )
                        }
                        nextDay += interval
                        step++
                    }
                    continue
                }
            }

            // Fixed-calendar projection (fills days after last logged or full range if no actuals yet)
            var d = block.fromDay
            var step = 0
            while (d <= stopDay && step < 600) {
                val ts = timestampOfDay(d, startMs)
                val sameDayActualExists = actualEvents.any {
                    kotlin.math.abs(it.dayOffset - d) < 0.45 &&
                        (it.ester == ester || isPrimary)
                }
                val isAfterHistory = lastAnyDay == null || d > lastAnyDay + 0.35 || !isPrimary
                if (!sameDayActualExists && (isAfterHistory || ts >= nowMs - (PkEngine.MS_PER_DAY * 0.5).toLong())) {
                    val dose = if (step == 0 && block.firstDoseMg != null && block.firstDoseMg > 0) block.firstDoseMg else block.doseMg
                    projected.add(
                        DoseEvent(
                            id = -(blockIdx + 1) * 10_000L - step,
                            dayOffset = d,
                            timestampMs = ts,
                            ester = ester,
                            doseMg = dose,
                            isProjected = true
                        )
                    )
                }
                d += interval
                step++
            }
        }

        val allEvents = (actualEvents + projected).sortedBy { it.dayOffset }

        // Steady-state anchor aligns cleanly with last projected/actual phase!
        val ssSpecs = repeatingBlocks.map { block ->
            val anchor = if (block.id == primaryBlock?.id && lastLoggedDay != null && anchorMode == ScheduleAnchorMode.REANCHOR) {
                lastLoggedDay + (lastLogged.overrideNextIntervalDays ?: block.intervalDays)
            } else {
                block.fromDay
            }
            PkEngine.SteadyStateSpec(
                anchorDay = anchor,
                ester = EsterType.fromNameSafe(block.esterName),
                doseMg = block.doseMg,
                intervalDays = block.intervalDays.coerceAtLeast(0.25)
            )
        }

        // Next due dose: earliest projected dose (can even be slightly in the past if overdue!)
        val lastLoggedMs = lastLogged?.timestampMs ?: Long.MIN_VALUE
        val nextScheduled = projected
            .filter { !it.isSkipped && it.timestampMs > lastLoggedMs + 3_600_000L }
            .minByOrNull { it.timestampMs }

        return BuildResult(
            allEvents = allEvents,
            steadyStateSpecs = ssSpecs,
            nextScheduledEvent = nextScheduled,
            primaryIntervalDays = primaryInterval,
            primaryEster = primaryEster,
            primaryDoseMg = primaryDose
        )
    }

    /** Formats a LocalDate derived from epoch ms. */
    fun localDateOf(timestampMs: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(timestampMs).atZone(zone).toLocalDate()
}
