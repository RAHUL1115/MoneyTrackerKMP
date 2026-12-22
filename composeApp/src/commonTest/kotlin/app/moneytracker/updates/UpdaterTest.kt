package app.moneytracker.updates

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

class ReleaseVersionTest {
    private fun v(text: String) = ReleaseVersion.parse(text)!!

    @Test fun readsTagsAndShowsThemPlainly() {
        assertEquals("0.5.1 beta 3", v("v0.5.1-beta3").display())
        assertEquals("1.0.0", v("1.0.0").display())
        assertNull(ReleaseVersion.parse("nightly"))
    }

    @Test fun aBetaComesBeforeItsStableVersion() {
        assertTrue(v("0.5.1-beta3") < v("0.5.1-beta4"))
        assertTrue(v("0.5.1-beta9") < v("0.5.1"))
        assertTrue(v("0.5.1") < v("0.5.2-beta1"))
        assertTrue(v("0.5.1-beta10") > v("0.5.1-beta9"))
    }

    @Test fun betasAreOfferedUntilTheStableOnePointZero() {
        assertTrue(offersBetas(v("0.5.1-beta3")))
        assertTrue(offersBetas(v("1.0.0-beta1")))
        assertFalse(offersBetas(v("1.0.0")))
        assertFalse(offersBetas(v("1.2.0-beta1")))
    }
}

class GitHubReleasesTest {
    private val json = """[
      {"tag_name":"v1.0.0-beta1","draft":false,"prerelease":true,"body":"Beta","assets":[
        {"name":"MoneyTracker-v1.0.0-beta1.apk","size":10276044,"browser_download_url":"https://x/b.apk","digest":"sha256:ABCDEF${"0".repeat(58)}"}]},
      {"tag_name":"v0.9.0","draft":false,"prerelease":false,"body":"Stable\r\nnotes","assets":[
        {"name":"MoneyTracker-v0.9.0.apk","size":9000000,"browser_download_url":"https://x/s.apk"},
        {"name":"MoneyTracker-v0.9.0.apk.sha256","size":90,"browser_download_url":"https://x/s.apk.sha256"}]},
      {"tag_name":"v2.0.0","draft":true,"assets":[{"name":"MoneyTracker-v2.0.0.apk","size":1,"browser_download_url":"https://x/d.apk"}]},
      {"tag_name":"v0.8.0","draft":false,"assets":[]}
    ]"""

    @Test fun offersTheNewestBetaBeforeOnePointZero() {
        val r = GitHubReleases.newestFor(json, ReleaseVersion.parse("0.5.1-beta3")!!)!!
        assertEquals("v1.0.0-beta1", r.tag)
        assertEquals("abcdef" + "0".repeat(58), r.sha256)
        assertEquals(10276044L, r.apkBytes)
    }

    @Test fun skipsDraftsReleasesWithoutAnApkAndOlderVersions() {
        val tags = GitHubReleases.parse(json).map { it.tag }
        assertEquals(listOf("v1.0.0-beta1", "v0.9.0"), tags)
        assertNull(GitHubReleases.newestFor(json, ReleaseVersion.parse("1.0.0-beta1")!!))
    }

    @Test fun stableOnlyFromOnePointZero() {
        val stableJson = json.replace("v0.9.0", "v1.1.0")
        assertEquals("v1.1.0", GitHubReleases.newestFor(stableJson, ReleaseVersion.parse("1.0.0")!!)?.tag)
        assertEquals("https://x/s.apk.sha256", GitHubReleases.newestFor(stableJson, ReleaseVersion.parse("1.0.0")!!)?.checksumUrl)
    }

    @Test fun readsTheChecksumFile() {
        val hash = "a".repeat(64)
        assertEquals(hash, GitHubReleases.checksumIn("$hash  MoneyTracker-v0.9.0.apk\n"))
        assertNull(GitHubReleases.checksumIn("not a checksum"))
    }

    @Test fun unreadableTextGivesNothing() {
        assertTrue(GitHubReleases.parse("<html>rate limited</html>").isEmpty())
    }
}

class UpdaterTest {
    private val goodHash = "c".repeat(64)
    private fun releasesJson(tag: String = "v0.5.1-beta4") = """[{"tag_name":"$tag","draft":false,"body":"New",
        "assets":[{"name":"MoneyTracker-$tag.apk","size":1000,"browser_download_url":"https://x/a.apk","digest":"sha256:$goodHash"}]}]"""

    private class FakeDevice(var json: String?) : UpdateDevice {
        override val installed = ReleaseVersion.parse("0.5.1-beta3")
        var unmetered = true
        var free = 1_000_000L
        var downloadWorks = true
        var hash: String? = null
        var signedLikeThisApp = true
        var file = false
        override var readyNote: String? = null
        var announced = 0
        var installedRelease: Release? = null
        override suspend fun fetchText(url: String) = json
        override fun onUnmeteredNetwork() = unmetered
        override fun freeBytes() = free
        override suspend fun download(url: String, onProgress: (Long) -> Unit): Boolean { onProgress(500); file = downloadWorks; return downloadWorks }
        override fun downloadSha256() = hash
        override fun downloadSignedLikeThisApp() = signedLikeThisApp
        override fun hasDownload() = file
        override fun deleteDownload() { file = false }
        override fun showReady(release: Release?) { if (release != null) announced++ }
        override fun startInstall(release: Release) { installedRelease = release }
    }

    private fun device() = FakeDevice(releasesJson()).apply { hash = goodHash }

    @Test fun downloadsChecksAndWaitsForATap() = runTest {
        val d = device()
        val u = Updater(d) { 42L }
        assertTrue(u.check(mobileData = false))
        val ready = assertIs<UpdateState.Ready>(u.state.value)
        assertEquals("v0.5.1-beta4", ready.release.tag)
        assertEquals(1, d.announced)
        assertNull(d.installedRelease)
        u.install()
        assertEquals("v0.5.1-beta4", d.installedRelease?.tag)
        assertIs<UpdateState.Installing>(u.state.value)
    }

    @Test fun upToDateWhenNothingNewer() = runTest {
        val u = Updater(FakeDevice(releasesJson("v0.5.1-beta3"))) { 42L }
        u.check(mobileData = false)
        assertEquals(UpdateState.UpToDate(42L), u.state.value)
    }

    @Test fun waitsForWifiUnlessMobileDataIsAllowed() = runTest {
        val d = device().apply { unmetered = false }
        val u = Updater(d) { 0L }
        u.check(mobileData = false)
        assertEquals(true, assertIs<UpdateState.Available>(u.state.value).waitsForWifi)
        assertFalse(d.file)
        u.check(mobileData = true)
        assertIs<UpdateState.Ready>(u.state.value)
    }

    @Test fun aFileThatDoesNotMatchIsDeletedNotOffered() = runTest {
        val d = device().apply { hash = "d".repeat(64) }
        val u = Updater(d) { 0L }
        u.check(mobileData = false)
        assertEquals(UpdateProblem.MISMATCH, assertIs<UpdateState.Problem>(u.state.value).kind)
        assertFalse(d.file)
        u.install()
        assertNull(d.installedRelease)
    }

    @Test fun aFileSignedBySomeoneElseIsDeleted() = runTest {
        val d = device().apply { signedLikeThisApp = false }
        val u = Updater(d) { 0L }
        u.check(mobileData = false)
        assertEquals(UpdateProblem.WRONG_SIGNATURE, assertIs<UpdateState.Problem>(u.state.value).kind)
        assertFalse(d.file)
    }

    @Test fun noConnectionAndNoSpace() = runTest {
        val offline = Updater(FakeDevice(null)) { 0L }
        assertFalse(offline.check(mobileData = false))
        assertEquals(UpdateState.Problem(UpdateProblem.NO_CONNECTION, null), offline.state.value)

        val full = Updater(device().apply { free = 10 }) { 0L }
        full.check(mobileData = false)
        assertEquals(UpdateProblem.NO_SPACE, assertIs<UpdateState.Problem>(full.state.value).kind)
    }

    @Test fun cancelledOnAndroidsScreenKeepsTheUpdate() = runTest {
        val d = device()
        val u = Updater(d) { 0L }
        u.check(mobileData = false)
        u.install()
        u.installStopped(cancelled = true)
        assertEquals(UpdateProblem.ANDROID_CANCELLED, assertIs<UpdateState.Problem>(u.state.value).kind)
        d.installedRelease = null
        u.install()
        assertEquals("v0.5.1-beta4", d.installedRelease?.tag)
    }

    @Test fun aReadyUpdateWaitsAgainAfterARestart() = runTest {
        val d = device()
        Updater(d) { 0L }.check(mobileData = false)
        val again = Updater(d) { 0L }
        again.restore(checkedAt = 7L)
        assertEquals("v0.5.1-beta4", assertIs<UpdateState.Ready>(again.state.value).release.tag)

        d.file = false
        again.restore(checkedAt = 7L)
        assertEquals(UpdateState.UpToDate(7L), again.state.value)
    }
}
