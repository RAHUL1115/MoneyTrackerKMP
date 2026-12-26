package app.moneytracker.updates

import app.moneytracker.core.AppUpdates
import app.moneytracker.core.OneTapInstall
import kotlinx.coroutines.flow.MutableStateFlow

/** Play owns updates. Never create a GitHub client, download worker or package installer. */
internal object StoreUpdates : AppUpdates {
    override val supported = false
    override val state = MutableStateFlow<UpdateState>(UpdateState.UpToDate(0))
    override val oneTapInstall = MutableStateFlow(OneTapInstall.NOT_ALLOWED)
    override fun checkNow(mobileData: Boolean) = Unit
    override fun checkIfDue() = Unit
    override fun cancelDownload() = Unit
    override fun install() = Unit
    override fun openInstallPermission(thenInstall: Boolean) = Unit
    override fun refreshPermission() = Unit
}
