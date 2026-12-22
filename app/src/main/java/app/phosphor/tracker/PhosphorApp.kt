package app.phosphor.tracker

import android.app.Application
import app.phosphor.tracker.data.AppDatabase
import app.phosphor.tracker.data.PhosphorRepository
import app.phosphor.tracker.data.SettingsStore
import app.phosphor.tracker.notif.NotificationScheduler

class PhosphorApp : Application() {
    lateinit var db: AppDatabase
        private set
    lateinit var store: SettingsStore
        private set
    lateinit var repo: PhosphorRepository
        private set

    override fun onCreate() {
        super.onCreate()
        db = AppDatabase.get(this)
        store = SettingsStore(this)
        repo = PhosphorRepository(this, db, store)
        NotificationScheduler.createChannels(this)
    }
}
