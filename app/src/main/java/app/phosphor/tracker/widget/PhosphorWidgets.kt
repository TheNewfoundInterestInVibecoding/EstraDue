package app.phosphor.tracker.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.widget.RemoteViews
import app.phosphor.tracker.MainActivity
import app.phosphor.tracker.R
import app.phosphor.tracker.data.AppDatabase
import app.phosphor.tracker.data.SettingsStore
import app.phosphor.tracker.pk.PkEngine
import app.phosphor.tracker.pk.ScheduleEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import kotlin.math.max
import kotlin.math.roundToInt

object PhosphorWidgets {

    fun updateAll(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val appCtx = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                val snapshot = loadSnapshot(appCtx)
                val counterIds = mgr.getAppWidgetIds(ComponentName(appCtx, CounterWidgetProvider::class.java))
                for (id in counterIds) {
                    mgr.updateAppWidget(id, buildCounterViews(appCtx, snapshot))
                }
                val chartIds = mgr.getAppWidgetIds(ComponentName(appCtx, ChartWidgetProvider::class.java))
                for (id in chartIds) {
                    mgr.updateAppWidget(id, buildChartViews(appCtx, snapshot))
                }
                val compactIds = mgr.getAppWidgetIds(ComponentName(appCtx, CompactWidgetProvider::class.java))
                for (id in compactIds) {
                    mgr.updateAppWidget(id, buildCompactViews(appCtx, snapshot))
                }
            }
        }
    }

    data class Snapshot(
        val dayCount: Long,
        val startIso: String,
        val startShort: String,
        val estLevelStr: String,
        val nextShotStr: String,
        val statusBadge: String,
        val chartBitmap: Bitmap
    )

    private suspend fun loadSnapshot(context: Context): Snapshot {
        val store = SettingsStore(context)
        val db = AppDatabase.get(context)
        val prefs = store.current()
        val blocks = db.dao().getBlocks()
        val actuals = db.dao().getInjections()
        val nowMs = System.currentTimeMillis()
        val startMs = ScheduleEngine.startEpochMs(prefs.startDateIso, prefs.defaultHour, prefs.defaultMinute)
        val startDate = runCatching { LocalDate.parse(prefs.startDateIso) }.getOrElse { LocalDate.now() }
        val dayCount = max(0L, ChronoUnit.DAYS.between(startDate, LocalDate.now()))
        val tl = ScheduleEngine.buildTimeline(blocks, actuals, startMs, 120.0, prefs.anchorMode, nowMs)
        val todayDay = ScheduleEngine.dayOffsetOf(nowMs, startMs)
        val winStart = max(0.0, todayDay - 18.0)
        val winEnd = winStart + 38.0
        val sim = PkEngine.simulate(
            events = tl.allEvents,
            steadyStateEvents = tl.steadyStateSpecs,
            startDay = winStart,
            endDay = winEnd,
            todayDay = todayDay,
            targetLowPgMl = prefs.targetLowPgMl,
            targetHighPgMl = prefs.targetHighPgMl,
            calibration = prefs.calibrationFactor,
            sampleCount = 140,
            includeScatter = true
        )
        val curPg = PkEngine.evaluateAt(todayDay, tl.allEvents, prefs.calibrationFactor)
        val curVal = prefs.unit.convert(curPg).roundToInt()
        val rate = PkEngine.evaluateDerivativeAt(todayDay, tl.allEvents, prefs.calibrationFactor)
        val arrow = when {
            rate > 8.0 -> "↑"
            rate < -8.0 -> "↓"
            else -> "→"
        }
        val nextEv = tl.nextScheduledEvent
        val nextStr: String
        val badge: String
        if (nextEv != null) {
            val diffDays = (nextEv.timestampMs - nowMs) / PkEngine.MS_PER_DAY
            when {
                diffDays < -0.1 -> {
                    nextStr = "OVERDUE ${(-diffDays).roundToInt()}d · ${nextEv.ester.shortCode}"
                    badge = "■ DUE"
                }
                diffDays <= 0.45 -> {
                    nextStr = "TODAY · ${nextEv.ester.shortCode} ${fmtNum(nextEv.doseMg)}mg"
                    badge = "■ TODAY"
                }
                else -> {
                    nextStr = "NEXT: ${fmtNum(diffDays)}d · ${nextEv.ester.shortCode} ${fmtNum(nextEv.doseMg)}mg"
                    badge = "■ ACTIVE"
                }
            }
        } else {
            nextStr = "NO SCHEDULE"
            badge = "■ IDLE"
        }

        val bitmap = renderChartBitmap(sim, prefs.unit, prefs.targetLowPgMl, prefs.targetHighPgMl)
        return Snapshot(
            dayCount = dayCount,
            startIso = prefs.startDateIso,
            startShort = startDate.format(DateTimeFormatter.ofPattern("dd MMM")).lowercase(),
            estLevelStr = if (tl.allEvents.any { !it.isSkipped }) "EST. $curVal ${prefs.unit.label} $arrow" else "NO ESTIMATE",
            nextShotStr = nextStr,
            statusBadge = badge,
            chartBitmap = bitmap
        )
    }

    private fun fmtNum(v: Double): String = if (kotlin.math.abs(v - v.roundToInt()) < 0.08) v.roundToInt().toString() else String.format("%.1f", v)

    private fun renderChartBitmap(
        sim: app.phosphor.tracker.pk.PkSimulationResult,
        unit: app.phosphor.tracker.pk.LevelUnit,
        targetLowPg: Double,
        targetHighPg: Double
    ): Bitmap {
        val w = 860
        val h = 360
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.parseColor("#06130B"))

        val padL = 62f; val padR = 24f; val padT = 56f; val padB = 46f
        val plotW = w - padL - padR
        val plotH = h - padT - padB

        val maxLevel = max(
            sim.samples.maxOfOrNull { max(it.levelPgMl, it.steadyStatePgMl) } ?: 500.0,
            targetHighPg * 1.25
        ) * 1.15
        val span = max(1.0, sim.endDay - sim.startDay)

        fun xOf(d: Double) = padL + ((d - sim.startDay) / span).toFloat() * plotW
        fun yOf(pg: Double) = padT + plotH - (pg / maxLevel).toFloat().coerceIn(0f, 1f) * plotH

        // Header
        val monoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            color = Color.parseColor("#9DD6B4")
            textSize = 24f
        }
        c.drawText("YOUR LEVELS (${unit.label})", 22f, 34f, monoPaint)

        val peakStr = "PK ${unit.convert(sim.stats.peakPgMl).roundToInt()}  TR ${unit.convert(sim.stats.troughPgMl).roundToInt()}"
        val rightPaint = Paint(monoPaint).apply {
            color = Color.parseColor("#3DFF8F")
            textAlign = Paint.Align.RIGHT
            textSize = 22f
        }
        c.drawText(peakStr, w - 22f, 34f, rightPaint)

        // Target band
        val bandPaint = Paint().apply { color = Color.argb(38, 61, 255, 143) }
        c.drawRect(padL, yOf(targetHighPg), w - padR, yOf(targetLowPg), bandPaint)

        // Horizontal grid lines
        val gridPaint = Paint().apply {
            color = Color.parseColor("#163D27")
            strokeWidth = 1.5f
        }
        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.MONOSPACE
            color = Color.parseColor("#5C9473")
            textSize = 18f
            textAlign = Paint.Align.RIGHT
        }
        for (i in 0..4) {
            val pg = maxLevel * i / 4.0
            val y = yOf(pg)
            c.drawLine(padL, y, w - padR, y, gridPaint)
            c.drawText("${unit.convert(pg).roundToInt()}", padL - 8f, y + 6f, tickPaint)
        }

        // Today vertical line
        val tx = xOf(sim.todayDay)
        if (tx in padL..(w - padR)) {
            val todayPaint = Paint().apply {
                color = Color.argb(140, 210, 255, 226)
                strokeWidth = 2f
            }
            c.drawLine(tx, padT, tx, padT + plotH, todayPaint)
            val lbl = Paint(tickPaint).apply {
                textAlign = Paint.Align.LEFT
                color = Color.parseColor("#C7F5D9")
                textSize = 17f
            }
            c.drawText("today", tx + 6f, padT + 18f, lbl)
        }

        // Uncertainty scatter dots
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 61, 255, 143)
        }
        for (pt in sim.uncertaintyDots.take(360)) {
            c.drawCircle(xOf(pt.dayOffset), yOf(pt.levelPgMl), 2.3f, dotPaint)
        }

        // Dashed steady state
        val ssPath = Path()
        sim.samples.forEachIndexed { idx, s ->
            val x = xOf(s.dayOffset); val y = yOf(s.steadyStatePgMl)
            if (idx == 0) ssPath.moveTo(x, y) else ssPath.lineTo(x, y)
        }
        val ssPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(145, 61, 255, 143)
            strokeWidth = 2.4f
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }
        c.drawPath(ssPath, ssPaint)

        // Glowing primary curve
        val path = Path()
        sim.samples.forEachIndexed { idx, s ->
            val x = xOf(s.dayOffset); val y = yOf(s.levelPgMl)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.argb(150, 61, 255, 143)
            strokeWidth = 9f
            maskFilter = BlurMaskFilter(9f, BlurMaskFilter.Blur.NORMAL)
        }
        c.drawPath(path, glowPaint)
        val mainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.parseColor("#3DFF8F")
            strokeWidth = 4f
            strokeJoin = Paint.Join.ROUND
        }
        c.drawPath(path, mainPaint)

        // Shot day tick markers at bottom
        val shotPaint = Paint().apply { strokeWidth = 3f }
        for (ev in sim.events) {
            if (ev.dayOffset in sim.startDay..sim.endDay) {
                val x = xOf(ev.dayOffset)
                shotPaint.color = if (ev.isSkipped) Color.parseColor("#FF5C77") else ev.ester.markerColorHex.toInt()
                c.drawLine(x, padT + plotH + 10f, x, padT + plotH + 26f, shotPaint)
            }
        }
        return bmp
    }

    private fun buildCounterViews(context: Context, snap: Snapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_counter)
        val weeks = snap.dayCount / 7
        val remDays = snap.dayCount % 7
        views.setTextViewText(R.id.w_elapsed_days, "DAY ${snap.dayCount}")
        views.setTextViewText(R.id.w_elapsed_sub, "${weeks}w ${remDays}d since ${snap.startShort}")
        views.setTextViewText(R.id.w_est_level, snap.estLevelStr)
        views.setTextViewText(R.id.w_next_shot, snap.nextShotStr)
        views.setTextViewText(R.id.w_status_badge, snap.statusBadge)

        val openHome = PendingIntent.getActivity(
            context, 3101, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openLog = PendingIntent.getActivity(
            context, 3102, Intent(context, MainActivity::class.java).apply { putExtra("open_checkin", true) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openLevels = PendingIntent.getActivity(
            context, 3103, Intent(context, MainActivity::class.java).apply { putExtra("open_tab", "levels") },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_root, openHome)
        views.setOnClickPendingIntent(R.id.w_btn_log, openLog)
        views.setOnClickPendingIntent(R.id.w_btn_chart, openLevels)
        return views
    }

    private fun buildChartViews(context: Context, snap: Snapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_chart)
        views.setImageViewBitmap(R.id.w_chart_image, snap.chartBitmap)
        val openLevels = PendingIntent.getActivity(
            context, 3201, Intent(context, MainActivity::class.java).apply { putExtra("open_tab", "levels") },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_chart_root, openLevels)
        return views
    }

    private fun buildCompactViews(context: Context, snap: Snapshot): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_compact)
        views.setTextViewText(R.id.wc_days, "DAY ${snap.dayCount}")
        views.setTextViewText(R.id.wc_next, snap.nextShotStr.replace("NEXT: ", ""))
        val openLog = PendingIntent.getActivity(
            context, 3301, Intent(context, MainActivity::class.java).apply { putExtra("open_checkin", true) },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_compact_root, openLog)
        return views
    }
}

class CounterWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        PhosphorWidgets.updateAll(context)
    }
}

class ChartWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        PhosphorWidgets.updateAll(context)
    }
}

class CompactWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        PhosphorWidgets.updateAll(context)
    }
}
