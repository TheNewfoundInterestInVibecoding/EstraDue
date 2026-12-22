package app.phosphor.tracker.pk

import kotlinx.serialization.Serializable

@Serializable
enum class EsterType(
    val shortCode: String,
    val displayName: String,
    val route: String,
    val isInjectable: Boolean,
    val isPatch: Boolean,
    val defaultDoseMg: Double,
    val defaultIntervalDays: Double,
    val d: Double,
    val k1: Double,
    val k2: Double,
    val k3: Double,
    val uncertaintySigma: Double,
    val markerColorHex: Long
) {
    EB_IM(
        shortCode = "EB", displayName = "Estradiol Benzoate (IM)", route = "IM",
        isInjectable = true, isPatch = false, defaultDoseMg = 2.0, defaultIntervalDays = 2.0,
        d = 140.0, k1 = 5.50, k2 = 2.00, k3 = 0.72, uncertaintySigma = 0.14, markerColorHex = 0xFFFFB74D
    ),
    EB_SQ(
        shortCode = "EB", displayName = "Estradiol Benzoate (SubQ)", route = "SubQ",
        isInjectable = true, isPatch = false, defaultDoseMg = 2.0, defaultIntervalDays = 2.0,
        d = 136.0, k1 = 4.60, k2 = 1.80, k3 = 0.70, uncertaintySigma = 0.15, markerColorHex = 0xFFFFB74D
    ),
    EV_IM(
        shortCode = "EV", displayName = "Estradiol Valerate (IM)", route = "IM",
        isInjectable = true, isPatch = false, defaultDoseMg = 5.0, defaultIntervalDays = 5.0,
        // Fitted directly to diyhrt.coffee EV 5mg/5d reference (peak 479, trough 257, avg 385, t_pk 1.9d, t1/2 +3.8d)
        d = 99.02, k1 = 6.474, k2 = 1.047, k3 = 0.2572, uncertaintySigma = 0.12, markerColorHex = 0xFF3DFF8F
    ),
    EV_SQ(
        shortCode = "EV", displayName = "Estradiol Valerate (SubQ)", route = "SubQ",
        isInjectable = true, isPatch = false, defaultDoseMg = 5.0, defaultIntervalDays = 5.0,
        d = 96.0, k1 = 5.20, k2 = 0.96, k3 = 0.250, uncertaintySigma = 0.13, markerColorHex = 0xFF3DFF8F
    ),
    EEN_IM(
        shortCode = "EEn", displayName = "Estradiol Enanthate (IM)", route = "IM",
        isInjectable = true, isPatch = false, defaultDoseMg = 5.0, defaultIntervalDays = 7.0,
        d = 62.0, k1 = 1.85, k2 = 0.45, k3 = 0.142, uncertaintySigma = 0.15, markerColorHex = 0xFF47E5FF
    ),
    EEN_SQ(
        shortCode = "EEn", displayName = "Estradiol Enanthate (SubQ)", route = "SubQ",
        isInjectable = true, isPatch = false, defaultDoseMg = 5.0, defaultIntervalDays = 7.0,
        d = 60.0, k1 = 1.45, k2 = 0.40, k3 = 0.138, uncertaintySigma = 0.16, markerColorHex = 0xFF47E5FF
    ),
    EC_IM(
        shortCode = "EC", displayName = "Estradiol Cypionate (IM)", route = "IM",
        isInjectable = true, isPatch = false, defaultDoseMg = 5.0, defaultIntervalDays = 7.0,
        d = 49.0, k1 = 1.40, k2 = 0.37, k3 = 0.125, uncertaintySigma = 0.15, markerColorHex = 0xFFB388FF
    ),
    EC_SQ(
        shortCode = "EC", displayName = "Estradiol Cypionate (SubQ)", route = "SubQ",
        isInjectable = true, isPatch = false, defaultDoseMg = 5.0, defaultIntervalDays = 7.0,
        d = 47.0, k1 = 1.15, k2 = 0.34, k3 = 0.121, uncertaintySigma = 0.16, markerColorHex = 0xFFB388FF
    ),
    EUN_IM(
        shortCode = "EUn", displayName = "Estradiol Undecylate (IM)", route = "IM",
        isInjectable = true, isPatch = false, defaultDoseMg = 30.0, defaultIntervalDays = 28.0,
        d = 16.5, k1 = 0.68, k2 = 0.20, k3 = 0.052, uncertaintySigma = 0.20, markerColorHex = 0xFFFF79B0
    ),
    EUN_SQ(
        shortCode = "EUn", displayName = "Estradiol Undecylate (SubQ)", route = "SubQ",
        isInjectable = true, isPatch = false, defaultDoseMg = 30.0, defaultIntervalDays = 28.0,
        d = 15.2, k1 = 0.48, k2 = 0.17, k3 = 0.048, uncertaintySigma = 0.21, markerColorHex = 0xFFFF79B0
    ),
    PATCH_2X(
        shortCode = "P2x", displayName = "Patch 2×/wk (mg/24h)", route = "TD",
        isInjectable = false, isPatch = true, defaultDoseMg = 0.1, defaultIntervalDays = 3.5,
        // For patches, plateau ≈ doseMg * 1000 pg/mL (0.1 mg/24h -> ~100 pg/mL)
        d = 1000.0, k1 = 4.5, k2 = 2.0, k3 = 0.0, uncertaintySigma = 0.18, markerColorHex = 0xFF80CBC4
    ),
    PATCH_1X(
        shortCode = "P1x", displayName = "Patch 1×/wk (mg/24h)", route = "TD",
        isInjectable = false, isPatch = true, defaultDoseMg = 0.1, defaultIntervalDays = 7.0,
        d = 960.0, k1 = 3.6, k2 = 1.6, k3 = 0.0, uncertaintySigma = 0.20, markerColorHex = 0xFF80CBC4
    ),
    GEL(
        shortCode = "Gel", displayName = "Estradiol Gel (daily)", route = "TD",
        isInjectable = false, isPatch = false, defaultDoseMg = 1.5, defaultIntervalDays = 1.0,
        d = 125.0, k1 = 4.20, k2 = 1.80, k3 = 1.65, uncertaintySigma = 0.22, markerColorHex = 0xFFAED581
    ),
    ORAL(
        shortCode = "PO", displayName = "Oral Estradiol", route = "PO",
        isInjectable = false, isPatch = false, defaultDoseMg = 2.0, defaultIntervalDays = 0.5,
        d = 85.0, k1 = 12.0, k2 = 5.20, k3 = 3.40, uncertaintySigma = 0.24, markerColorHex = 0xFFFFE082
    ),
    SUBLINGUAL(
        shortCode = "SL", displayName = "Sublingual Estradiol", route = "SL",
        isInjectable = false, isPatch = false, defaultDoseMg = 1.0, defaultIntervalDays = 0.333,
        d = 620.0, k1 = 24.0, k2 = 10.5, k3 = 7.20, uncertaintySigma = 0.26, markerColorHex = 0xFFFFAB91
    );

    companion object {
        fun fromNameSafe(name: String): EsterType = entries.firstOrNull { it.name == name } ?: EV_IM
        val injectables: List<EsterType> get() = entries.filter { it.isInjectable }
    }
}

enum class LevelUnit(val label: String, val factorFromPgMl: Double) {
    PG_ML("pg/mL", 1.0),
    PMOL_L("pmol/L", 3.6713);

    fun convert(pgMl: Double): Double = pgMl * factorFromPgMl
    fun toPgMl(value: Double): Double = value / factorFromPgMl
}

enum class ChartRange(val label: String, val days: Double?) {
    D7("7D", 7.0),
    D14("14D", 14.0),
    D30("30D", 30.0),
    D60("60D", 60.0),
    D90("90D", 90.0),
    D180("180D", 180.0),
    D365("365D", 365.0),
    AUTO("AUTO", null)
}

enum class ScheduleAnchorMode(val label: String, val shortLabel: String) {
    REANCHOR("Re-anchor future dates from last actual shot", "RE-ANCHOR"),
    FIXED("Keep fixed calendar dates from regimen", "FIXED")
}

data class DoseEvent(
    val id: Long = 0L,
    val dayOffset: Double,
    val timestampMs: Long,
    val ester: EsterType,
    val doseMg: Double,
    val isProjected: Boolean,
    val isSkipped: Boolean = false,
    val isOneOffOverride: Boolean = false,
    val overrideNextIntervalDays: Double? = null,
    val siteId: String? = null,
    val label: String? = null
)

data class LabPoint(
    val dayOffset: Double,
    val timestampMs: Long,
    val levelPgMl: Double,
    val note: String = ""
)

data class ExtremumPoint(
    val dayOffset: Double,
    val levelPgMl: Double,
    val isPeak: Boolean,
    val ester: EsterType? = null
)

data class ScatterPoint(
    val dayOffset: Double,
    val levelPgMl: Double
)

data class CurveSample(
    val dayOffset: Double,
    val levelPgMl: Double,
    val steadyStatePgMl: Double,
    val ratePgMlPerDay: Double,
    val p10PgMl: Double,
    val p90PgMl: Double,
    val menstrualRefPgMl: Double
)

data class SingleDoseProfile(
    val ester: EsterType,
    val timeToPeakDays: Double,
    val halfLifeAfterPeakDays: Double,
    val peakPerMgPgMl: Double
)

data class CycleStats(
    val peakPgMl: Double,
    val troughPgMl: Double,
    val averagePgMl: Double,
    val swingRatio: Double,
    val percentInTarget: Double,
    val nextDoseInDays: Double?,
    val nextDoseEster: EsterType?,
    val nextDoseMg: Double?,
    val fastestRisePerDay: Double,
    val fastestRisePercent: Double,
    val fastestDropPerDay: Double,
    val fastestDropPercent: Double,
    val cycleStartDay: Double,
    val cycleEndDay: Double,
    val singleDoseProfile: SingleDoseProfile?
)

data class PkSimulationResult(
    val startDay: Double,
    val endDay: Double,
    val todayDay: Double,
    val samples: List<CurveSample>,
    val uncertaintyDots: List<ScatterPoint>,
    val peaks: List<ExtremumPoint>,
    val troughs: List<ExtremumPoint>,
    val events: List<DoseEvent>,
    val stats: CycleStats,
    val calibrationFactor: Double
)
