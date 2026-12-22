package app.phosphor.tracker.pk

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

enum class ReminderRuleType(val label: String) {
    ONCE("One-time"),
    SPECIFIC_DATES("Picked dates"),
    DAILY("Daily"),
    EVERY_N_DAYS("Every N days"),
    WEEKLY("Weekly (days)"),
    MONTHLY_DAY("Monthly (day #)"),
    MONTHLY_LAST_DAY("Monthly (last day)"),
    MONTHLY_NTH_WEEKDAY("Monthly (Nth weekday)"),
    YEARLY("Yearly"),
    RELATIVE_TO_SHOT("Relative to shot day")
}

data class CustomReminderRule(
    val id: Long,
    val title: String,
    val note: String,
    val category: String,
    val ruleType: ReminderRuleType,
    val hour: Int,
    val minute: Int,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val intervalDays: Int,
    val weekdaysCsv: String,       // "1,4" (ISO 1=Mon..7=Sun)
    val monthDay: Int,             // 1..31
    val nthWeek: Int,              // 1..5 (-1 for last)
    val nthWeekday: Int,           // 1=Mon..7=Sun
    val specificDatesCsv: String,  // "2026-12-25,2027-01-10"
    val relativeOffsetDays: Int,   // e.g. -1 = 1 day before next shot, 0 = shot day, +2 = 2 days after
    val isEnabled: Boolean,
    val isDiscreet: Boolean,
    val lastCompletedDate: LocalDate?
)

/**
 * Computes exact upcoming trigger dates & timestamps for any CustomReminderRule.
 * Supports once/month, exact picked dates, every N days, weekly weekdays, Nth weekday,
 * yearly, and shot-relative rules!
 */
object ReminderEngine {

    fun parseSpecificDates(csv: String): List<LocalDate> = csv
        .split(",")
        .mapNotNull { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }
        .distinct()
        .sorted()

    fun parseWeekdays(csv: String): Set<Int> = csv
        .split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it in 1..7 }
        .toSet()

    fun occursOnDate(
        rule: CustomReminderRule,
        date: LocalDate,
        upcomingShotDates: Set<LocalDate> = emptySet()
    ): Boolean {
        if (!rule.isEnabled) return false
        if (date.isBefore(rule.startDate) && rule.ruleType != ReminderRuleType.SPECIFIC_DATES && rule.ruleType != ReminderRuleType.RELATIVE_TO_SHOT) {
            return false
        }
        if (rule.endDate != null && date.isAfter(rule.endDate)) return false

        return when (rule.ruleType) {
            ReminderRuleType.ONCE -> date == rule.startDate
            ReminderRuleType.SPECIFIC_DATES -> date in parseSpecificDates(rule.specificDatesCsv)
            ReminderRuleType.DAILY -> true
            ReminderRuleType.EVERY_N_DAYS -> {
                val n = rule.intervalDays.coerceAtLeast(1).toLong()
                val diff = java.time.temporal.ChronoUnit.DAYS.between(rule.startDate, date)
                diff >= 0 && diff % n == 0L
            }
            ReminderRuleType.WEEKLY -> {
                val days = parseWeekdays(rule.weekdaysCsv)
                date.dayOfWeek.value in days
            }
            ReminderRuleType.MONTHLY_DAY -> {
                val maxDay = YearMonth.from(date).lengthOfMonth()
                val target = rule.monthDay.coerceIn(1, maxDay)
                date.dayOfMonth == target
            }
            ReminderRuleType.MONTHLY_LAST_DAY -> date.dayOfMonth == YearMonth.from(date).lengthOfMonth()
            ReminderRuleType.MONTHLY_NTH_WEEKDAY -> {
                val dow = java.time.DayOfWeek.of(rule.nthWeekday.coerceIn(1, 7))
                val target = if (rule.nthWeek < 0) {
                    date.with(TemporalAdjusters.lastInMonth(dow))
                } else {
                    date.with(TemporalAdjusters.dayOfWeekInMonth(rule.nthWeek.coerceIn(1, 5), dow))
                }
                date == target
            }
            ReminderRuleType.YEARLY -> {
                date.monthValue == rule.startDate.monthValue &&
                    date.dayOfMonth == rule.startDate.dayOfMonth.coerceAtMost(YearMonth.from(date).lengthOfMonth())
            }
            ReminderRuleType.RELATIVE_TO_SHOT -> {
                val targetShotDate = date.minusDays(rule.relativeOffsetDays.toLong())
                targetShotDate in upcomingShotDates
            }
        }
    }

    fun nextTriggerAfter(
        rule: CustomReminderRule,
        afterMs: Long,
        zone: ZoneId = ZoneId.systemDefault(),
        upcomingShotDates: Set<LocalDate> = emptySet()
    ): Long? {
        if (!rule.isEnabled) return null
        val afterDt = Instant.ofEpochMilli(afterMs).atZone(zone).toLocalDateTime()
        val startDate = afterDt.toLocalDate()
        val time = LocalTime.of(rule.hour.coerceIn(0, 23), rule.minute.coerceIn(0, 59))

        // Fast-path specific dates
        if (rule.ruleType == ReminderRuleType.SPECIFIC_DATES) {
            return parseSpecificDates(rule.specificDatesCsv)
                .map { LocalDateTime.of(it, time) }
                .firstOrNull { it.isAfter(afterDt) }
                ?.atZone(zone)?.toInstant()?.toEpochMilli()
        }

        // Scan up to 400 days forward (handles yearly/monthly/relative cleanly)
        for (i in 0L..400L) {
            val d = startDate.plusDays(i)
            if (occursOnDate(rule, d, upcomingShotDates)) {
                val candidate = LocalDateTime.of(d, time)
                if (candidate.isAfter(afterDt)) {
                    return candidate.atZone(zone).toInstant().toEpochMilli()
                }
            }
        }
        return null
    }

    fun summarizeRule(rule: CustomReminderRule): String {
        val timeStr = String.format("%02d:%02d", rule.hour, rule.minute)
        val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val core = when (rule.ruleType) {
            ReminderRuleType.ONCE -> "Once on ${rule.startDate}"
            ReminderRuleType.SPECIFIC_DATES -> {
                val dates = parseSpecificDates(rule.specificDatesCsv)
                if (dates.size <= 2) "Dates: ${dates.joinToString(", ")}" else "${dates.size} picked dates"
            }
            ReminderRuleType.DAILY -> "Every day"
            ReminderRuleType.EVERY_N_DAYS -> "Every ${rule.intervalDays}d"
            ReminderRuleType.WEEKLY -> {
                val ds = parseWeekdays(rule.weekdaysCsv).sorted().map { dayNames[it - 1] }
                "Weekly: ${ds.joinToString("/")}"
            }
            ReminderRuleType.MONTHLY_DAY -> "Monthly on day ${rule.monthDay}"
            ReminderRuleType.MONTHLY_LAST_DAY -> "Monthly (last day)"
            ReminderRuleType.MONTHLY_NTH_WEEKDAY -> {
                val ord = when (rule.nthWeek) {
                    1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"; 4 -> "4th"; 5 -> "5th"; else -> "Last"
                }
                "Monthly ($ord ${dayNames[(rule.nthWeekday - 1).coerceIn(0, 6)]})"
            }
            ReminderRuleType.YEARLY -> "Yearly (${rule.startDate.month.name.take(3)} ${rule.startDate.dayOfMonth})"
            ReminderRuleType.RELATIVE_TO_SHOT -> when {
                rule.relativeOffsetDays < 0 -> "${-rule.relativeOffsetDays}d before shot"
                rule.relativeOffsetDays == 0 -> "On shot day"
                else -> "${rule.relativeOffsetDays}d after shot"
            }
        }
        return "$core · $timeStr"
    }
}
