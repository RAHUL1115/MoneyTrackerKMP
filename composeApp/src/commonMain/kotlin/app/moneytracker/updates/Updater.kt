package app.moneytracker.updates

import app.moneytracker.core.Log
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Where the app's own update is, as App updates shows it. */
sealed interface UpdateState {
    /** Nothing newer. [checkedAt] is the last successful check in epoch milliseconds, 0 if never. */
    data class UpToDate(val checkedAt: Long) : UpdateState
    data object Checking : UpdateState
    /** Found but not downloaded: [waitsForWifi] when it won't use mobile data by itself, otherwise the download was cancelled. */
    data class Available(val release: Release, val waitsForWifi: Boolean) : UpdateState
    data class Downloading(val release: Release, val doneBytes: Long) : UpdateState
    /** Downloaded and checked: installs when the person taps Install. */
    data class Ready(val release: Release) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Problem(val kind: UpdateProblem, val release: Release?) : UpdateState
}

enum class UpdateProblem {
    /** GitHub couldn't be reached, or the download broke off. */
    NO_CONNECTION,
    NO_SPACE,
    /** The file isn't the one the release lists; it was deleted. */
    MISMATCH,
    /** The file isn't signed like the installed app; it was deleted. */
    WRONG_SIGNATURE,
    /** Install was cancelled on Android's screen; the file is kept. */
    ANDROID_CANCELLED,
    /** Android refused the install for another reason; the file is kept. */
    INSTALL_FAILED,
}

/** What the updater needs from the phone. Downloads go to one update file, replaced by each new download. */
interface UpdateDevice {
    /** The version installed now, or null when it can't be read. */
    val installed: ReleaseVersion?
    suspend fun fetchText(url: String): String?
    /** True on Wi-Fi or another connection that isn't charged by the amount used. */
    fun onUnmeteredNetwork(): Boolean
    fun freeBytes(): Long
    /** Downloads [url] into the update file, reporting bytes so far; false when it didn't finish. Cancellable. */
    suspend fun download(url: String, onProgress: (Long) -> Unit): Boolean
    fun downloadSha256(): String?
    /** True when the downloaded APK is MoneyTracker signed with the same key as the installed app. */
    fun downloadSignedLikeThisApp(): Boolean
    fun hasDownload(): Boolean
    fun deleteDownload()
    /** A note about the ready update that survives a restart; null when there is none (setting null forgets it). */
    var readyNote: String?
    /** The silent "Update ready" notification for [release]; null takes it away. */
    fun showReady(release: Release?)
    /** Hands the downloaded file to Android's installer; the app closes when it succeeds. */
    fun startInstall(release: Release)
}

/**
 * Checks GitHub for a newer release, downloads it, and makes sure it's the real one before offering to install it:
 * the checksum must match the release and the file must be signed like the installed app. Nothing installs without a
 * tap. Its functions block or suspend; the caller runs them (and cancels a download) in its own scope.
 */
class Updater(private val device: UpdateDevice, private val now: () -> Long) {
    private val current = MutableStateFlow<UpdateState>(UpdateState.UpToDate(0))
    val state: StateFlow<UpdateState> = current

    /** After the app starts: a ready update that's still newer than the installed app waits again; anything else goes. */
    fun restore(checkedAt: Long) {
        val ready = device.readyNote?.let(::readNote)?.takeIf { device.hasDownload() }
        val installed = device.installed
        current.value = if (ready != null && installed != null && ready.version > installed) {
            UpdateState.Ready(ready)
        } else {
            forgetDownload()
            UpdateState.UpToDate(checkedAt)
        }
    }

    /**
     * Asks GitHub and, when there's something newer, downloads and checks it. Returns true when GitHub answered
     * (the caller remembers when). [mobileData] lets the download run on a metered connection.
     */
    suspend fun check(mobileData: Boolean): Boolean {
        val before = current.value
        if (before is UpdateState.Downloading || before is UpdateState.Installing) return false
        current.value = UpdateState.Checking
        val installed = device.installed
        val json = device.fetchText(GitHubReleases.API_URL)
        if (json == null || installed == null) {
            current.value = if (before is UpdateState.Ready) before else UpdateState.Problem(UpdateProblem.NO_CONNECTION, null)
            return false
        }
        val release = GitHubReleases.newestFor(json, installed)
        Log.i("Update") { "installed ${installed.display()}, newest offered ${release?.version?.display() ?: "none"}" }
        when {
            release == null -> { forgetDownload(); current.value = UpdateState.UpToDate(now()) }
            before is UpdateState.Ready && before.release.tag == release.tag && device.hasDownload() -> current.value = before
            !mobileData && !device.onUnmeteredNetwork() -> current.value = UpdateState.Available(release, waitsForWifi = true)
            else -> download(release)
        }
        return true
    }

    /** A download in progress was stopped (the caller cancelled the job running [check]): the update stays available. */
    fun downloadCancelled() {
        val release = (current.value as? UpdateState.Downloading)?.release ?: return
        forgetDownload()
        current.value = UpdateState.Available(release, waitsForWifi = false)
    }

    /** The person tapped Install. */
    fun install() {
        val ready = when (val s = current.value) {
            is UpdateState.Ready -> s.release
            is UpdateState.Problem -> s.release.takeIf { s.kind.keepsFile() && device.hasDownload() }
            else -> null
        } ?: return
        current.value = UpdateState.Installing(ready)
        device.startInstall(ready)
    }

    /** Android didn't install it: [cancelled] when the person backed out of Android's screen. The file stays. */
    fun installStopped(cancelled: Boolean) {
        val release = (current.value as? UpdateState.Installing)?.release ?: return
        current.value = UpdateState.Problem(if (cancelled) UpdateProblem.ANDROID_CANCELLED else UpdateProblem.INSTALL_FAILED, release)
    }

    private suspend fun download(release: Release) {
        forgetDownload()
        if (device.freeBytes() < release.apkBytes * 2) {
            current.value = UpdateState.Problem(UpdateProblem.NO_SPACE, release)
            return
        }
        current.value = UpdateState.Downloading(release, 0)
        val finished = try {
            device.download(release.apkUrl) { done -> current.value = UpdateState.Downloading(release, done) }
        } catch (e: CancellationException) {
            downloadCancelled()
            throw e
        }
        current.value = when {
            !finished -> { forgetDownload(); UpdateState.Problem(UpdateProblem.NO_CONNECTION, release) }
            else -> verified(release)
        }
    }

    /** Ready when the file is the release's own and signed like this app; otherwise it's deleted. */
    private suspend fun verified(release: Release): UpdateState {
        val expected = release.sha256 ?: release.checksumUrl?.let { device.fetchText(it) }?.let(GitHubReleases::checksumIn)
        val problem = when {
            expected == null || device.downloadSha256() != expected -> UpdateProblem.MISMATCH
            !device.downloadSignedLikeThisApp() -> UpdateProblem.WRONG_SIGNATURE
            else -> null
        }
        if (problem != null) {
            Log.w("Update") { "${release.tag} not offered: $problem" }
            forgetDownload()
            return UpdateState.Problem(problem, release)
        }
        device.readyNote = writeNote(release)
        device.showReady(release)
        return UpdateState.Ready(release)
    }

    private fun forgetDownload() {
        device.deleteDownload()
        device.readyNote = null
        device.showReady(null)
    }

    private fun UpdateProblem.keepsFile() = when (this) {
        UpdateProblem.ANDROID_CANCELLED, UpdateProblem.INSTALL_FAILED -> true
        UpdateProblem.NO_CONNECTION, UpdateProblem.NO_SPACE, UpdateProblem.MISMATCH, UpdateProblem.WRONG_SIGNATURE -> false
    }

    private fun writeNote(r: Release) = listOf(r.tag, r.apkBytes.toString(), r.sha256.orEmpty(), r.apkUrl, r.notes).joinToString("\n")

    private fun readNote(text: String): Release? {
        val parts = text.split("\n", limit = NOTE_PARTS)
        if (parts.size < NOTE_PARTS) return null
        val version = ReleaseVersion.parse(parts[0]) ?: return null
        return Release(parts[0], version, parts[4], parts[3], parts[1].toLongOrNull() ?: 0L, parts[2].ifEmpty { null })
    }

    private companion object {
        const val NOTE_PARTS = 5
    }
}
