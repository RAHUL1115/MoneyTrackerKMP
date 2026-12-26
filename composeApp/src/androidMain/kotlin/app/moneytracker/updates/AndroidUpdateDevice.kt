package app.moneytracker.updates

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import app.moneytracker.UpdateAlerts
import app.moneytracker.UpdateInstallReceiver
import app.moneytracker.core.Log
import app.moneytracker.platform.HttpsNetwork
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext
import kotlinx.coroutines.ensureActive

/** The phone side of [Updater]: GitHub over HTTPS, the update file in the app's own storage, and Android's installer. */
class AndroidUpdateDevice(private val ctx: Context) : UpdateDevice {
    private val dir get() = File(ctx.filesDir, "updates").apply { mkdirs() }
    private val apk get() = File(dir, "update.apk")
    private val note get() = File(dir, "ready.txt")
    private val pm get() = ctx.packageManager

    override val installed: ReleaseVersion?
        get() = runCatching { pm.getPackageInfo(ctx.packageName, 0).versionName }.getOrNull()?.let(ReleaseVersion::parse)

    override suspend fun fetchText(url: String): String? = HttpsNetwork.httpGet(url)

    override fun onUnmeteredNetwork(): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    override fun freeBytes(): Long = dir.usableSpace

    override suspend fun download(url: String, onProgress: (Long) -> Unit): Boolean {
        val part = File(dir, "update.apk.part")
        val done = try {
            val c = URL(url).openConnection() as HttpURLConnection
            try {
                c.connectTimeout = TIMEOUT_MS
                c.readTimeout = TIMEOUT_MS
                c.setRequestProperty("User-Agent", "MoneyTracker")
                c.responseCode == HttpURLConnection.HTTP_OK && copy(c, part, onProgress)
            } finally {
                c.disconnect()
            }
        } catch (e: IOException) {
            Log.w("Update") { "download broke off: ${e.javaClass.simpleName}" }
            false
        }
        if (done) part.renameTo(apk) else part.delete()
        return done && apk.exists()
    }

    /** Copies the response into [to]; a cancelled job stops it (the half file is deleted with the download). */
    private suspend fun copy(c: HttpURLConnection, to: File, onProgress: (Long) -> Unit): Boolean {
        val total = c.inputStream.use { input -> to.outputStream().use { out -> pump(input, out, onProgress) } }
        onProgress(total)
        return true
    }

    /** Moves bytes from [input] to [out] in chunks, reporting progress now and then; returns how many. */
    private suspend fun pump(input: InputStream, out: OutputStream, onProgress: (Long) -> Unit): Long {
        val buffer = ByteArray(BUFFER)
        var total = 0L
        var reported = 0L
        var n = input.read(buffer)
        while (n >= 0) {
            coroutineContext.ensureActive()
            out.write(buffer, 0, n)
            total += n
            if (total - reported >= REPORT_EVERY) { reported = total; onProgress(total) }
            n = input.read(buffer)
        }
        return total
    }

    override fun downloadSha256(): String? = runCatching {
        val digest = MessageDigest.getInstance("SHA-256")
        apk.inputStream().use { input ->
            val buffer = ByteArray(BUFFER)
            var count = input.read(buffer)
            while (count != -1) {
                digest.update(buffer, 0, count)
                count = input.read(buffer)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }.getOrNull()

    override fun downloadSignedLikeThisApp(): Boolean {
        val archive = archiveInfo(apk.path) ?: return false
        if (archive.packageName != ctx.packageName) return false
        val mine = signers(pm.getPackageInfo(ctx.packageName, SIGNATURE_FLAGS))
        return mine.isNotEmpty() && signers(archive) == mine
    }

    override fun hasDownload(): Boolean = apk.exists()

    override fun deleteDownload() { apk.delete(); File(dir, "update.apk.part").delete() }

    override var readyNote: String?
        get() = note.takeIf { it.exists() }?.readText()
        set(value) { if (value == null) note.delete() else note.writeText(value) }

    override fun showReady(release: Release?) {
        if (release == null) UpdateAlerts.cancelReady(ctx) else UpdateAlerts.showReady(ctx, release.version.display())
    }

    override fun startInstall(release: Release) {
        UpdateAlerts.cancelReady(ctx)
        UpdateAlerts.rememberInstalling(ctx, release.version.display())
        try {
            installSession()
        } catch (e: IOException) {
            Log.w("Update") { "installer session failed: ${e.javaClass.simpleName}" }
            UpdateInstallReceiver.reportStopped(ctx, cancelled = false)
        } catch (e: SecurityException) {
            Log.w("Update") { "installer refused: ${e.javaClass.simpleName}" }
            UpdateInstallReceiver.reportStopped(ctx, cancelled = false)
        }
    }

    /** One install session for the downloaded APK; Android reports how it went to [UpdateInstallReceiver]. */
    private fun installSession() {
        val installer = pm.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, apk.length()).use { out ->
                apk.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
            val result = Intent(ctx, UpdateInstallReceiver::class.java).setAction(UpdateInstallReceiver.ACTION_RESULT)
            session.commit(PendingIntent.getBroadcast(ctx, 0, result, flags).intentSender)
        }
    }

    @Suppress("DEPRECATION") // GET_SIGNATURES is the only way before Android 9
    private fun archiveInfo(path: String): PackageInfo? = pm.getPackageArchiveInfo(path, SIGNATURE_FLAGS)

    /** SHA-256 of each certificate the package is signed with. */
    @Suppress("DEPRECATION") // signatures is the only field before Android 9
    private fun signers(info: PackageInfo): Set<String> {
        val certs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.signingInfo?.apkContentsSigners else info.signatures
        return certs.orEmpty().map { sig -> MessageDigest.getInstance("SHA-256").digest(sig.toByteArray()).joinToString("") { "%02x".format(it) } }.toSet()
    }

    private companion object {
        const val TIMEOUT_MS = 20_000
        const val BUFFER = 64 * 1024
        const val REPORT_EVERY = 256 * 1024L
        @Suppress("DEPRECATION")
        val SIGNATURE_FLAGS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
    }
}
