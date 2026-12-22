package app.moneytracker.updates

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import app.moneytracker.MoneyTrackerApp
import app.moneytracker.core.AppUpdates
import app.moneytracker.core.OneTapInstall
import app.moneytracker.core.outlivingScope
import app.moneytracker.data.Prefs
import app.moneytracker.data.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * The app's updater for the whole process, so a download carries on when screens close. Present only in the GitHub
 * version: the Google Play build has no install permission ([supported] is false there), and an app store that
 * installed the app keeps updating it.
 */
class AndroidAppUpdates(private val ctx: Context) : AppUpdates {
    private val updater = Updater(AndroidUpdateDevice(ctx)) { System.currentTimeMillis() }
    private val scope = outlivingScope(Dispatchers.IO)
    private var job: Job? = null
    private var installOnReturn = false
    private val permission = MutableStateFlow(readPermission())
    private val settings: SettingsStore? get() = (ctx as? MoneyTrackerApp)?.database?.repo?.settingsStore

    override val supported: Boolean = selfUpdateAllowed()
    override val state: StateFlow<UpdateState> = updater.state
    override val oneTapInstall: StateFlow<OneTapInstall> = permission

    init {
        if (supported) updater.restore(settings?.settingNow(Prefs.UPDATES_CHECKED) ?: 0L)
    }

    override fun checkNow(mobileData: Boolean) = launchCheck(mobileData || settings?.settingNow(Prefs.UPDATES_MOBILE_DATA) == true)

    override fun checkIfDue() {
        val s = settings ?: return
        val due = s.settingNow(Prefs.UPDATES_CHECKED) < System.currentTimeMillis() - CHECK_EVERY_MS
        if (s.settingNow(Prefs.UPDATES_AUTO) && due) launchCheck(s.settingNow(Prefs.UPDATES_MOBILE_DATA))
    }

    private fun launchCheck(mobileData: Boolean) {
        if (!supported || job?.isActive == true) return
        job = scope.launch {
            if (updater.check(mobileData)) settings?.putSetting(Prefs.UPDATES_CHECKED, System.currentTimeMillis())
        }
    }

    override fun cancelDownload() { job?.cancel() }

    override fun install() { scope.launch { updater.install() } }

    /** Android's answer after an install attempt that didn't go through. */
    fun installStopped(cancelled: Boolean) = updater.installStopped(cancelled)

    override fun openInstallPermission(thenInstall: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        installOnReturn = thenInstall
        val page = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(page) }
    }

    override fun refreshPermission() {
        permission.value = readPermission()
        if (installOnReturn && permission.value != OneTapInstall.NOT_ALLOWED) { installOnReturn = false; install() }
    }

    private fun readPermission(): OneTapInstall = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !ctx.packageManager.canRequestPackageInstalls() -> OneTapInstall.NOT_ALLOWED
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S -> OneTapInstall.ANDROID_ALWAYS_ASKS
        else -> OneTapInstall.ALLOWED
    }

    /** The install permission is in this build (not the Play one) and no app store installed the app. */
    private fun selfUpdateAllowed(): Boolean {
        val pm = ctx.packageManager
        val declared = runCatching {
            pm.getPackageInfo(ctx.packageName, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
                .contains(Manifest.permission.REQUEST_INSTALL_PACKAGES)
        }.getOrDefault(false)
        return declared && installedBy() !in APP_STORES
    }

    @Suppress("DEPRECATION") // getInstallerPackageName is the only way before Android 11
    private fun installedBy(): String? = runCatching {
        val pm = ctx.packageManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) pm.getInstallSourceInfo(ctx.packageName).installingPackageName
        else pm.getInstallerPackageName(ctx.packageName)
    }.getOrNull()

    private companion object {
        /** A little under a day, so opening the app at about the same time each day still checks. */
        const val CHECK_EVERY_MS = 20 * 3_600_000L
        /** Stores that update the app themselves: Google Play and the F-Droid apps. */
        val APP_STORES = setOf(
            "com.android.vending", "org.fdroid.fdroid", "org.fdroid.basic", "com.looker.droidify", "com.machiav3lli.fdroid",
        )
    }
}
