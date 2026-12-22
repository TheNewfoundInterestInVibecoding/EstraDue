package app.phosphor.tracker.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.phosphor.tracker.pk.ChartRange
import app.phosphor.tracker.pk.LevelUnit
import app.phosphor.tracker.pk.ScheduleAnchorMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.phosphorDataStore by preferencesDataStore(name = "phosphor_prefs")

enum class PhosphorThemeMode(
    val label: String,
    val subtitle: String,
    val isLight: Boolean = false
) {
    SAKURA("SAKURA", "Blossoms · dusk petals"),
    FOREST("FOREST", "Emerald · misty pines"),
    MIDNIGHT("MIDNIGHT", "Pixel city · rain"),
    WINTER("WINTER", "Pixel cabin · snow"),
    DAYLIGHT("DAYLIGHT", "Pixel city · light", isLight = true),
    SUNSET("SUNSET", "Golden dusk · skyline"),
    OCEAN("OCEAN", "Deep sea · lighthouse"),
    CRIMSON("CRIMSON", "Blood alley · embers")
}

enum class CounterFormat(val label: String) {
    HMS("D:H:M:S"),
    YMD("Y/M/D"),
    WKD("WK+D"),
    DECIMAL("DAYS")
}

enum class DiscreetIconAlias(val label: String, val classSuffix: String) {
    PHOSPHOR("EstraDue", ".MainActivity"),
    ROUTINE("Routine", ".AliasRoutine"),
    CYCLE_LOG("CycleLog", ".AliasCycleLog")
}

data class AppPreferences(
    val seeded: Boolean = false,
    val startDateIso: String = java.time.LocalDate.now().toString(),
    val regimenName: String = "my regimen",
    val defaultHour: Int = 9,
    val defaultMinute: Int = 0,
    val unit: LevelUnit = LevelUnit.PG_ML,
    val chartRange: ChartRange = ChartRange.D60,
    val targetLowPgMl: Double = 100.0,
    val targetHighPgMl: Double = 200.0,
    val calibrationFactor: Double = 1.0,
    val anchorMode: ScheduleAnchorMode = ScheduleAnchorMode.REANCHOR,
    val themeMode: PhosphorThemeMode = PhosphorThemeMode.FOREST,
    val counterFormat: CounterFormat = CounterFormat.HMS,
    val showTarget: Boolean = true,
    val showSteadyState: Boolean = true,
    val showUncertainty: Boolean = true,
    val showPeaksAndTroughs: Boolean = true,
    val showHrtDays: Boolean = true,
    val showMenstrualCycle: Boolean = false,
    val showRateOfChange: Boolean = true,
    val showLabs: Boolean = true,
    val showDepotStack: Boolean = false,
    val scanlinesEnabled: Boolean = false,
    val glowIntensity: Double = 0.85,
    val ambientBgEnabled: Boolean = true,
    val particlesEnabled: Boolean = true,
    val blurLevel: Int = 1,                    // 0=SHARP, 1=SOFT (default), 2=DREAMY
    val reduceMotion: Boolean = false,
    val mascotOptIn: Boolean = false,          // STRICTLY OFF by default per user request!
    val hapticsEnabled: Boolean = true,
    val shotRemindersEnabled: Boolean = true,
    val overdueNudgeHours: Int = 3,
    val quietStartHour: Int = 23,
    val quietEndHour: Int = 7,
    val discreetNotifications: Boolean = false,
    val biometricLockEnabled: Boolean = false, // OPT-IN per user request!
    val secureScreenEnabled: Boolean = false,
    val iconAlias: DiscreetIconAlias = DiscreetIconAlias.PHOSPHOR,
    val snoozedUntilMs: Long = 0L,
    val checklistDoneCsv: String = "",
    val autoDecrementVial: Boolean = true,
    val autoDecrementSupplies: Boolean = true,
    val disclaimerDismissed: Boolean = false
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val SEEDED = booleanPreferencesKey("seeded")
        val START_DATE = stringPreferencesKey("start_date_iso")
        val REGIMEN_NAME = stringPreferencesKey("regimen_name")
        val DEF_HOUR = intPreferencesKey("default_hour")
        val DEF_MIN = intPreferencesKey("default_minute")
        val UNIT = stringPreferencesKey("unit")
        val RANGE = stringPreferencesKey("chart_range")
        val TARGET_LOW = doublePreferencesKey("target_low")
        val TARGET_HIGH = doublePreferencesKey("target_high")
        val CALIBRATION = doublePreferencesKey("calibration")
        val ANCHOR_MODE = stringPreferencesKey("anchor_mode")
        val THEME = stringPreferencesKey("theme_mode")
        val COUNTER_FMT = stringPreferencesKey("counter_fmt")
        val SHOW_TARGET = booleanPreferencesKey("show_target")
        val SHOW_SS = booleanPreferencesKey("show_ss")
        val SHOW_UNC = booleanPreferencesKey("show_unc")
        val SHOW_PEAKS = booleanPreferencesKey("show_peaks")
        val SHOW_HRT_DAYS = booleanPreferencesKey("show_hrt_days")
        val SHOW_CYCLE = booleanPreferencesKey("show_cycle")
        val SHOW_ROC = booleanPreferencesKey("show_roc")
        val SHOW_LABS = booleanPreferencesKey("show_labs")
        val SHOW_STACK = booleanPreferencesKey("show_stack")
        val SCANLINES = booleanPreferencesKey("scanlines")
        val GLOW = doublePreferencesKey("glow")
        val AMBIENT_BG = booleanPreferencesKey("ambient_bg")
        val PARTICLES = booleanPreferencesKey("particles")
        val BLUR_LEVEL = intPreferencesKey("blur_level")
        val REDUCE_MOTION = booleanPreferencesKey("reduce_motion")
        val MASCOT = booleanPreferencesKey("mascot_opt_in")
        val HAPTICS = booleanPreferencesKey("haptics")
        val SHOT_REMINDERS = booleanPreferencesKey("shot_reminders")
        val NUDGE_HOURS = intPreferencesKey("nudge_hours")
        val QUIET_START = intPreferencesKey("quiet_start")
        val QUIET_END = intPreferencesKey("quiet_end")
        val DISCREET_NOTIF = booleanPreferencesKey("discreet_notif")
        val BIOMETRIC = booleanPreferencesKey("biometric_lock")
        val FLAG_SECURE = booleanPreferencesKey("flag_secure")
        val ICON_ALIAS = stringPreferencesKey("icon_alias")
        val SNOOZED_UNTIL = longPreferencesKey("snoozed_until_ms")
        val CHECKLIST = stringPreferencesKey("checklist_done")
        val AUTO_VIAL = booleanPreferencesKey("auto_vial")
        val AUTO_SUPPLIES = booleanPreferencesKey("auto_supplies")
        val DISCLAIMER = booleanPreferencesKey("disclaimer_dismissed")
    }

    val flow: Flow<AppPreferences> = context.phosphorDataStore.data.map { p ->
        AppPreferences(
            seeded = p[Keys.SEEDED] ?: false,
            startDateIso = p[Keys.START_DATE] ?: java.time.LocalDate.now().toString(),
            regimenName = p[Keys.REGIMEN_NAME] ?: "my regimen",
            defaultHour = p[Keys.DEF_HOUR] ?: 9,
            defaultMinute = p[Keys.DEF_MIN] ?: 0,
            unit = runCatching { LevelUnit.valueOf(p[Keys.UNIT] ?: "") }.getOrDefault(LevelUnit.PG_ML),
            chartRange = runCatching { ChartRange.valueOf(p[Keys.RANGE] ?: "") }.getOrDefault(ChartRange.D60),
            targetLowPgMl = p[Keys.TARGET_LOW] ?: 100.0,
            targetHighPgMl = p[Keys.TARGET_HIGH] ?: 200.0,
            calibrationFactor = p[Keys.CALIBRATION] ?: 1.0,
            anchorMode = runCatching { ScheduleAnchorMode.valueOf(p[Keys.ANCHOR_MODE] ?: "") }
                .getOrDefault(ScheduleAnchorMode.REANCHOR),
            themeMode = runCatching { PhosphorThemeMode.valueOf(p[Keys.THEME] ?: "") }
                .getOrDefault(PhosphorThemeMode.FOREST),
            counterFormat = runCatching { CounterFormat.valueOf(p[Keys.COUNTER_FMT] ?: "") }
                .getOrDefault(CounterFormat.HMS),
            showTarget = p[Keys.SHOW_TARGET] ?: true,
            showSteadyState = p[Keys.SHOW_SS] ?: true,
            showUncertainty = p[Keys.SHOW_UNC] ?: true,
            showPeaksAndTroughs = p[Keys.SHOW_PEAKS] ?: true,
            showHrtDays = p[Keys.SHOW_HRT_DAYS] ?: true,
            showMenstrualCycle = p[Keys.SHOW_CYCLE] ?: false,
            showRateOfChange = p[Keys.SHOW_ROC] ?: true,
            showLabs = p[Keys.SHOW_LABS] ?: true,
            showDepotStack = p[Keys.SHOW_STACK] ?: false,
            scanlinesEnabled = p[Keys.SCANLINES] ?: false,
            glowIntensity = p[Keys.GLOW] ?: 0.85,
            ambientBgEnabled = p[Keys.AMBIENT_BG] ?: true,
            particlesEnabled = p[Keys.PARTICLES] ?: true,
            blurLevel = p[Keys.BLUR_LEVEL] ?: 1,
            reduceMotion = p[Keys.REDUCE_MOTION] ?: false,
            mascotOptIn = p[Keys.MASCOT] ?: false,
            hapticsEnabled = p[Keys.HAPTICS] ?: true,
            shotRemindersEnabled = p[Keys.SHOT_REMINDERS] ?: true,
            overdueNudgeHours = p[Keys.NUDGE_HOURS] ?: 3,
            quietStartHour = p[Keys.QUIET_START] ?: 23,
            quietEndHour = p[Keys.QUIET_END] ?: 7,
            discreetNotifications = p[Keys.DISCREET_NOTIF] ?: false,
            biometricLockEnabled = p[Keys.BIOMETRIC] ?: false,
            secureScreenEnabled = p[Keys.FLAG_SECURE] ?: false,
            iconAlias = runCatching { DiscreetIconAlias.valueOf(p[Keys.ICON_ALIAS] ?: "") }
                .getOrDefault(DiscreetIconAlias.PHOSPHOR),
            snoozedUntilMs = p[Keys.SNOOZED_UNTIL] ?: 0L,
            checklistDoneCsv = p[Keys.CHECKLIST] ?: "",
            autoDecrementVial = p[Keys.AUTO_VIAL] ?: true,
            autoDecrementSupplies = p[Keys.AUTO_SUPPLIES] ?: true,
            disclaimerDismissed = p[Keys.DISCLAIMER] ?: false
        )
    }

    suspend fun current(): AppPreferences = flow.first()

    suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        val next = transform(current())
        context.phosphorDataStore.edit { p ->
            p[Keys.SEEDED] = next.seeded
            p[Keys.START_DATE] = next.startDateIso
            p[Keys.REGIMEN_NAME] = next.regimenName
            p[Keys.DEF_HOUR] = next.defaultHour
            p[Keys.DEF_MIN] = next.defaultMinute
            p[Keys.UNIT] = next.unit.name
            p[Keys.RANGE] = next.chartRange.name
            p[Keys.TARGET_LOW] = next.targetLowPgMl
            p[Keys.TARGET_HIGH] = next.targetHighPgMl
            p[Keys.CALIBRATION] = next.calibrationFactor
            p[Keys.ANCHOR_MODE] = next.anchorMode.name
            p[Keys.THEME] = next.themeMode.name
            p[Keys.COUNTER_FMT] = next.counterFormat.name
            p[Keys.SHOW_TARGET] = next.showTarget
            p[Keys.SHOW_SS] = next.showSteadyState
            p[Keys.SHOW_UNC] = next.showUncertainty
            p[Keys.SHOW_PEAKS] = next.showPeaksAndTroughs
            p[Keys.SHOW_HRT_DAYS] = next.showHrtDays
            p[Keys.SHOW_CYCLE] = next.showMenstrualCycle
            p[Keys.SHOW_ROC] = next.showRateOfChange
            p[Keys.SHOW_LABS] = next.showLabs
            p[Keys.SHOW_STACK] = next.showDepotStack
            p[Keys.SCANLINES] = next.scanlinesEnabled
            p[Keys.GLOW] = next.glowIntensity
            p[Keys.AMBIENT_BG] = next.ambientBgEnabled
            p[Keys.PARTICLES] = next.particlesEnabled
            p[Keys.BLUR_LEVEL] = next.blurLevel
            p[Keys.REDUCE_MOTION] = next.reduceMotion
            p[Keys.MASCOT] = next.mascotOptIn
            p[Keys.HAPTICS] = next.hapticsEnabled
            p[Keys.SHOT_REMINDERS] = next.shotRemindersEnabled
            p[Keys.NUDGE_HOURS] = next.overdueNudgeHours
            p[Keys.QUIET_START] = next.quietStartHour
            p[Keys.QUIET_END] = next.quietEndHour
            p[Keys.DISCREET_NOTIF] = next.discreetNotifications
            p[Keys.BIOMETRIC] = next.biometricLockEnabled
            p[Keys.FLAG_SECURE] = next.secureScreenEnabled
            p[Keys.ICON_ALIAS] = next.iconAlias.name
            p[Keys.SNOOZED_UNTIL] = next.snoozedUntilMs
            p[Keys.CHECKLIST] = next.checklistDoneCsv
            p[Keys.AUTO_VIAL] = next.autoDecrementVial
            p[Keys.AUTO_SUPPLIES] = next.autoDecrementSupplies
            p[Keys.DISCLAIMER] = next.disclaimerDismissed
        }
    }
}
