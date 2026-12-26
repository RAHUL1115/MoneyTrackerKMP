package app.moneytracker

import android.app.Application
import app.moneytracker.data.DatabaseManager
import app.moneytracker.platform.AndroidLog

class MoneyTrackerApp : Application() {
    val database by lazy { DatabaseManager(this).also { it.open() } }

    /**
     * Unlock state lives with the process, not the activity: a re-created activity (system language change) stays
     * unlocked, while a new process (the app was closed in the background) always asks again. Main thread only.
     */
    var unlocked = false
    /** When the app last left the screen (elapsedRealtime), for re-locking after a while away; 0 = not yet. */
    var backgroundedAt = 0L
    /** True while the app is on screen, so Android's update confirm step can open at once instead of as a notification. */
    var onScreen = false

    /** App updates from GitHub, for the whole process so a download outlives the screen that started it. */
    val updates: app.moneytracker.core.AppUpdates by lazy {
        if (BuildConfig.PLAY_STORE) app.moneytracker.updates.StoreUpdates
        else app.moneytracker.updates.AndroidAppUpdates(this)
    }

    override fun onCreate() {
        super.onCreate()
        AndroidLog.install(this)
        Notifications.createChannels(this)
    }
}
