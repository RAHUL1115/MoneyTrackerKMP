package app.moneytracker.updates.classic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneytracker.app.LocalNavigator
import app.moneytracker.core.LocalPlatform
import app.moneytracker.core.OneTapInstall
import app.moneytracker.core.tr
import app.moneytracker.designsystem.classic.Accent
import app.moneytracker.designsystem.classic.BackTopBar
import app.moneytracker.designsystem.classic.BorderColor
import app.moneytracker.designsystem.classic.DividerColor
import app.moneytracker.designsystem.classic.Ink
import app.moneytracker.designsystem.classic.InkSoft
import app.moneytracker.designsystem.classic.PageBackground
import app.moneytracker.designsystem.classic.SubtleText
import app.moneytracker.designsystem.classic.card
import app.moneytracker.settings.classic.SettingRow
import app.moneytracker.settings.classic.SettingRowClassic
import app.moneytracker.updates.AppUpdatesActions
import app.moneytracker.updates.AppUpdatesUi
import app.moneytracker.updates.UpdateAction
import app.moneytracker.updates.UpdateState
import app.moneytracker.updates.actionLabel
import app.moneytracker.updates.betasText
import app.moneytracker.updates.installNote
import app.moneytracker.updates.mobileDataText
import app.moneytracker.updates.oneTapText
import app.moneytracker.updates.perform
import app.moneytracker.updates.primaryAction
import app.moneytracker.updates.privacyNote
import app.moneytracker.updates.rememberAppUpdates
import app.moneytracker.updates.releaseNotes
import app.moneytracker.updates.statusDetail
import app.moneytracker.updates.statusTitle

/** App updates in the classic layout: the same status, what's new and settings as the new layout, drawn the classic way. */
@Composable
fun AppUpdatesClassic() {
    val nav = LocalNavigator.current
    val updates = LocalPlatform.current.updates
    LaunchedEffect(updates) { updates.refreshPermission() }
    val (ui, actions) = rememberAppUpdates()
    var allow by remember { mutableStateOf<Boolean?>(null) }   // non-null: dialog open; true when Install opened it
    Column(Modifier.fillMaxSize().background(PageBackground)) {
        BackTopBar(tr("App updates"), nav::pop)
        HorizontalDivider(color = DividerColor)
        AppUpdatesClassicContent(ui, actions, askAllow = { allow = it })
    }
    allow?.let { thenInstall -> AllowDialog(onAllow = { actions.allowOneTap(thenInstall); allow = null }, onNotNow = { allow = null; if (thenInstall) actions.install() }) }
}

/** Drawing only; [askAllow] opens the one-time permission dialog (true when it should install afterwards). */
@Composable
internal fun AppUpdatesClassicContent(ui: AppUpdatesUi, actions: AppUpdatesActions, askAllow: (Boolean) -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StatusCard(ui) { action -> perform(action, ui, actions, askFirst = { askAllow(true) }) }
        Column(Modifier.card()) {
            SettingRowClassic(SettingRow(tr("Check for updates"), subtitle = tr("Once a day, when you open the app"), checked = ui.checkDaily) {
                actions.setCheckDaily(!ui.checkDaily)
            }, null)
            HorizontalDivider(color = DividerColor)
            SettingRowClassic(SettingRow(tr("Download on mobile data"), subtitle = mobileDataText(ui.mobileData), checked = ui.mobileData) {
                actions.setMobileData(!ui.mobileData)
            }, null)
            HorizontalDivider(color = DividerColor)
            SettingRowClassic(SettingRow(tr("Beta versions"), if (ui.betasOffered) tr("Included") else null, betasText(ui.betasOffered)) {}, null)
            HorizontalDivider(color = DividerColor)
            val needsAllow = ui.oneTap == OneTapInstall.NOT_ALLOWED
            SettingRowClassic(SettingRow(tr("Install with one tap"), if (needsAllow) tr("Allow") else null, oneTapText(ui.oneTap)) {
                if (needsAllow) askAllow(false)
            }, null)
            HorizontalDivider(color = DividerColor)
            SettingRowClassic(SettingRow(tr("All versions and their notes"), null, null) { actions.openReleases() }, null)
        }
        Text(privacyNote, Modifier.padding(horizontal = 24.dp), color = SubtleText, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun StatusCard(ui: AppUpdatesUi, onAction: (UpdateAction) -> Unit) {
    val s = ui.state
    Column(Modifier.card().fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(statusTitle(ui), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Ink)
        Text(statusDetail(ui), color = SubtleText, fontSize = 13.sp)
        if (s is UpdateState.Downloading) {
            LinearProgressIndicator(
                progress = { (s.doneBytes.toFloat() / s.release.apkBytes.coerceAtLeast(1)).coerceIn(0f, 1f) },
                Modifier.fillMaxWidth().padding(vertical = 4.dp), color = Accent,
            )
        }
        releaseNotes(s)?.let { Text(it, Modifier.padding(top = 4.dp), color = InkSoft, fontSize = 14.sp, lineHeight = 20.sp) }
        primaryAction(s)?.let { action ->
            ClassicButton(actionLabel(action, s), filled = action == UpdateAction.INSTALL || action == UpdateAction.DOWNLOAD) { onAction(action) }
        }
        if (s is UpdateState.Ready) Text(installNote, color = SubtleText, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

@Composable
private fun ClassicButton(label: String, filled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(6.dp)
    Box(
        Modifier.padding(top = 6.dp).fillMaxWidth().height(46.dp)
            .then(if (filled) Modifier.background(Accent, shape) else Modifier.border(1.dp, BorderColor, shape))
            .clip(shape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Text(label, color = if (filled) Color.White else Ink) }
}

@Composable
private fun AllowDialog(onAllow: () -> Unit, onNotNow: () -> Unit) {
    AlertDialog(
        onDismissRequest = onNotNow,
        title = { Text(tr("Let MoneyTracker install its updates")) },
        text = {
            Text(tr("Android asks this once. Tap Open settings, turn on Allow from this source, then come back: the update installs without Android's install screen."))
        },
        confirmButton = { TextButton(onClick = onAllow) { Text(tr("Open settings"), color = Accent) } },
        dismissButton = { TextButton(onClick = onNotNow) { Text(tr("Not now")) } },
    )
}
