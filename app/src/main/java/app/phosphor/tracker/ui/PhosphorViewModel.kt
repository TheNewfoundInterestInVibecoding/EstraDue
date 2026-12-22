package app.phosphor.tracker.ui

import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.phosphor.tracker.PhosphorApp
import app.phosphor.tracker.data.AppPreferences
import app.phosphor.tracker.data.CustomReminderEntity
import app.phosphor.tracker.data.DiscreetIconAlias
import app.phosphor.tracker.data.InjectionEntity
import app.phosphor.tracker.data.InjectionSiteInfo
import app.phosphor.tracker.data.InjectionSites
import app.phosphor.tracker.data.JournalEntryEntity
import app.phosphor.tracker.data.LabResultEntity
import app.phosphor.tracker.data.MilestoneEntity
import app.phosphor.tracker.data.RegimenBlockEntity
import app.phosphor.tracker.data.SavedPresetEntity
import app.phosphor.tracker.data.SupplyItemEntity
import app.phosphor.tracker.data.VialEntity
import app.phosphor.tracker.notif.NotificationScheduler
import app.phosphor.tracker.notif.NotificationScheduler.toRule
import app.phosphor.tracker.pk.ChartRange
import app.phosphor.tracker.pk.DoseEvent
import app.phosphor.tracker.pk.EsterType
import app.phosphor.tracker.pk.LabPoint
import app.phosphor.tracker.pk.PkEngine
import app.phosphor.tracker.pk.PkSimulationResult
import app.phosphor.tracker.pk.ReminderEngine
import app.phosphor.tracker.pk.ScheduleEngine
import app.phosphor.tracker.security.BackupCrypto
import app.phosphor.tracker.widget.PhosphorWidgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.max

data class PhosphorUiState(
    val prefs: AppPreferences = AppPreferences(),
    val blocks: List<RegimenBlockEntity> = emptyList(),
    val injections: List<InjectionEntity> = emptyList(),
    val presets: List<SavedPresetEntity> = emptyList(),
    val labs: List<LabResultEntity> = emptyList(),
    val vials: List<VialEntity> = emptyList(),
    val supplies: List<SupplyItemEntity> = emptyList(),
    val journal: List<JournalEntryEntity> = emptyList(),
    val milestones: List<MilestoneEntity> = emptyList(),
    val reminders: List<CustomReminderEntity> = emptyList(),
    val nowMs: Long = System.currentTimeMillis(),
    val timeline: ScheduleEngine.BuildResult? = null,
    val simulation: PkSimulationResult? = null,
    val startMs: Long = 0L,
    val todayDayOffset: Double = 0.0,
    val currentLevelPgMl: Double = 0.0,
    val currentRatePgMlPerDay: Double = 0.0,
    val labPoints: List<LabPoint> = emptyList(),
    val suggestedSite: InjectionSiteInfo = InjectionSites.ALL.first(),
    val shotDates: Set<LocalDate> = emptySet(),
    val statusBanner: String? = null,
    val whatIfBlock: RegimenBlockEntity? = null,
    val whatIfCurve: List<Pair<Double, Double>> = emptyList()
)

class PhosphorViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as PhosphorApp
    private val repo = app.repo
    private val dao = app.db.dao()
    val store = app.store

    private val nowTicker = MutableStateFlow(System.currentTimeMillis())
    private val bannerFlow = MutableStateFlow<String?>(null)
    private val whatIfFlow = MutableStateFlow<RegimenBlockEntity?>(null)

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repo.ensureSeeded()
            NotificationScheduler.rescheduleAll(app)
            PhosphorWidgets.updateAll(app)
        }
        // Live 1-second tick for elapsed counter & status
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                nowTicker.value = System.currentTimeMillis()
            }
        }
    }

    // Group flows cleanly so combine stays readable & type-safe
    private val dbGroupA = combine(
        dao.observeBlocks(),
        dao.observeInjections(),
        dao.observePresets(),
        dao.observeLabs()
    ) { b, i, p, l -> Quad(b, i, p, l) }

    private val dbGroupB = combine(
        dao.observeVials(),
        dao.observeSupplies(),
        dao.observeJournal(),
        dao.observeMilestones(),
        dao.observeReminders()
    ) { v, s, j, m, r -> Quint(v, s, j, m, r) }

    val uiState: StateFlow<PhosphorUiState> = combine(
        store.flow,
        dbGroupA,
        dbGroupB,
        nowTicker,
        combine(bannerFlow, whatIfFlow) { b, w -> b to w }
    ) { prefs, a, b, nowMs, extras ->
        val (blocks, injections, presets, labs) = a
        val (vials, supplies, journal, milestones, reminders) = b
        val (banner, whatIf) = extras

        val startMs = ScheduleEngine.startEpochMs(prefs.startDateIso, prefs.defaultHour, prefs.defaultMinute)
        val todayDay = ScheduleEngine.dayOffsetOf(nowMs, startMs)
        val timeline = ScheduleEngine.buildTimeline(
            blocks = blocks,
            actuals = injections,
            startMs = startMs,
            horizonDays = max(400.0, todayDay + 380.0),
            anchorMode = prefs.anchorMode,
            nowMs = nowMs
        )

        val span = prefs.chartRange.days ?: max(45.0, minOf(180.0, todayDay + 35.0))
        // Anchor chart window to whole days so 1s clock ticks never restart animations or reset zoom/pan.
        val todayWhole = kotlin.math.floor(todayDay)
        val winStart = when (prefs.chartRange) {
            ChartRange.AUTO -> max(0.0, todayWhole - span * 0.45)
            ChartRange.D30, ChartRange.D60 -> max(0.0, todayWhole - span * 0.40)
            else -> max(0.0, todayWhole - span * 0.25)
        }
        val winEnd = winStart + span

        val sim = PkEngine.simulate(
            events = timeline.allEvents,
            steadyStateEvents = timeline.steadyStateSpecs,
            startDay = winStart,
            endDay = winEnd,
            todayDay = todayDay,
            targetLowPgMl = prefs.targetLowPgMl,
            targetHighPgMl = prefs.targetHighPgMl,
            calibration = prefs.calibrationFactor,
            sampleCount = 240,
            includeScatter = prefs.showUncertainty
        )

        val labPoints = labs.mapNotNull { lab ->
            lab.e2PgMl?.let { e2 ->
                LabPoint(
                    dayOffset = ScheduleEngine.dayOffsetOf(lab.timestampMs, startMs),
                    timestampMs = lab.timestampMs,
                    levelPgMl = e2,
                    note = lab.timingTag
                )
            }
        }

        val currentLevel = PkEngine.evaluateAt(todayDay, timeline.allEvents, prefs.calibrationFactor)
        val currentRate = PkEngine.evaluateDerivativeAt(todayDay, timeline.allEvents, prefs.calibrationFactor)

        val routeFilter = timeline.primaryEster.route
        val siteCandidates = InjectionSites.ALL.filter {
            if (routeFilter == "SubQ") it.route == "SubQ" else it.route == "IM"
        }.ifEmpty { InjectionSites.ALL }
        val lastUsedBySite = injections.filter { it.status == "LOGGED" }
            .groupBy { it.siteId }
            .mapValues { (_, list) -> list.maxOf { it.timestampMs } }
        val suggested = siteCandidates.minByOrNull { lastUsedBySite[it.id] ?: 0L } ?: siteCandidates.first()

        val shotDates = timeline.allEvents
            .filter { !it.isSkipped }
            .map { ScheduleEngine.localDateOf(it.timestampMs, ZoneId.systemDefault()) }
            .toSet()

        // Optional What-If ghost overlay curve
        val whatIfCurve = if (whatIf != null) {
            val ghostTl = ScheduleEngine.buildTimeline(
                blocks = listOf(whatIf),
                actuals = emptyList(),
                startMs = startMs,
                horizonDays = winEnd + 20.0,
                anchorMode = prefs.anchorMode,
                nowMs = nowMs
            )
            sim.samples.map { s ->
                s.dayOffset to PkEngine.evaluateAt(s.dayOffset, ghostTl.allEvents, prefs.calibrationFactor)
            }
        } else emptyList()

        PhosphorUiState(
            prefs = prefs,
            blocks = blocks,
            injections = injections,
            presets = presets,
            labs = labs,
            vials = vials,
            supplies = supplies,
            journal = journal,
            milestones = milestones,
            reminders = reminders,
            nowMs = nowMs,
            timeline = timeline,
            simulation = sim,
            startMs = startMs,
            todayDayOffset = todayDay,
            currentLevelPgMl = currentLevel,
            currentRatePgMlPerDay = currentRate,
            labPoints = labPoints,
            suggestedSite = suggested,
            shotDates = shotDates,
            statusBanner = banner,
            whatIfBlock = whatIf,
            whatIfCurve = whatIfCurve
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PhosphorUiState())

    private data class Quad<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)
    private data class Quint<A, B, C, D, E>(val a: A, val b: B, val c: C, val d: D, val e: E)

    fun flashBanner(msg: String) {
        bannerFlow.value = msg
        viewModelScope.launch {
            delay(2800L)
            if (bannerFlow.value == msg) bannerFlow.value = null
        }
    }

    fun updatePrefs(transform: (AppPreferences) -> AppPreferences) {
        viewModelScope.launch(Dispatchers.IO) {
            store.update(transform)
            syncSystemEffects()
        }
    }

    fun logInjection(entity: InjectionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val prefs = store.current()
            repo.logInjectionAndUpdateInventory(
                entity = entity,
                autoDecrementVial = prefs.autoDecrementVial,
                autoDecrementSupplies = prefs.autoDecrementSupplies
            )
            store.update { it.copy(snoozedUntilMs = 0L) }
            syncSystemEffects()
            flashBanner(
                if (entity.status == "SKIPPED") "Marked skipped"
                else if (entity.overrideNextIntervalDays != null) "Logged · next in ${fmtCompact(entity.overrideNextIntervalDays)}d"
                else "Logged ${fmtCompact(entity.doseMg)}mg ${EsterType.fromNameSafe(entity.esterName).shortCode}"
            )
        }
    }

    fun deleteInjection(item: InjectionEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteInjection(item)
            syncSystemEffects()
            flashBanner("Injection removed")
        }
    }

    fun snoozeShot(delayMs: Long, label: String) {
        viewModelScope.launch(Dispatchers.IO) {
            store.update { it.copy(snoozedUntilMs = System.currentTimeMillis() + delayMs) }
            NotificationScheduler.rescheduleAll(app)
            flashBanner("Snoozed ($label)")
        }
    }

    fun upsertBlock(block: RegimenBlockEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertBlock(block)
            syncSystemEffects()
        }
    }

    fun updatePrimaryCycle(ester: EsterType, doseMg: Double, intervalDays: Double) {
        viewModelScope.launch(Dispatchers.IO) {
            val blocks = dao.getBlocks()
            val primary = blocks.filter { it.isRepeating }.maxByOrNull { it.fromDay }
            val updated = if (primary != null) {
                primary.copy(
                    esterName = ester.name,
                    doseMg = doseMg.coerceAtLeast(0.01),
                    intervalDays = intervalDays.coerceAtLeast(0.25)
                )
            } else {
                val today = LocalDate.now()
                val startDate = runCatching { LocalDate.parse(store.current().startDateIso) }.getOrDefault(today)
                RegimenBlockEntity(
                    isRepeating = true,
                    esterName = ester.name,
                    doseMg = doseMg.coerceAtLeast(0.01),
                    intervalDays = intervalDays.coerceAtLeast(0.25),
                    fromDay = ChronoUnit.DAYS.between(startDate, today).coerceAtLeast(0L).toDouble(),
                    label = "Primary"
                )
            }
            dao.upsertBlock(updated)
            syncSystemEffects()
            flashBanner("Cycle set: ${fmtCompact(updated.doseMg)}mg ${ester.shortCode} every ${fmtCompact(updated.intervalDays)}d")
        }
    }

    fun deleteBlock(block: RegimenBlockEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteBlock(block)
            syncSystemEffects()
        }
    }

    fun savePreset(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val blocks = dao.getBlocks()
            val presets = dao.getPresets()
            if (presets.size >= 24) {
                flashBanner("Max 24 preset slots reached")
                return@launch
            }
            val clean = name.trim().ifBlank { "Preset ${presets.size + 1}" }
            dao.upsertPreset(
                SavedPresetEntity(
                    name = clean,
                    createdAtMs = System.currentTimeMillis(),
                    blocksJson = repo.json.encodeToString(blocks)
                )
            )
            flashBanner("Saved '$clean'")
        }
    }

    fun loadPreset(preset: SavedPresetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val parsed = runCatching {
                repo.json.decodeFromString<List<RegimenBlockEntity>>(preset.blocksJson)
            }.getOrNull() ?: return@launch
            dao.clearBlocks()
            dao.insertBlocks(parsed.map { it.copy(id = 0) })
            store.update { it.copy(regimenName = preset.name) }
            syncSystemEffects()
            flashBanner("Loaded '${preset.name}'")
        }
    }

    fun deletePreset(preset: SavedPresetEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deletePreset(preset) }
    }

    fun setWhatIf(block: RegimenBlockEntity?) {
        whatIfFlow.value = block
    }

    fun upsertLab(lab: LabResultEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertLab(lab)
            flashBanner("Lab result saved")
        }
    }

    fun deleteLab(lab: LabResultEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteLab(lab) }
    }

    fun fitCalibrationToLabs() {
        viewModelScope.launch(Dispatchers.IO) {
            val st = uiState.value
            val tl = st.timeline ?: return@launch
            if (st.labPoints.isEmpty()) {
                flashBanner("Add an E2 bloodwork result first")
                return@launch
            }
            val factor = PkEngine.fitCalibrationToLabs(st.labPoints, tl.allEvents)
            store.update { it.copy(calibrationFactor = factor) }
            syncSystemEffects()
            flashBanner("Calibrated to ×${String.format("%.2f", factor)}")
        }
    }

    fun upsertVial(vial: VialEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertVial(vial)
            flashBanner("Vial saved")
        }
    }

    fun deleteVial(vial: VialEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteVial(vial) }
    }

    fun upsertSupply(item: SupplyItemEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.upsertSupply(item) }
    }

    fun deleteSupply(item: SupplyItemEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteSupply(item) }
    }

    fun upsertJournal(entry: JournalEntryEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertJournal(entry)
            flashBanner(if (entry.id == 0L) "Note saved" else "Note updated")
        }
    }

    fun deleteJournal(entry: JournalEntryEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteJournal(entry) }
    }

    fun upsertMilestone(m: MilestoneEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertMilestone(m)
            flashBanner("Milestone saved")
        }
    }

    fun deleteMilestone(m: MilestoneEntity) {
        viewModelScope.launch(Dispatchers.IO) { dao.deleteMilestone(m) }
    }

    fun upsertReminder(r: CustomReminderEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertReminder(r)
            NotificationScheduler.rescheduleAll(app)
            flashBanner("Reminder saved · ${ReminderEngine.summarizeRule(r.toRule())}")
        }
    }

    fun deleteReminder(r: CustomReminderEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteReminder(r)
            NotificationScheduler.rescheduleAll(app)
        }
    }

    fun markReminderDoneToday(r: CustomReminderEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.upsertReminder(r.copy(lastCompletedDateIso = LocalDate.now().toString()))
            flashBanner("Completed '${r.title}'")
        }
    }

    fun exportBackup(passphrase: String?, onResult: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            val plain = repo.exportBackupJson()
            val out = if (!passphrase.isNullOrBlank()) BackupCrypto.encrypt(plain, passphrase) else plain
            onResult(out)
        }
    }

    fun importBackup(payload: String, passphrase: String?, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val json = if (BackupCrypto.isEncrypted(payload)) {
                    require(!passphrase.isNullOrBlank()) { "Passphrase required for encrypted backup" }
                    BackupCrypto.decrypt(payload, passphrase)
                } else payload
                repo.importBackupJson(json)
                syncSystemEffects()
            }.onSuccess {
                onResult(true, "Backup imported successfully")
            }.onFailure { e ->
                onResult(false, e.message ?: "Import failed")
            }
        }
    }

    fun exportCsv(onResult: (String) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) { onResult(repo.exportInjectionsCsv()) }
    }

    fun resetToDefaultSeed() {
        viewModelScope.launch(Dispatchers.IO) {
            val p = store.current()
            repo.seedDefaultState(p.startDateIso, p.defaultHour, p.defaultMinute)
            store.update { it.copy(calibrationFactor = 1.0, snoozedUntilMs = 0L) }
            syncSystemEffects()
            flashBanner("App data reset")
        }
    }

    fun wipeAllData() {
        viewModelScope.launch(Dispatchers.IO) {
            repo.wipeAllData()
            syncSystemEffects()
            flashBanner("All local data wiped")
        }
    }

    fun switchIconAlias(target: DiscreetIconAlias) {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = app.packageManager
            val pkg = app.packageName
            DiscreetIconAlias.entries.forEach { alias ->
                val state = if (alias == target) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                } else {
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                }
                pm.setComponentEnabledSetting(
                    ComponentName(pkg, "$pkg${alias.classSuffix}"),
                    state,
                    PackageManager.DONT_KILL_APP
                )
            }
            store.update { it.copy(iconAlias = target) }
            flashBanner("Launcher icon set to ${target.label}")
        }
    }

    fun toggleChecklistItem(key: String) {
        viewModelScope.launch(Dispatchers.IO) {
            store.update { p ->
                val set = p.checklistDoneCsv.split(",").filter { it.isNotBlank() }.toMutableSet()
                if (!set.add(key)) set.remove(key)
                p.copy(checklistDoneCsv = set.joinToString(","))
            }
        }
    }

    fun refreshWidgetsAndAlarms() {
        viewModelScope.launch(Dispatchers.IO) { syncSystemEffects() }
    }

    private suspend fun syncSystemEffects() {
        NotificationScheduler.rescheduleAll(app)
        PhosphorWidgets.updateAll(app)
    }
}
