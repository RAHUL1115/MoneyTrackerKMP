package app.moneytracker

import android.app.Activity
import app.moneytracker.core.WebDashboardControl
import app.moneytracker.core.WebDashboardState
import kotlinx.coroutines.flow.MutableStateFlow

/** The Play package contains no HTTP dashboard service or browser assets. */
@Suppress("UNUSED_PARAMETER")
class AndroidWebDashboardControl(
    activity: Activity,
    askNotificationPermission: (then: (Boolean) -> Unit) -> Unit,
) : WebDashboardControl {
    override val dashboardAvailable = false
    override val state = MutableStateFlow(WebDashboardState())
    override fun refreshWebDashboard() = Unit
    override fun startWebDashboard(onResult: (Boolean) -> Unit) = onResult(false)
    override fun stopWebDashboard() = Unit
    override fun disconnectWebComputer(id: String) = Unit
    override fun setWebPassword(password: String?) = Unit
    override fun openWifiSettings() = Unit
}
