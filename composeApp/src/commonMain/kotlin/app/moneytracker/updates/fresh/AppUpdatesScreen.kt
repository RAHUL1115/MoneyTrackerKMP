package app.moneytracker.updates.fresh

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneytracker.app.LocalNavigator
import app.moneytracker.core.LocalPlatform
import app.moneytracker.core.OneTapInstall
import app.moneytracker.core.tr
import app.moneytracker.designsystem.fresh.Bar
import app.moneytracker.designsystem.fresh.Divider
import app.moneytracker.designsystem.fresh.F
import app.moneytracker.designsystem.fresh.FCard
import app.moneytracker.designsystem.fresh.FListCard
import app.moneytracker.designsystem.fresh.FRow
import app.moneytracker.designsystem.fresh.FSwitchRow
import app.moneytracker.designsystem.fresh.PrimaryButton
import app.moneytracker.designsystem.fresh.SecondaryButton
import app.moneytracker.designsystem.fresh.SectionLabel
import app.moneytracker.designsystem.fresh.Sheet
import app.moneytracker.designsystem.fresh.SubScreen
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

/** App updates in the new layout: the status with its one button, what's new, and the update settings. */
@Composable
internal fun FreshAppUpdates() {
    val nav = LocalNavigator.current
    val updates = LocalPlatform.current.updates
    LaunchedEffect(updates) { updates.refreshPermission() }
    val (ui, actions) = rememberAppUpdates()
    var allowSheet by remember { mutableStateOf<Boolean?>(null) }   // non-null: open; true when Install opened it
    AppUpdatesContent(ui, actions, onBack = nav::pop, askAllow = { allowSheet = it })
    allowSheet?.let { thenInstall ->
        AllowSheet(
            onAllow = { actions.allowOneTap(thenInstall); allowSheet = null },
            // Not now on the way to installing still installs: Android shows its own screen instead.
            onNotNow = { allowSheet = null; if (thenInstall) actions.install() },
        )
    }
}

/** Drawing only; [askAllow] opens the one-time permission sheet (true when it should install afterwards). */
@Composable
internal fun AppUpdatesContent(ui: AppUpdatesUi, actions: AppUpdatesActions, onBack: () -> Unit, askAllow: (Boolean) -> Unit) {
    SubScreen(tr("App updates"), onBack) {
        StatusCard(ui) { action -> perform(action, ui, actions, askFirst = { askAllow(true) }) }
        releaseNotes(ui.state)?.let { notes ->
            SectionLabel(tr("What's new"))
            FCard(Modifier.fillMaxWidth()) { Text(notes, color = F.ink, fontSize = 14.sp, lineHeight = 21.sp) }
        }
        SettingsCard(ui, actions, onAllow = { askAllow(false) })
        Text(privacyNote, Modifier.padding(horizontal = 6.dp), color = F.muted, fontSize = 12.sp, lineHeight = 18.sp)
    }
}

@Composable
private fun StatusCard(ui: AppUpdatesUi, onAction: (UpdateAction) -> Unit) {
    val s = ui.state
    FCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusIcon(s)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(statusTitle(ui), color = F.ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                    Text(statusDetail(ui), color = F.muted, fontSize = 13.sp, lineHeight = 18.sp)
                }
            }
            if (s is UpdateState.Downloading) {
                Bar((s.doneBytes.toFloat() / s.release.apkBytes.coerceAtLeast(1)).coerceIn(0f, 1f))
                Text(tr("You can keep using the app or close it: the download carries on and tells you when it's ready."),
                    color = F.muted, fontSize = 12.sp, lineHeight = 17.sp)
            }
            val action = primaryAction(s)
            when (action) {
                UpdateAction.INSTALL -> PrimaryButton(actionLabel(action, s), { onAction(action) }, Modifier.padding(top = 4.dp))
                UpdateAction.DOWNLOAD -> PrimaryButton(actionLabel(action, s), { onAction(action) }, Modifier.padding(top = 4.dp))
                UpdateAction.CHECK, UpdateAction.CANCEL -> SecondaryButton(actionLabel(action, s), { onAction(action) }, Modifier.padding(top = 4.dp), filled = true)
                null -> Unit
            }
            if (s is UpdateState.Ready) Text(installNote, color = F.muted, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun StatusIcon(s: UpdateState) {
    val (icon: ImageVector, tint, background) = when (s) {
        is UpdateState.UpToDate -> Triple(Icons.Outlined.CheckCircle, F.accent, F.accentTint)
        is UpdateState.Problem -> Triple(Icons.Outlined.ErrorOutline, F.warn, F.warnTint)
        UpdateState.Checking, is UpdateState.Available, is UpdateState.Downloading, is UpdateState.Ready, is UpdateState.Installing ->
            Triple(Icons.Outlined.SystemUpdate, F.accent, F.accentTint)
    }
    Box(Modifier.size(44.dp).clip(CircleShape).background(background), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SettingsCard(ui: AppUpdatesUi, actions: AppUpdatesActions, onAllow: () -> Unit) {
    FListCard {
        FSwitchRow(tr("Check for updates"), ui.checkDaily, actions.setCheckDaily, subtitle = tr("Once a day, when you open the app"), inset = ROW_INSET)
        Divider(inset = ROW_INSET)
        FSwitchRow(tr("Download on mobile data"), ui.mobileData, actions.setMobileData, subtitle = mobileDataText(ui.mobileData), inset = ROW_INSET)
        Divider(inset = ROW_INSET)
        FRow(tr("Beta versions"), betasText(ui.betasOffered), value = if (ui.betasOffered) tr("Included") else null, valueColor = F.accent, inset = ROW_INSET)
        Divider(inset = ROW_INSET)
        FRow(tr("Install with one tap"), oneTapText(ui.oneTap), inset = ROW_INSET, trailing = if (ui.oneTap == OneTapInstall.NOT_ALLOWED) {
            {
                Text(tr("Allow"), Modifier.clip(F.controlShape).background(F.accentTint).clickable(role = Role.Button, onClick = onAllow)
                    .padding(horizontal = 14.dp, vertical = 8.dp), color = F.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        } else null)
        Divider(inset = ROW_INSET)
        FRow(tr("All versions and their notes"), onClick = actions.openReleases, inset = ROW_INSET)
    }
}

/** The one-time "Install unknown apps" step, in three short steps. */
@Composable
private fun AllowSheet(onAllow: () -> Unit, onNotNow: () -> Unit) {
    Sheet(tr("Let MoneyTracker install its updates"), onNotNow, half = true, bottom = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(tr("Open settings"), onAllow)
            SecondaryButton(tr("Not now"), onNotNow, filled = true)
        }
    }) {
        Text(tr("Android asks this once. After that, an update installs when you tap Install, without Android's install screen."),
            color = F.ink, fontSize = 14.sp, lineHeight = 21.sp)
        listOf(tr("Tap Open settings"), tr("Turn on Allow from this source"), tr("Come back: the update installs")).forEachIndexed { i, step ->
            Row(Modifier.padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(F.accentTint), contentAlignment = Alignment.Center) {
                    Text("${i + 1}", color = F.accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                Text(step, color = F.ink, fontSize = 14.sp)
            }
        }
        Text(tr("MoneyTracker only installs its own updates, signed like this app. On Android 11 and older, Android still shows its install screen each time."),
            Modifier.padding(top = 14.dp), color = F.muted, fontSize = 12.sp, lineHeight = 17.sp)
    }
}

/** This screen's rows start 18dp in from their card's edge, like the web dashboard's. */
private val ROW_INSET = 18.dp
