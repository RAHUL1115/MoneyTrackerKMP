package app.moneytracker.updates

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import app.moneytracker.core.AppUpdates
import app.moneytracker.core.LocalPlatform
import app.moneytracker.core.OneTapInstall
import app.moneytracker.core.rememberSetting
import app.moneytracker.core.tr
import app.moneytracker.data.Prefs
import app.moneytracker.designsystem.classic.short
import app.moneytracker.settings.rememberSettingsModel
import kotlinx.datetime.Clock
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.toLocalDateTime

/** Everything App updates draws, the same in both layouts. */
data class AppUpdatesUi(
    val state: UpdateState,
    val oneTap: OneTapInstall,
    val checkDaily: Boolean,
    val mobileData: Boolean,
    /** The installed version as people read it ("0.5.1 beta 3"). */
    val installed: String,
    val betasOffered: Boolean,
    val now: Long,
)

/** What App updates can do; [install] goes through the one-time permission sheet first when that's still needed. */
class AppUpdatesActions(
    val checkNow: () -> Unit,
    val downloadNow: () -> Unit,
    val cancelDownload: () -> Unit,
    val install: () -> Unit,
    val allowOneTap: (thenInstall: Boolean) -> Unit,
    val setCheckDaily: (Boolean) -> Unit,
    val setMobileData: (Boolean) -> Unit,
    val openReleases: () -> Unit,
)

/** The main button under the status, if there is one. */
enum class UpdateAction { CHECK, DOWNLOAD, CANCEL, INSTALL }

@Composable
fun rememberAppUpdates(): Pair<AppUpdatesUi, AppUpdatesActions> {
    val platform = LocalPlatform.current
    val updates = platform.updates
    val model = rememberSettingsModel()
    val state by updates.state.collectAsState()
    val oneTap by updates.oneTapInstall.collectAsState()
    val daily by rememberSetting(Prefs.UPDATES_AUTO)
    val mobile by rememberSetting(Prefs.UPDATES_MOBILE_DATA)
    val version = platform.appInfo.appVersion
    val installed = remember(version) { ReleaseVersion.parse(version) }
    val ui = AppUpdatesUi(state, oneTap, daily, mobile, installed?.display() ?: version, installed?.let(::offersBetas) ?: true,
        Clock.System.now().toEpochMilliseconds())
    val actions = remember(updates, model) { actionsFor(updates, platform.appInfo::openUrl) { s, v -> model.save(s, v) } }
    return ui to actions
}

private fun actionsFor(updates: AppUpdates, openUrl: (String) -> Unit, save: (app.moneytracker.data.FlagSetting, Boolean) -> Unit) =
    AppUpdatesActions(
        checkNow = { updates.checkNow() },
        downloadNow = { updates.checkNow(mobileData = true) },
        cancelDownload = updates::cancelDownload,
        install = updates::install,
        allowOneTap = updates::openInstallPermission,
        setCheckDaily = { save(Prefs.UPDATES_AUTO, it) },
        setMobileData = { save(Prefs.UPDATES_MOBILE_DATA, it) },
        openReleases = { openUrl(GitHubReleases.PAGE_URL) },
    )

/** The status in a few words, for the Help & about rows. */
fun shortStatus(state: UpdateState): String = when (state) {
    is UpdateState.UpToDate -> if (state.checkedAt == 0L) tr("Not checked yet") else tr("Up to date")
    UpdateState.Checking -> tr("Checking…")
    is UpdateState.Available -> tr("New version")
    is UpdateState.Downloading -> tr("Downloading")
    is UpdateState.Ready, is UpdateState.Installing -> tr("Update ready")
    is UpdateState.Problem -> if (state.release == null) tr("Couldn't check") else tr("Not installed")
}

fun statusTitle(ui: AppUpdatesUi): String = when (val s = ui.state) {
    is UpdateState.UpToDate -> if (s.checkedAt == 0L) tr("Not checked yet") else tr("Up to date")
    UpdateState.Checking -> tr("Checking for updates…")
    is UpdateState.Available -> tr("{0} is available", s.release.version.display())
    is UpdateState.Downloading -> tr("Downloading {0}", s.release.version.display())
    is UpdateState.Ready -> tr("Update ready")
    is UpdateState.Installing -> tr("Installing {0}…", s.release.version.display())
    is UpdateState.Problem -> problemTitle(s)
}

fun statusDetail(ui: AppUpdatesUi): String = when (val s = ui.state) {
    is UpdateState.UpToDate -> listOfNotNull("MoneyTracker ${ui.installed}", checkedLabel(s.checkedAt, ui.now)).joinToString(" · ")
    UpdateState.Checking -> tr("Asking GitHub for the newest version")
    is UpdateState.Available -> megabytes(s.release.apkBytes) + " · " + if (s.waitsForWifi) tr("waits for Wi-Fi") else tr("download cancelled")
    is UpdateState.Downloading -> tr("{0} of {1}", megabytes(s.doneBytes, unit = false), megabytes(s.release.apkBytes))
    is UpdateState.Ready -> tr("{0} · {1} · downloaded and checked", s.release.version.display(), megabytes(s.release.apkBytes))
    is UpdateState.Installing -> tr("MoneyTracker closes for a few seconds while it updates.")
    is UpdateState.Problem -> problemText(s, ui.installed)
}

fun primaryAction(state: UpdateState): UpdateAction? = when (state) {
    is UpdateState.UpToDate -> UpdateAction.CHECK
    UpdateState.Checking, is UpdateState.Installing -> null
    is UpdateState.Available -> UpdateAction.DOWNLOAD
    is UpdateState.Downloading -> UpdateAction.CANCEL
    is UpdateState.Ready -> UpdateAction.INSTALL
    is UpdateState.Problem -> when (state.kind) {
        UpdateProblem.NO_CONNECTION -> if (state.release == null) UpdateAction.CHECK else UpdateAction.DOWNLOAD
        UpdateProblem.NO_SPACE, UpdateProblem.MISMATCH -> UpdateAction.DOWNLOAD
        UpdateProblem.WRONG_SIGNATURE -> null
        UpdateProblem.ANDROID_CANCELLED, UpdateProblem.INSTALL_FAILED -> UpdateAction.INSTALL
    }
}

fun actionLabel(action: UpdateAction, state: UpdateState): String = when (action) {
    UpdateAction.CHECK -> tr("Check now")
    UpdateAction.DOWNLOAD -> if (state is UpdateState.Problem) tr("Download again") else tr("Download")
    UpdateAction.CANCEL -> tr("Cancel download")
    UpdateAction.INSTALL -> if (state is UpdateState.Problem) tr("Install") else tr("Install now")
}

/** Runs [action] with [actions]; [askFirst] opens the one-time permission sheet when installing still needs it. */
fun perform(action: UpdateAction, ui: AppUpdatesUi, actions: AppUpdatesActions, askFirst: () -> Unit) = when (action) {
    UpdateAction.CHECK -> actions.checkNow()
    UpdateAction.DOWNLOAD -> actions.downloadNow()
    UpdateAction.CANCEL -> actions.cancelDownload()
    UpdateAction.INSTALL -> if (ui.oneTap == OneTapInstall.NOT_ALLOWED) askFirst() else actions.install()
}

/** The release notes of a found update, or null. */
fun releaseNotes(state: UpdateState): String? = when (state) {
    is UpdateState.Ready -> state.release.notes
    is UpdateState.Available -> state.release.notes
    is UpdateState.Downloading -> state.release.notes
    is UpdateState.UpToDate, UpdateState.Checking, is UpdateState.Installing, is UpdateState.Problem -> null
}?.takeIf { it.isNotBlank() }

fun mobileDataText(on: Boolean) = if (on) tr("On · downloads on any connection") else tr("Off · waits for Wi-Fi")

fun betasText(offered: Boolean) =
    if (offered) tr("Included until version 1.0, then stable versions only") else tr("Stable versions only, since version 1.0")

fun oneTapText(oneTap: OneTapInstall) = when (oneTap) {
    OneTapInstall.ALLOWED -> tr("Allowed · no Android install screen")
    OneTapInstall.NOT_ALLOWED -> tr("Not allowed yet · Android shows its install screen")
    OneTapInstall.ANDROID_ALWAYS_ASKS -> tr("Android shows its install screen on this phone")
}

val privacyNote get() = tr("MoneyTracker asks github.com whether there is a new version. It sends nothing about you, your entries or your accounts. Before installing, each download is checked against the release and must carry the same signature as this app.")

val installNote get() = tr("MoneyTracker closes for a few seconds while it updates. Your entries stay as they are. Tap the notification to open it again.")

private fun problemTitle(p: UpdateState.Problem): String = when (p.kind) {
    UpdateProblem.NO_CONNECTION -> if (p.release == null) tr("Couldn't check for updates") else tr("{0} didn't download", p.release.version.display())
    UpdateProblem.NO_SPACE -> tr("Not enough space")
    UpdateProblem.MISMATCH, UpdateProblem.WRONG_SIGNATURE -> tr("{0} wasn't installed", p.release?.version?.display().orEmpty())
    UpdateProblem.ANDROID_CANCELLED -> tr("Android stopped the update")
    UpdateProblem.INSTALL_FAILED -> tr("Android didn't install the update")
}

private fun problemText(p: UpdateState.Problem, installed: String): String = when (p.kind) {
    UpdateProblem.NO_CONNECTION -> tr("No connection to GitHub. It tries again the next time you open the app.")
    UpdateProblem.NO_SPACE -> tr("The update needs {0} free. Free some space, then tap Download again.", megabytes((p.release?.apkBytes ?: 0L) * 2))
    UpdateProblem.MISMATCH -> tr("You still have {0}. The download didn't match the release, so MoneyTracker deleted it instead of installing it. Nothing on your phone changed.", installed)
    UpdateProblem.WRONG_SIGNATURE -> tr("You still have {0}. The file isn't signed like this app, so it was deleted and never installed. Wait for the next release.", installed)
    UpdateProblem.ANDROID_CANCELLED -> tr("Install was cancelled on Android's screen. The update is kept: tap Install to try again.")
    UpdateProblem.INSTALL_FAILED -> tr("The update is kept: tap Install to try again.")
}

/** "checked today, 9:40", "checked yesterday", "checked 3 Dec"; null when never checked. */
private fun checkedLabel(checkedAt: Long, now: Long): String? {
    if (checkedAt == 0L) return null
    val zone = TimeZone.currentSystemDefault()
    val at = Instant.fromEpochMilliseconds(checkedAt).toLocalDateTime(zone)
    val today = Instant.fromEpochMilliseconds(now).toLocalDateTime(zone).date
    return when (at.date) {
        today -> tr("checked today, {0}", "${at.hour}:${at.minute.toString().padStart(2, '0')}")
        today.minus(DatePeriod(days = 1)) -> tr("checked yesterday")
        else -> tr("checked {0}", at.date.short())
    }
}

/** "9.8 MB", or "6.1" with [unit] false. */
fun megabytes(bytes: Long, unit: Boolean = true): String {
    val tenths = (bytes * 10 + MB / 2) / MB
    return "${tenths / 10}.${tenths % 10}" + if (unit) " MB" else ""
}

private const val MB = 1_048_576L
