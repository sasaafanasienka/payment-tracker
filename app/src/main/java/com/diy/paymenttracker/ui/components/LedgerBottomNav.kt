package com.diy.paymenttracker.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diy.paymenttracker.ui.theme.LedgerColors
import com.diy.paymenttracker.ui.theme.LedgerShapes
import com.diy.paymenttracker.ui.theme.LedgerText

/**
 * The app's destinations. The approved mockup draws four tabs; the epic puts Отчёты out of scope,
 * so three real ones remain — Настройки arrived with the base currency in story 3.
 */
enum class AppTab(val label: String) {
    CALENDAR("Календарь"),
    SUBSCRIPTIONS("Подписки"),
    SETTINGS("Настройки"),
}

/** White bar with the active tab's icon in an indigo-soft pill (`.bottomnav` in the mockup). */
@Composable
fun LedgerBottomNav(
    selected: AppTab,
    onSelect: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().background(LedgerColors.Raised)) {
        HorizontalDivider(thickness = 1.dp, color = LedgerColors.Hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            AppTab.entries.forEach { tab ->
                val active = tab == selected
                val tint = if (active) LedgerColors.Primary else LedgerColors.InkSecondary
                Column(
                    modifier = Modifier
                        .clip(LedgerShapes.Md)
                        .clickable { onSelect(tab) }
                        .semantics {
                            role = Role.Tab
                            this.selected = active
                        }
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 52.dp, height = 32.dp)
                            .clip(LedgerShapes.Full)
                            .background(if (active) LedgerColors.PrimarySoft else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        when (tab) {
                            AppTab.CALENDAR -> CalendarIcon(
                                modifier = Modifier.size(19.dp),
                                tint = tint,
                                strokeWidth = 1.8.dp,
                            )
                            AppTab.SUBSCRIPTIONS -> ListIcon(
                                modifier = Modifier.size(19.dp),
                                tint = tint,
                                strokeWidth = 1.8.dp,
                            )
                            AppTab.SETTINGS -> SettingsIcon(
                                modifier = Modifier.size(19.dp),
                                tint = tint,
                                strokeWidth = 1.8.dp,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        style = LedgerText.Meta.copy(
                            fontSize = 11.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                        ),
                        color = tint,
                    )
                }
            }
        }
    }
}
