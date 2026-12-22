package app.moneytracker.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.moneytracker.accounts.fresh.FreshAccountDetail
import app.moneytracker.accounts.fresh.FreshEditAccount
import app.moneytracker.accounts.fresh.MoneyTab
import app.moneytracker.activity.fresh.FreshSearch
import app.moneytracker.backup.fresh.FreshBackup
import app.moneytracker.core.tr
import app.moneytracker.designsystem.fresh.F
import app.moneytracker.designsystem.fresh.Glyph
import app.moneytracker.entry.fresh.FreshEditTxn
import app.moneytracker.home.fresh.FreshInbox
import app.moneytracker.home.fresh.FreshMessageSettings
import app.moneytracker.home.fresh.HomeTab
import app.moneytracker.insights.fresh.FreshBudget
import app.moneytracker.insights.fresh.FreshCategoryEntries
import app.moneytracker.insights.fresh.InsightsTab
import app.moneytracker.lists.fresh.FreshCategories
import app.moneytracker.lists.fresh.FreshEditNote
import app.moneytracker.lists.fresh.FreshRepeats
import app.moneytracker.settings.fresh.FreshHub
import app.moneytracker.settings.fresh.FreshSettings
import app.moneytracker.webdashboard.fresh.FreshWebDashboard

/** Home of the new layout: the selected tab (Home, Insights, Accounts, Settings) above the bottom bar. */
@Composable
fun FreshHome() {
    var tab by rememberSaveable { mutableStateOf(FreshTab.HOME) }
    val nav = LocalNavigator.current
    Column(Modifier.fillMaxSize().background(F.page)) {
        Box(Modifier.weight(1f).fillMaxWidth().statusBarsPadding()) {
            when (tab) {
                FreshTab.HOME -> HomeTab(onOpenTab = { tab = it })
                FreshTab.INSIGHTS -> InsightsTab()
                FreshTab.MONEY -> MoneyTab()
                FreshTab.SETTINGS -> FreshSettings(asTab = true)
            }
        }
        BottomBar(tab, onSelect = { tab = it }, onAdd = { nav.push(Screen.EditTxn()) })
    }
}

@Composable
private fun BottomBar(selected: FreshTab, onSelect: (FreshTab) -> Unit, onAdd: () -> Unit) {
    Box(Modifier.fillMaxWidth().background(F.card)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(F.border))
        Row(Modifier.fillMaxWidth().height(68.dp).padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceAround) {
            NavItem(FreshTab.HOME, Glyph.Home, selected, onSelect)
            NavItem(FreshTab.INSIGHTS, Glyph.Insights, selected, onSelect)
            Box(
                Modifier.offset(y = (-18).dp).size(58.dp).shadow(8.dp, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp)).background(F.accent).clickable(onClickLabel = tr("Add entry"), onClick = onAdd),
                contentAlignment = Alignment.Center,
            ) { Icon(Glyph.Add, tr("Add entry"), tint = F.onAccent, modifier = Modifier.size(28.dp)) }
            NavItem(FreshTab.MONEY, Glyph.Money, selected, onSelect)
            NavItem(FreshTab.SETTINGS, Glyph.SettingsTab, selected, onSelect)
        }
    }
}

@Composable
private fun NavItem(tab: FreshTab, icon: ImageVector, selected: FreshTab, onSelect: (FreshTab) -> Unit) {
    val on = tab == selected
    val color = if (on) F.accent else F.muted
    Column(
        Modifier.size(width = 64.dp, height = 52.dp).clip(RoundedCornerShape(12.dp)).clickable { onSelect(tab) },
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(24.dp))
        Text(tr(tab.title), color = color, fontSize = 12.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium)
    }
}

/**
 * The new layout's version of a pushed screen, or null to show the classic one
 * (help, licences and other plain screens are shared by both layouts).
 */
fun freshScreen(screen: Screen): (@Composable () -> Unit)? = when (screen) {
    is Screen.EditTxn -> show { app.moneytracker.core.Unmasked { FreshEditTxn(screen) } }
    Screen.Inbox -> show { FreshInbox() }
    Screen.MessageSettings -> show { FreshMessageSettings() }
    Screen.WebDashboard -> show { FreshWebDashboard() }
    Screen.AppUpdates -> show { app.moneytracker.updates.fresh.FreshAppUpdates() }
    Screen.Search -> show { FreshSearch() }
    is Screen.EditNote -> show { FreshEditNote(screen.noteId) }
    Screen.Budget -> show { FreshBudget() }
    is Screen.StatsDetail -> show { FreshCategoryEntries(screen) }
    is Screen.AccountDetail -> show { FreshAccountDetail(screen.accountId) }
    is Screen.EditAccount -> show { FreshEditAccount(screen.accountId) }
    Screen.Configuration -> show { FreshSettings() }
    is Screen.Categories -> show { FreshCategories(screen.kind) }
    Screen.Recurring -> show { FreshRepeats() }
    Screen.Backup -> show { FreshBackup() }
    is Screen.MoreHub -> show { FreshHub(screen.id) }
    else -> null
}

/** Lets each row of [freshScreen] read "screen → show this". */
private fun show(content: @Composable () -> Unit): @Composable () -> Unit = content

