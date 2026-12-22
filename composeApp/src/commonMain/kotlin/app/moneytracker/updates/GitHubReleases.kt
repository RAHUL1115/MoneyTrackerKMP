package app.moneytracker.updates

import app.moneytracker.domain.ai.MiniJson

/**
 * One published MoneyTracker version and its APK. [sha256] is the APK's checksum when GitHub lists it with the file;
 * otherwise [checksumUrl] points to the release's own .sha256 file.
 */
data class Release(
    val tag: String,
    val version: ReleaseVersion,
    val notes: String,
    val apkUrl: String,
    val apkBytes: Long,
    val sha256: String? = null,
    val checksumUrl: String? = null,
)

/** Reads MoneyTracker's releases from GitHub, which is the only place the updater asks. */
object GitHubReleases {
    const val HOST = "github.com"
    /** The newest releases first; drafts are never listed to the app. */
    const val API_URL = "https://api.github.com/repos/RAHUL1115/MoneyTrackerKMP/releases?per_page=20"
    /** Every version and its notes, for people who want to read further back. */
    const val PAGE_URL = "https://github.com/RAHUL1115/MoneyTrackerKMP/releases"

    /** The newest release someone on [installed] should move to, or null when they're up to date. */
    fun newestFor(json: String, installed: ReleaseVersion): Release? {
        val betas = offersBetas(installed)
        return parse(json).filter { betas || !it.version.isBeta }.filter { it.version > installed }.maxByOrNull { it.version }
    }

    /** Every release in GitHub's list that has a MoneyTracker APK. Unreadable text gives an empty list. */
    fun parse(json: String): List<Release> {
        val list = runCatching { MiniJson.parse(json) as? List<*> }.getOrNull().orEmpty()
        return list.mapNotNull { (it as? Map<*, *>)?.let(::release) }
    }

    /** A published release with a version tag and an APK; drafts and anything else give null. */
    private fun release(r: Map<*, *>): Release? {
        val tag = (r["tag_name"] as? String)?.takeIf { r["draft"] != true } ?: return null
        val version = ReleaseVersion.parse(tag)
        val assets = (r["assets"] as? List<*>).orEmpty().mapNotNull { it as? Map<*, *> }
        val apk = assets.firstOrNull { (it["name"] as? String)?.endsWith(".apk") == true }
        val apkUrl = apk?.get("browser_download_url") as? String
        if (version == null || apk == null || apkUrl == null) return null
        val checksum = assets.firstOrNull { it["name"] == "${apk["name"]}.sha256" }
        return Release(
            tag = tag, version = version, notes = (r["body"] as? String).orEmpty().trim(), apkUrl = apkUrl,
            apkBytes = (apk["size"] as? Number)?.toLong() ?: 0L,
            sha256 = (apk["digest"] as? String)?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase(),
            checksumUrl = checksum?.get("browser_download_url") as? String,
        )
    }

    /** The checksum in a .sha256 file ("<64 hex>  MoneyTracker-v0.5.1.apk"), or null when it has none. */
    fun checksumIn(text: String): String? =
        text.trim().split(Regex("\\s+")).firstOrNull()?.lowercase()?.takeIf { Regex("^[0-9a-f]{64}$").matches(it) }
}
