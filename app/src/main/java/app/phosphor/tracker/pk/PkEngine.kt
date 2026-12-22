package app.phosphor.tracker.pk

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Pure-Kotlin 3-compartment pharmacokinetic superposition engine modeled after
 * estrannaise.js / diyhrt.coffee. Zero Android dependencies so it can be unit-tested directly.
 */
object PkEngine {

    const val MS_PER_DAY: Double = 86_400_000.0
    const val MS_PER_HOUR: Double = 3_600_000.0

    fun singleDoseLevel(
        tDays: Double,
        doseMg: Double,
        ester: EsterType,
        scale: Double = 1.0,
        dMul: Double = 1.0,
        k1Mul: Double = 1.0,
        k2Mul: Double = 1.0,
        k3Mul: Double = 1.0,
        patchWearDays: Double = ester.defaultIntervalDays
    ): Double {
        if (tDays <= 0.0 || doseMg <= 0.0) return 0.0
        if (ester.isPatch) {
            val plateau = doseMg * ester.d * scale * dMul
            val upRate = ester.k1 * k1Mul
            val downRate = ester.k2 * k2Mul
            return if (tDays <= patchWearDays) {
                plateau * (1.0 - exp(-upRate * tDays))
            } else {
                val endVal = plateau * (1.0 - exp(-upRate * patchWearDays))
                endVal * exp(-downRate * (tDays - patchWearDays))
            }
        }
        val k1 = ester.k1 * k1Mul
        var k2 = ester.k2 * k2Mul
        var k3 = ester.k3 * k3Mul
        val eps = 1e-6
        if (abs(k1 - k2) < eps) k2 += eps
        if (abs(k1 - k3) < eps) k3 += 2 * eps
        if (abs(k2 - k3) < eps) k3 += eps

        val coeff = doseMg * ester.d * scale * dMul * k1 * k2
        val term1 = exp(-k1 * tDays) / ((k1 - k2) * (k1 - k3))
        val term2 = -exp(-k2 * tDays) / ((k1 - k2) * (k2 - k3))
        val term3 = exp(-k3 * tDays) / ((k1 - k3) * (k2 - k3))
        return max(0.0, coeff * (term1 + term2 + term3))
    }

    fun singleDoseDerivative(
        tDays: Double,
        doseMg: Double,
        ester: EsterType,
        scale: Double = 1.0,
        patchWearDays: Double = ester.defaultIntervalDays
    ): Double {
        if (tDays <= 0.0 || doseMg <= 0.0) return 0.0
        if (ester.isPatch) {
            val plateau = doseMg * ester.d * scale
            return if (tDays <= patchWearDays) {
                plateau * ester.k1 * exp(-ester.k1 * tDays)
            } else {
                val endVal = plateau * (1.0 - exp(-ester.k1 * patchWearDays))
                -endVal * ester.k2 * exp(-ester.k2 * (tDays - patchWearDays))
            }
        }
        val k1 = ester.k1
        var k2 = ester.k2
        var k3 = ester.k3
        val eps = 1e-6
        if (abs(k1 - k2) < eps) k2 += eps
        if (abs(k1 - k3) < eps) k3 += 2 * eps
        if (abs(k2 - k3) < eps) k3 += eps

        val coeff = doseMg * ester.d * scale * k1 * k2
        val term1 = -k1 * exp(-k1 * tDays) / ((k1 - k2) * (k1 - k3))
        val term2 = k2 * exp(-k2 * tDays) / ((k1 - k2) * (k2 - k3))
        val term3 = -k3 * exp(-k3 * tDays) / ((k1 - k3) * (k2 - k3))
        return coeff * (term1 + term2 + term3)
    }

    fun evaluateAt(
        day: Double,
        events: List<DoseEvent>,
        calibration: Double = 1.0,
        excludeSkipped: Boolean = true
    ): Double {
        var total = 0.0
        for (ev in events) {
            if (excludeSkipped && ev.isSkipped) continue
            val dt = day - ev.dayOffset
            if (dt > 0.0) {
                total += singleDoseLevel(dt, ev.doseMg, ev.ester, calibration)
            }
        }
        return total
    }

    fun evaluateDerivativeAt(
        day: Double,
        events: List<DoseEvent>,
        calibration: Double = 1.0
    ): Double {
        var total = 0.0
        for (ev in events) {
            if (ev.isSkipped) continue
            val dt = day - ev.dayOffset
            if (dt > 0.0) {
                total += singleDoseDerivative(dt, ev.doseMg, ev.ester, calibration)
            }
        }
        return total
    }

    /** Exact contribution of each individual dose at [day] (for depot stack breakdown). */
    fun breakdownAt(
        day: Double,
        events: List<DoseEvent>,
        calibration: Double = 1.0
    ): List<Pair<DoseEvent, Double>> = events
        .filter { !it.isSkipped && day - it.dayOffset > 0.0 }
        .map { ev -> ev to singleDoseLevel(day - ev.dayOffset, ev.doseMg, ev.ester, calibration) }
        .filter { it.second >= 0.5 }
        .sortedByDescending { it.second }

    /**
     * Analytical steady-state concentration for repeating doses of [ester], [doseMg] every [intervalDays],
     * evaluated at phase [phaseDays] (wrapped into [0, intervalDays)).
     */
    fun steadyStatePeriodic(
        phaseDays: Double,
        doseMg: Double,
        intervalDays: Double,
        ester: EsterType,
        calibration: Double = 1.0
    ): Double {
        if (doseMg <= 0.0 || intervalDays <= 0.0) return 0.0
        val t = ((phaseDays % intervalDays) + intervalDays) % intervalDays
        if (ester.isPatch) {
            var sum = 0.0
            for (n in 0..8) {
                sum += singleDoseLevel(t + n * intervalDays, doseMg, ester, calibration, patchWearDays = intervalDays)
            }
            return sum
        }
        val k1 = ester.k1
        var k2 = ester.k2
        var k3 = ester.k3
        val eps = 1e-6
        if (abs(k1 - k2) < eps) k2 += eps
        if (abs(k1 - k3) < eps) k3 += 2 * eps
        if (abs(k2 - k3) < eps) k3 += eps

        val coeff = doseMg * ester.d * calibration * k1 * k2
        val t1 = exp(-k1 * t) / ((1.0 - exp(-k1 * intervalDays)) * (k1 - k2) * (k1 - k3))
        val t2 = -exp(-k2 * t) / ((1.0 - exp(-k2 * intervalDays)) * (k1 - k2) * (k2 - k3))
        val t3 = exp(-k3 * t) / ((1.0 - exp(-k3 * intervalDays)) * (k1 - k3) * (k2 - k3))
        return max(0.0, coeff * (t1 + t2 + t3))
    }

    /** Typical 28-day ovulatory menstrual cycle E2 reference curve (pg/mL). */
    fun menstrualReferencePgMl(day: Double): Double {
        val phase = ((day % 28.0) + 28.0) % 28.0
        val baseline = 42.0
        val ovulatoryPeak = 255.0 * exp(-((phase - 13.0) * (phase - 13.0)) / (2.0 * 1.9 * 1.9))
        val follicularShoulder = 68.0 * exp(-((phase - 10.0) * (phase - 10.0)) / (2.0 * 3.5 * 3.5))
        val lutealPlateau = 135.0 * exp(-((phase - 21.5) * (phase - 21.5)) / (2.0 * 3.4 * 3.4))
        return baseline + ovulatoryPeak + follicularShoulder * 0.4 + lutealPlateau
    }

    fun singleDoseProfile(ester: EsterType): SingleDoseProfile {
        val maxScan = if (ester == EsterType.EUN_IM || ester == EsterType.EUN_SQ) 90.0 else if (ester.isPatch) 14.0 else 35.0
        val step = if (ester == EsterType.SUBLINGUAL || ester == EsterType.ORAL) 0.01 else 0.05
        var bestT = step
        var bestV = 0.0
        var t = step
        while (t <= maxScan) {
            val v = singleDoseLevel(t, 1.0, ester, 1.0)
            if (v > bestV) {
                bestV = v
                bestT = t
            }
            t += step
        }
        var halfDays = 0.0
        t = bestT
        while (t <= maxScan) {
            val v = singleDoseLevel(t, 1.0, ester, 1.0)
            if (v <= bestV * 0.5) {
                halfDays = t - bestT
                break
            }
            t += step
        }
        return SingleDoseProfile(
            ester = ester,
            timeToPeakDays = bestT,
            halfLifeAfterPeakDays = if (halfDays > 0) halfDays else (ln(2.0) / max(ester.k3, 0.05)),
            peakPerMgPgMl = bestV
        )
    }

    /**
     * Fit multiplicative scalar calibration factor to real logged bloodwork using
     * closed-form least-squares on relative log residuals (geometric mean ratio).
     */
    fun fitCalibrationToLabs(
        labs: List<LabPoint>,
        events: List<DoseEvent>
    ): Double {
        if (labs.isEmpty()) return 1.0
        var logSum = 0.0
        var count = 0
        for (lab in labs) {
            val pred = evaluateAt(lab.dayOffset, events, calibration = 1.0)
            if (pred > 5.0 && lab.levelPgMl > 5.0) {
                logSum += ln(lab.levelPgMl / pred)
                count++
            }
        }
        if (count == 0) return 1.0
        return exp(logSum / count).coerceIn(0.25, 3.0)
    }

    /**
     * Build a complete simulation dataset for rendering `// YOUR LEVELS`,
     * `// RATE OF CHANGE`, KPI stats, peaks, troughs, and deterministic uncertainty dots.
     */
    fun simulate(
        events: List<DoseEvent>,
        steadyStateEvents: List<SteadyStateSpec>,
        startDay: Double,
        endDay: Double,
        todayDay: Double,
        targetLowPgMl: Double,
        targetHighPgMl: Double,
        calibration: Double,
        sampleCount: Int = 260,
        includeScatter: Boolean = true
    ): PkSimulationResult {
        val safeEnd = max(endDay, startDay + 7.0)
        val span = safeEnd - startDay
        val dt = span / max(sampleCount - 1, 1)
        val samples = ArrayList<CurveSample>(sampleCount)

        // Pre-compute effective sigma across active doses
        val dominantSigma = events.lastOrNull { !it.isSkipped }?.ester?.uncertaintySigma ?: 0.14

        for (i in 0 until sampleCount) {
            val day = startDay + i * dt
            val level = evaluateAt(day, events, calibration)
            val ss = steadyStateEvents.sumOf { spec ->
                steadyStatePeriodic(day - spec.anchorDay, spec.doseMg, spec.intervalDays, spec.ester, calibration)
            }
            val rate = evaluateDerivativeAt(day, events, calibration)
            // 10th-90th percentile log-normal band (z = ±1.2816)
            val p10 = level * exp(-1.2816 * dominantSigma)
            val p90 = level * exp(1.2816 * dominantSigma)
            samples.add(
                CurveSample(
                    dayOffset = day,
                    levelPgMl = level,
                    steadyStatePgMl = ss,
                    ratePgMlPerDay = rate,
                    p10PgMl = p10,
                    p90PgMl = p90,
                    menstrualRefPgMl = menstrualReferencePgMl(day)
                )
            )
        }

        // Detect peaks & troughs accurately
        val peaks = mutableListOf<ExtremumPoint>()
        val troughs = mutableListOf<ExtremumPoint>()
        for (i in 1 until samples.size - 1) {
            val prev = samples[i - 1].levelPgMl
            val cur = samples[i].levelPgMl
            val next = samples[i + 1].levelPgMl
            if (cur > prev && cur >= next && cur > 15.0) {
                val nearest = events.filter { !it.isSkipped && it.dayOffset <= samples[i].dayOffset }
                    .maxByOrNull { it.dayOffset }
                peaks.add(ExtremumPoint(samples[i].dayOffset, cur, isPeak = true, ester = nearest?.ester))
            } else if (cur < prev && cur <= next && cur > 1.0 && prev > 1.0) {
                val nearest = events.filter { !it.isSkipped && it.dayOffset >= samples[i].dayOffset - 0.5 }
                    .minByOrNull { abs(it.dayOffset - samples[i].dayOffset) }
                troughs.add(ExtremumPoint(samples[i].dayOffset, cur, isPeak = false, ester = nearest?.ester))
            }
        }

        // Deterministic Monte-Carlo scatter dots clustered along the curve (like diyhrt.coffee)
        val dots = if (includeScatter) {
            val rng = Random(42071L)
            val list = ArrayList<ScatterPoint>(650)
            val dotCount = min(720, max(280, (span * 9.5).toInt()))
            repeat(dotCount) {
                val d = startDay + rng.nextDouble() * span
                val mean = evaluateAt(d, events, calibration)
                if (mean > 2.0) {
                    // Box-Muller normal sample
                    val u1 = max(1e-6, rng.nextDouble())
                    val u2 = rng.nextDouble()
                    val z = sqrt(-2.0 * ln(u1)) * cos(2.0 * Math.PI * u2)
                    val spread = dominantSigma * (0.45 + 0.55 * abs(sin(d * 0.37)))
                    val noisy = (mean * exp(z * spread)).coerceAtLeast(0.0)
                    list.add(ScatterPoint(d, noisy))
                }
            }
            list
        } else emptyList()

        // Stats over the last full cycle visible on screen (or full window if no repeating shots)
        val activeEventsInWindow = events.filter { !it.isSkipped && it.dayOffset in startDay..safeEnd }
            .sortedBy { it.dayOffset }
        val (cycleStart, cycleEnd) = if (activeEventsInWindow.size >= 2) {
            val last = activeEventsInWindow[activeEventsInWindow.size - 1].dayOffset
            val prev = activeEventsInWindow[activeEventsInWindow.size - 2].dayOffset
            if (last - prev >= 0.5) prev to last else startDay to safeEnd
        } else {
            startDay to safeEnd
        }

        val cycleSamples = ArrayList<CurveSample>(120)
        val cStep = (cycleEnd - cycleStart) / 119.0
        for (i in 0..119) {
            val d = cycleStart + i * cStep
            cycleSamples.add(
                CurveSample(
                    dayOffset = d,
                    levelPgMl = evaluateAt(d, events, calibration),
                    steadyStatePgMl = 0.0,
                    ratePgMlPerDay = evaluateDerivativeAt(d, events, calibration),
                    p10PgMl = 0.0, p90PgMl = 0.0, menstrualRefPgMl = 0.0
                )
            )
        }

        val peak = cycleSamples.maxOfOrNull { it.levelPgMl } ?: 0.0
        val trough = cycleSamples.minOfOrNull { it.levelPgMl } ?: 0.0
        val avg = if (cycleSamples.isNotEmpty()) cycleSamples.map { it.levelPgMl }.average() else 0.0
        val swing = if (trough > 1.0) peak / trough else 0.0
        val inTarget = if (cycleSamples.isNotEmpty()) {
            100.0 * cycleSamples.count { it.levelPgMl in targetLowPgMl..targetHighPgMl } / cycleSamples.size
        } else 0.0

        val fastestRiseSample = cycleSamples.maxByOrNull { it.ratePgMlPerDay }
        val fastestDropSample = cycleSamples.minByOrNull { it.ratePgMlPerDay }
        val riseVal = fastestRiseSample?.ratePgMlPerDay ?: 0.0
        val dropVal = fastestDropSample?.ratePgMlPerDay ?: 0.0
        val risePct = if ((fastestRiseSample?.levelPgMl ?: 0.0) > 5.0) 100.0 * riseVal / fastestRiseSample!!.levelPgMl else 0.0
        val dropPct = if ((fastestDropSample?.levelPgMl ?: 0.0) > 5.0) 100.0 * dropVal / fastestDropSample!!.levelPgMl else 0.0

        val nextEv = events.filter { !it.isSkipped && it.dayOffset >= todayDay - 0.001 }
            .minByOrNull { it.dayOffset }
        val primaryEster = nextEv?.ester ?: events.lastOrNull { !it.isSkipped }?.ester ?: steadyStateEvents.firstOrNull()?.ester

        return PkSimulationResult(
            startDay = startDay,
            endDay = safeEnd,
            todayDay = todayDay,
            samples = samples,
            uncertaintyDots = dots,
            peaks = peaks,
            troughs = troughs,
            events = events,
            stats = CycleStats(
                peakPgMl = peak,
                troughPgMl = trough,
                averagePgMl = avg,
                swingRatio = swing,
                percentInTarget = inTarget,
                nextDoseInDays = nextEv?.let { max(0.0, it.dayOffset - todayDay) },
                nextDoseEster = nextEv?.ester,
                nextDoseMg = nextEv?.doseMg,
                fastestRisePerDay = riseVal,
                fastestRisePercent = risePct,
                fastestDropPerDay = dropVal,
                fastestDropPercent = dropPct,
                cycleStartDay = cycleStart,
                cycleEndDay = cycleEnd,
                singleDoseProfile = primaryEster?.let { singleDoseProfile(it) }
            ),
            calibrationFactor = calibration
        )
    }

    data class SteadyStateSpec(
        val anchorDay: Double,
        val ester: EsterType,
        val doseMg: Double,
        val intervalDays: Double
    )
}
