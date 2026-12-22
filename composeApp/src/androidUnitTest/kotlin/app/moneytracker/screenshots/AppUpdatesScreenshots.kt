package app.moneytracker.screenshots

import app.moneytracker.app.Screen
import app.moneytracker.core.OneTapInstall
import app.moneytracker.updates.Release
import app.moneytracker.updates.ReleaseVersion
import app.moneytracker.updates.UpdateState
import org.junit.Test

/** App updates, as the GitHub version shows it: an update ready, a download in progress, and Help & about's row. */
private val sample = Release(
    tag = "v0.5.1-beta4", version = ReleaseVersion.parse("0.5.1-beta4")!!,
    notes = "In the new layout, Insights shows how this month compares with your usual month.",
    apkUrl = "https://example.invalid/a.apk", apkBytes = 10_276_044,
)

private fun ScreenshotTest.updatesIn(state: UpdateState, oneTap: OneTapInstall = OneTapInstall.ALLOWED) =
    quietPlatform.copy(updates = QuietUpdates(state, supported = true, oneTap = oneTap))

class NewAppUpdatesScreenshots : ScreenshotTest(newLayout = true) {
    @Test fun ready() { platform = updatesIn(UpdateState.Ready(sample)); show(Screen.AppUpdates); shoot("app_updates_ready") }
    @Test fun downloading() {
        platform = updatesIn(UpdateState.Downloading(sample, 6_400_000), OneTapInstall.NOT_ALLOWED)
        show(Screen.AppUpdates); shoot("app_updates_downloading")
    }
    @Test fun upToDate() { platform = updatesIn(UpdateState.UpToDate(0)); show(Screen.MoreHub("help")); shoot("help_about_updates") }
}

class ClassicAppUpdatesScreenshots : ScreenshotTest(newLayout = false) {
    @Test fun ready() { platform = updatesIn(UpdateState.Ready(sample)); show(Screen.AppUpdates); shoot("app_updates_ready") }
    @Test fun about() { platform = updatesIn(UpdateState.UpToDate(0)); show(Screen.About); shoot("about_updates") }
}
