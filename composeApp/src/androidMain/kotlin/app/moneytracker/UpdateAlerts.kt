package app.moneytracker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.moneytracker.core.LaunchAction
import app.moneytracker.core.Log
import app.moneytracker.core.tr
import java.io.File

/** The silent App updates notifications: an update is ready, Android wants a confirm tap, and the app was updated. */
object UpdateAlerts {
    const val CH_UPDATES = "updates"
    private const val ID_READY = 20
    private const val ID_FINISH = 21
    private const val ID_UPDATED = 22

    private fun createChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        ctx.getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CH_UPDATES, tr("App updates"), NotificationManager.IMPORTANCE_LOW).apply {
                description = tr("Silent notes when a new MoneyTracker version is ready to install, and after it's installed.")
                setShowBadge(false)
            },
        )
    }

    @android.annotation.SuppressLint("MissingPermission")
    private fun post(ctx: Context, id: Int, build: NotificationCompat.Builder.() -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ctx.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) return
        createChannel(ctx)
        val n = NotificationCompat.Builder(ctx, CH_UPDATES).setSmallIcon(R.drawable.ic_notification).setOnlyAlertOnce(true).apply(build).build()
        NotificationManagerCompat.from(ctx).notify(id, n)
    }

    fun showReady(ctx: Context, version: String) = post(ctx, ID_READY) {
        setContentTitle(tr("Update ready: {0}", version))
        setContentText(tr("Downloaded and checked. Install when you're ready."))
        setContentIntent(Launch.pending(ctx, LaunchAction.APP_UPDATES))
        addAction(0, tr("Install"), UpdateInstallReceiver.installNow(ctx))
        addAction(0, tr("What's new"), Launch.pending(ctx, LaunchAction.APP_UPDATES))
    }

    fun cancelReady(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID_READY)

    /** Android wants the person to confirm this install; [confirm] is its own screen for that. */
    fun showFinish(ctx: Context, confirm: Intent) = post(ctx, ID_FINISH) {
        setContentTitle(tr("Tap to finish updating"))
        setContentText(tr("Android wants you to confirm this one."))
        setContentIntent(PendingIntent.getActivity(ctx, ID_FINISH, confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        setAutoCancel(true)
    }

    /** Opening the app takes the "Updated" note and any leftover "finish" note away. */
    fun clearOnOpen(ctx: Context) = NotificationManagerCompat.from(ctx).run { cancel(ID_UPDATED); cancel(ID_FINISH) }

    private fun marker(ctx: Context) = File(File(ctx.filesDir, "updates").apply { mkdirs() }, "installing.txt")

    /** Written just before installing, so the app knows after the update that it was its own. */
    fun rememberInstalling(ctx: Context, version: String) = marker(ctx).writeText(version)

    /** After any update of the app: if it was one of ours, says so and removes the downloaded file. */
    fun afterUpdate(ctx: Context) {
        val marker = marker(ctx)
        val version = marker.takeIf { it.exists() }?.readText() ?: return
        File(ctx.filesDir, "updates").listFiles()?.forEach { it.delete() }
        Log.i("Update") { "updated to $version" }
        post(ctx, ID_UPDATED) {
            setContentTitle(tr("Updated to {0}", version))
            setContentText(tr("Tap to open MoneyTracker."))
            setContentIntent(PendingIntent.getActivity(ctx, ID_UPDATED, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            setAutoCancel(true)
        }
    }
}

/** Android's answers about an update install, and the Install button on the "Update ready" notification. */
class UpdateInstallReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            ACTION_INSTALL -> updates(ctx)?.install()
            ACTION_RESULT -> result(ctx, intent)
        }
    }

    private fun result(ctx: Context, intent: Intent) {
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        Log.i("Update") { "installer status $status" }
        when (status) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> confirm(ctx, intent)
            PackageInstaller.STATUS_SUCCESS -> Unit
            else -> reportStopped(ctx, cancelled = status == PackageInstaller.STATUS_FAILURE_ABORTED)
        }
    }

    /** On screen, Android's confirm step opens straight away; otherwise a notification waits for a tap. */
    private fun confirm(ctx: Context, intent: Intent) {
        @Suppress("DEPRECATION") // the typed getParcelableExtra is Android 13+
        val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT) ?: return reportStopped(ctx, cancelled = false)
        val onScreen = (ctx.applicationContext as? MoneyTrackerApp)?.onScreen == true
        if (onScreen && runCatching { ctx.startActivity(Intent(confirm).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        UpdateAlerts.showFinish(ctx, confirm)
    }

    companion object {
        const val ACTION_RESULT = "app.moneytracker.UPDATE_RESULT"
        private const val ACTION_INSTALL = "app.moneytracker.UPDATE_INSTALL"

        private fun updates(ctx: Context) = (ctx.applicationContext as? MoneyTrackerApp)?.updates

        fun installNow(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
            ctx, 1, Intent(ctx, UpdateInstallReceiver::class.java).setAction(ACTION_INSTALL),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        /** The install didn't go through: the update waits again with the reason. */
        fun reportStopped(ctx: Context, cancelled: Boolean) {
            File(File(ctx.filesDir, "updates"), "installing.txt").delete()
            (updates(ctx) as? app.moneytracker.updates.AndroidAppUpdates)?.installStopped(cancelled)
        }
    }
}
